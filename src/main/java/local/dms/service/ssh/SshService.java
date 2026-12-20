package local.dms.service.ssh;

import jakarta.annotation.PreDestroy;

import local.dms.domain.dto.ssh.SaveSshSession;
import local.dms.domain.dto.ssh.SftpEntry;
import local.dms.domain.dto.ssh.SshSession;
import local.dms.repository.ssh.SshRepository;

import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.session.ClientSession;
import org.apache.sshd.common.AttributeRepository;
import org.apache.sshd.common.config.keys.KeyUtils;
import org.apache.sshd.common.config.keys.PublicKeyEntry;
import org.apache.sshd.core.CoreModuleProperties;
import org.apache.sshd.sftp.client.SftpClient;
import org.apache.sshd.sftp.client.SftpClientFactory;
import org.apache.sshd.sftp.common.SftpConstants;
import org.apache.sshd.sftp.common.SftpException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * WebSSH backend: saved SSH sessions per admin, live SSH connections and SFTP file operations.
 *
 * <p>Open connections live in memory, keyed by a random id, and belong to the admin who opened
 * them. Host keys are trusted on first use and pinned afterwards. Saved passwords are encrypted
 * with AES-GCM under {@code DMS_SSH_KEY} (falls back to DMS_INFRA_KEY, then DMS_EXPORT_KEY).
 */
@Service
public class SshService {
    public static final long UPLOAD_LIMIT = 100L * 1024 * 1024;
    public static final int BUFFERED_LIMIT = 2 * 1024 * 1024;
    private static final Duration TIMEOUT = Duration.ofSeconds(15);
    private static final AttributeRepository.AttributeKey<Target> TARGET =
            new AttributeRepository.AttributeKey<>();

    /** Where to connect: a saved session of the owner, or ad-hoc credentials. */
    public record OpenRequest(
            UUID session, String host, Integer port, String username, String password) {}

    /** The server presented a key that differs from the pinned one; carries the new fingerprint. */
    public static final class HostKeyChanged extends IOException {
        public final String fingerprint;

        HostKeyChanged(String host, int port, String fingerprint) {
            super("Host key for " + host + ":" + port + " changed");
            this.fingerprint = fingerprint;
        }
    }

    /** One live SSH connection opened from the browser. */
    public record Connection(
            String id, String owner, String label, String host, int port, ClientSession session) {}

    /** Host and port being verified during connect; {@code mismatch} is set if the key differs. */
    private static final class Target {
        final String host;
        final int port;
        String mismatch;

        Target(String host, int port) {
            this.host = host;
            this.port = port;
        }
    }

    private final SshRepository db;
    private final String key;
    private final SshClient client = SshClient.setUpDefaultClient();
    private final Map<String, Connection> open = new ConcurrentHashMap<>();
    // Reserved before the slow connect, so parallel connects cannot exceed the cap.
    private final Semaphore slots;
    private final int perUser;

    public SshService(
            SshRepository db,
            @Value("${DMS_SSH_KEY:${DMS_INFRA_KEY:${DMS_EXPORT_KEY:}}}") String key,
            @Value("${dms.ssh.max-connections:20}") int limit,
            @Value("${dms.ssh.max-connections-per-user:5}") int perUser) {
        this.db = db;
        this.key = key;
        this.slots = new Semaphore(limit);
        this.perUser = perUser;
        // Detect dead servers (no reply to 4 keepalives, about 2 minutes) instead of holding them forever.
        // No idle timeout: a quiet terminal stays open while its browser tab is alive.
        CoreModuleProperties.HEARTBEAT_INTERVAL.set(client, Duration.ofSeconds(30));
        CoreModuleProperties.HEARTBEAT_NO_REPLY_MAX.set(client, 4);
        CoreModuleProperties.IDLE_TIMEOUT.set(client, Duration.ZERO);
        // Only what the admin typed is used: no ~/.ssh/config, no ~/.ssh/id_* keys of the server process.
        client.setHostConfigEntryResolver(org.apache.sshd.client.config.hosts.HostConfigEntryResolver.EMPTY);
        client.setKeyIdentityProvider(org.apache.sshd.common.keyprovider.KeyIdentityProvider.EMPTY_KEYS_PROVIDER);
        // Trust on first use: the first key seen for host:port is stored; later keys must match it.
        client.setServerKeyVerifier(
                (session, address, serverKey) -> {
                    var context = session.getConnectionContext();
                    var target = context == null ? null : context.getAttribute(TARGET);
                    if (target == null) return false;
                    var trusted = db.trust(target.host, target.port, PublicKeyEntry.toString(serverKey));
                    if (trusted.equals(PublicKeyEntry.toString(serverKey))) return true;
                    target.mismatch = KeyUtils.getFingerPrint(serverKey);
                    return false;
                });
        client.start();
    }

    /** Closes every open connection when the application shuts down. */
    @PreDestroy
    void stop() {
        open.values().forEach(c -> c.session().close(true));
        client.stop();
    }

    static void require(boolean valid) {
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }

    /** Non-blank text up to {@code max} chars without control characters. */
    static boolean text(String value, int max) {
        return value != null
                && !value.isBlank()
                && value.length() <= max
                && value.chars().noneMatch(Character::isISOControl);
    }

    /** Checks a session's name, host (name or IP), port and username; 400 if invalid. */
    static void validate(String name, String host, int port, String username) {
        require(text(name, 120) && text(username, 128));
        require(host != null && host.matches("[A-Za-z0-9][A-Za-z0-9.:_-]{0,252}"));
        require(port > 0 && port <= 65535);
    }

    // Bind each password to its row id; owner renames cascade, so the owner is not part of it.
    byte[] crypt(boolean seal, UUID id, byte[] input) {
        try {
            byte[] bytes = Base64.getDecoder().decode(key);
            if (bytes.length != 32) throw new IllegalArgumentException();
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            byte[] nonce = new byte[12];
            if (seal) new SecureRandom().nextBytes(nonce);
            else System.arraycopy(input, 0, nonce, 0, 12);
            cipher.init(
                    seal ? Cipher.ENCRYPT_MODE : Cipher.DECRYPT_MODE,
                    new SecretKeySpec(bytes, "AES"),
                    new GCMParameterSpec(128, nonce));
            cipher.updateAAD(("dms:ssh:v1:" + id).getBytes(StandardCharsets.UTF_8));
            if (!seal) return cipher.doFinal(input, 12, input.length - 12);
            var result = cipher.doFinal(input);
            return ByteBuffer.allocate(12 + result.length).put(nonce).put(result).array();
        } catch (GeneralSecurityException | IllegalArgumentException | IndexOutOfBoundsException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    public List<SshSession> sessions(String owner) {
        return db.list(owner);
    }

    /**
     * Creates (id null) or updates a saved session of {@code owner}.
     *
     * <p>With {@code savePassword} on, a new password replaces the stored one and an empty password
     * keeps it; a new session must then include one. With {@code savePassword} off, any stored
     * password is removed.
     */
    public UUID save(String owner, UUID id, SaveSshSession s) {
        require(s != null);
        validate(s.name(), s.host(), s.port(), s.username());
        boolean creating = id == null;
        String password =
                !s.savePassword() || s.password() == null || s.password().isEmpty() ? null : s.password();
        require(!creating || !s.savePassword() || password != null);
        UUID target = creating ? UUID.randomUUID() : id;
        var session = new SshSession(target, s.name().trim(), s.host(), s.port(), s.username(), s.savePassword());
        byte[] sealed =
                password == null ? null : crypt(true, target, password.getBytes(StandardCharsets.UTF_8));
        if (creating) db.insert(owner, session, sealed);
        else if (db.update(owner, session, sealed, s.savePassword()) != 1)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return target;
    }

    public void remove(String owner, UUID id) {
        if (db.delete(owner, id) != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    /** Removes the pinned host key, so the next connect trusts whatever key the server presents. */
    public void forgetHostKey(String host, int port) {
        validate("host", host, port, "user");
        db.forget(host, port);
    }

    /**
     * Opens an SSH connection with password auth, from a saved session or ad-hoc credentials. If the
     * saved session has no stored password, the request must carry one.
     *
     * <p>Answers 429 when {@code dms.ssh.max-connections} connections are already open (reason
     * {@code "server"}) or the owner already has {@code dms.ssh.max-connections-per-user} (reason
     * {@code "user"}). Throws
     * {@link HostKeyChanged} when the server key no longer matches the pinned one.
     */
    public Connection connect(String owner, OpenRequest r) throws IOException {
        require(r != null);
        // shortcut: the per-user count ignores connects still in progress, so parallel opens can
        // briefly exceed it; the global cap below is exact.
        if (open.values().stream().filter(c -> c.owner().equals(owner)).count() >= perUser)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "user");
        // Bounds memory on a small pod; each connection holds socket buffers and SSH channel windows.
        if (!slots.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "server");
        boolean kept = false;
        try {
            var connection = dial(owner, r);
            open.put(connection.id(), connection);
            kept = true;
            return connection;
        } finally {
            if (!kept) slots.release();
        }
    }

    private Connection dial(String owner, OpenRequest r) throws IOException {
        String label, host, username, password;
        int port;
        if (r.session() != null) {
            var stored =
                    db.find(owner, r.session())
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            var s = stored.session();
            label = s.name();
            host = s.host();
            port = s.port();
            username = s.username();
            if (stored.password() != null)
                password = new String(crypt(false, s.id(), stored.password()), StandardCharsets.UTF_8);
            else {
                require(r.password() != null && !r.password().isEmpty());
                password = r.password();
            }
        } else {
            port = r.port() == null ? 22 : r.port();
            validate("session", r.host(), port, r.username());
            require(r.password() != null && !r.password().isEmpty());
            host = r.host();
            username = r.username();
            password = r.password();
            label = host;
        }
        var target = new Target(host, port);
        var future =
                client.connect(username, host, port, AttributeRepository.ofKeyValuePair(TARGET, target), null);
        ClientSession session;
        try {
            session = future.verify(TIMEOUT).getSession();
        } catch (IOException | RuntimeException e) {
            // A connect that completes after the timeout would leave an untracked session open forever
            // (no idle timeout), so cancel it and close whatever still arrives.
            future.cancel();
            future.addListener(f -> {
                if (f.isConnected()) f.getSession().close(true);
            });
            throw e;
        }
        try {
            session.addPasswordIdentity(password);
            session.auth().verify(TIMEOUT);
        } catch (IOException | RuntimeException e) {
            session.close(true);
            if (target.mismatch != null) throw new HostKeyChanged(host, port, target.mismatch);
            throw e;
        }
        return new Connection(UUID.randomUUID().toString(), owner, label, host, port, session);
    }

    /** Closes and forgets a connection; unknown ids are ignored. */
    public void close(String id) {
        var connection = open.remove(id);
        if (connection != null) {
            connection.session().close(true);
            slots.release();
        }
    }

    /** New SFTP channel on the caller's own open connection; 410 if it is gone or not theirs. */
    private SftpClient sftp(String owner, String id) throws IOException {
        var connection = open.get(id);
        if (connection == null || !connection.owner().equals(owner) || !connection.session().isOpen())
            throw new ResponseStatusException(HttpStatus.GONE);
        return SftpClientFactory.instance().createSftpClient(connection.session());
    }

    /** Maps SFTP errors to HTTP: missing 404, permission 422, exists 409, anything else 502. */
    static ResponseStatusException failure(IOException e) {
        int status = e instanceof SftpException s ? s.getStatus() : -1;
        return new ResponseStatusException(
                switch (status) {
                    case SftpConstants.SSH_FX_NO_SUCH_FILE, SftpConstants.SSH_FX_NO_SUCH_PATH ->
                            HttpStatus.NOT_FOUND;
                    case SftpConstants.SSH_FX_PERMISSION_DENIED -> HttpStatus.UNPROCESSABLE_CONTENT;
                    case SftpConstants.SSH_FX_FILE_ALREADY_EXISTS -> HttpStatus.CONFLICT;
                    default -> HttpStatus.BAD_GATEWAY;
                });
    }

    /** An absolute remote path without NUL, up to 4096 chars; 400 otherwise. */
    static String path(String value) {
        require(value != null && value.startsWith("/") && value.indexOf(0) < 0 && value.length() <= 4096);
        return value;
    }

    /** The login directory of the remote user. */
    public String home(String owner, String id) {
        try (var sftp = sftp(owner, id)) {
            return sftp.canonicalPath(".");
        } catch (IOException e) {
            throw failure(e);
        }
    }

    /** Directory listing without . and .., folders first, then by name (case-insensitive). */
    public List<SftpEntry> list(String owner, String id, String dir) {
        String base = path(dir).endsWith("/") ? dir : dir + "/";
        try (var sftp = sftp(owner, id)) {
            var result = new ArrayList<SftpEntry>();
            for (var entry : sftp.readDir(dir)) {
                String name = entry.getFilename();
                if (name.equals(".") || name.equals("..")) continue;
                var attrs = entry.getAttributes();
                var modified = attrs.getModifyTime();
                result.add(
                        new SftpEntry(
                                name,
                                base + name,
                                attrs.isDirectory(),
                                attrs.getSize(),
                                modified == null ? 0 : modified.toMillis()));
            }
            result.sort(
                    Comparator.comparing((SftpEntry e) -> !e.dir())
                            .thenComparing(SftpEntry::name, String.CASE_INSENSITIVE_ORDER));
            return result;
        } catch (IOException e) {
            throw failure(e);
        } catch (java.io.UncheckedIOException e) {
            throw failure(e.getCause());
        }
    }

    /** Streams a remote file to {@code out}; 400 for a directory. */
    public void download(String owner, String id, String file, OutputStream out) throws IOException {
        try (var sftp = sftp(owner, id);
                InputStream in = open(sftp, path(file))) {
            in.transferTo(out);
        }
    }

    private static InputStream open(SftpClient sftp, String file) {
        try {
            require(!sftp.stat(file).isDirectory());
            return sftp.read(file);
        } catch (IOException e) {
            throw failure(e);
        }
    }

    /** length: the request's Content-Length, or -1 when unknown. */
    public void upload(String owner, String id, String file, long length, InputStream in) {
        path(file);
        try {
            // Small bodies (editor saves) arrive completely before the file is truncated, so a browser
            // closed mid-request leaves the original file intact.
            byte[] body = null;
            if (length >= 0 && length <= BUFFERED_LIMIT) {
                body = in.readNBytes((int) length);
                if (body.length != length) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
            try (var sftp = sftp(owner, id);
                    var out = sftp.write(file)) {
                if (body != null) {
                    out.write(body);
                    return;
                }
                // shortcut: larger uploads stream and can leave a truncated file when aborted;
                // temp file + rename would fix it but loses owner and mode, so it was declined.
                byte[] buffer = new byte[64 * 1024];
                long total = 0;
                for (int n; (n = in.read(buffer)) > 0; ) {
                    total += n;
                    if (total > UPLOAD_LIMIT) throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE);
                    out.write(buffer, 0, n);
                }
            }
        } catch (IOException e) {
            throw failure(e);
        }
    }

    public void mkdir(String owner, String id, String dir) {
        try (var sftp = sftp(owner, id)) {
            sftp.mkdir(path(dir));
        } catch (IOException e) {
            throw failure(e);
        }
    }

    /** Recursive copy; refuses copying onto itself or into its own subtree, and an existing target (409). */
    public void copy(String owner, String id, String from, String to) {
        require(!path(to).equals(path(from)) && !to.startsWith(from + "/"));
        try (var sftp = sftp(owner, id)) {
            if (exists(sftp, to)) throw new ResponseStatusException(HttpStatus.CONFLICT);
            copy(sftp, from, to);
        } catch (IOException e) {
            throw failure(e);
        }
    }

    private static boolean exists(SftpClient sftp, String file) throws IOException {
        try {
            sftp.lstat(file);
            return true;
        } catch (SftpException e) {
            if (e.getStatus() == SftpConstants.SSH_FX_NO_SUCH_FILE) return false;
            throw e;
        }
    }

    // SFTP has no portable server-side copy, so bytes pass through DMS. Symlinks stay links (no loops).
    private static void copy(SftpClient sftp, String from, String to) throws IOException {
        var attrs = sftp.lstat(from);
        if (attrs.isSymbolicLink()) {
            sftp.symLink(to, sftp.readLink(from));
            return;
        }
        if (attrs.isDirectory()) {
            sftp.mkdir(to);
            for (var entry : children(sftp, from)) copy(sftp, from + "/" + entry, to + "/" + entry);
            return;
        }
        try (var in = sftp.read(from);
                var out = sftp.write(to)) {
            in.transferTo(out);
        }
    }

    private static List<String> children(SftpClient sftp, String dir) throws IOException {
        var names = new ArrayList<String>();
        try {
            for (var entry : sftp.readDir(dir)) {
                String name = entry.getFilename();
                if (!name.equals(".") && !name.equals("..")) names.add(name);
            }
        } catch (java.io.UncheckedIOException e) {
            throw e.getCause();
        }
        return names;
    }

    /** Recursive delete; refuses the root path. */
    public void delete(String owner, String id, String file) {
        require(!path(file).replaceAll("/+$", "").isEmpty());
        try (var sftp = sftp(owner, id)) {
            delete(sftp, file);
        } catch (IOException e) {
            throw failure(e);
        }
    }

    // lstat: a symlink to a folder is removed as a link, never followed.
    private static void delete(SftpClient sftp, String file) throws IOException {
        if (sftp.lstat(file).isDirectory()) {
            for (var entry : children(sftp, file)) delete(sftp, file + "/" + entry);
            sftp.rmdir(file);
        } else sftp.remove(file);
    }

    /** Rename/move on the server; refuses moving into its own subtree. */
    public void move(String owner, String id, String from, String to) {
        require(!path(to).equals(path(from)) && !to.startsWith(from + "/"));
        try (var sftp = sftp(owner, id)) {
            sftp.rename(from, to);
        } catch (IOException e) {
            throw failure(e);
        }
    }
}
