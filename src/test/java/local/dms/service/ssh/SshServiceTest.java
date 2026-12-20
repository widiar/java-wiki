package local.dms.service.ssh;

import static org.junit.jupiter.api.Assertions.*;

import local.dms.domain.dto.ssh.SaveSshSession;
import local.dms.domain.dto.ssh.SshSession;
import local.dms.repository.ssh.SshRepository;

import org.apache.sshd.common.keyprovider.KeyPairProvider;
import org.apache.sshd.common.file.virtualfs.VirtualFileSystemFactory;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.sftp.server.SftpSubsystemFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.*;

class SshServiceTest {
    /** In-memory stand-in for the two SSH tables. */
    static class Memory extends SshRepository {
        final Map<String, String> keys = new HashMap<>();
        final Map<UUID, Stored> rows = new HashMap<>();
        final Map<UUID, String> owners = new HashMap<>();

        Memory() {
            super(null);
        }

        @Override
        public String trust(String host, int port, String key) {
            return keys.computeIfAbsent(host + ":" + port, k -> key);
        }

        @Override
        public void forget(String host, int port) {
            keys.remove(host + ":" + port);
        }

        @Override
        public void insert(String owner, SshSession s, byte[] password) {
            rows.put(s.id(), new Stored(s, password));
            owners.put(s.id(), owner);
        }

        @Override
        public int update(String owner, SshSession s, byte[] password, boolean keep) {
            var old = rows.get(s.id());
            if (old == null || !owner.equals(owners.get(s.id()))) return 0;
            rows.put(s.id(), new Stored(s, keep && password == null ? old.password() : password));
            return 1;
        }

        @Override
        public Optional<Stored> find(String owner, UUID id) {
            return owner.equals(owners.get(id)) ? Optional.of(rows.get(id)) : Optional.empty();
        }
    }

    static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);
    @TempDir Path root;
    SshServer server;
    Memory db = new Memory();
    SshService ssh = new SshService(db, KEY, 3, 2);

    SshServer start(KeyPair hostKey, int port) throws Exception {
        var s = SshServer.setUpDefaultServer();
        s.setHost("127.0.0.1");
        s.setPort(port);
        s.setKeyPairProvider(KeyPairProvider.wrap(hostKey));
        s.setPasswordAuthenticator((user, password, session) -> user.equals("deploy") && password.equals("secret"));
        s.setSubsystemFactories(List.of(new SftpSubsystemFactory()));
        s.setFileSystemFactory(new VirtualFileSystemFactory(root));
        s.setShellFactory(channel -> new org.apache.sshd.server.command.Command() {
            java.io.OutputStream out;
            public void setInputStream(java.io.InputStream in) {}
            public void setOutputStream(java.io.OutputStream o) { out = o; }
            public void setErrorStream(java.io.OutputStream err) {}
            public void setExitCallback(org.apache.sshd.server.ExitCallback callback) {}
            public void start(org.apache.sshd.server.channel.ChannelSession c, org.apache.sshd.server.Environment env) throws java.io.IOException {
                out.write("deploy@web:~$ ".getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
            public void destroy(org.apache.sshd.server.channel.ChannelSession c) {}
        });
        s.start();
        return s;
    }

    static KeyPair key() throws Exception {
        var generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(256);
        return generator.generateKeyPair();
    }

    @BeforeEach
    void up() throws Exception {
        server = start(key(), 0);
    }

    @AfterEach
    void down() throws Exception {
        server.stop(true);
        ssh.stop();
    }

    SshService.OpenRequest adhoc(String password) {
        return new SshService.OpenRequest(null, "127.0.0.1", server.getPort(), "deploy", password);
    }

    @Test
    void savedSessionsEncryptPasswordsAndStayWithTheirOwner() throws Exception {
        var id = ssh.save("wi", null, new SaveSshSession("web", "127.0.0.1", server.getPort(), "deploy", true, "secret"));
        assertFalse(new String(db.rows.get(id).password(), StandardCharsets.UTF_8).contains("secret"));
        ssh.save("wi", id, new SaveSshSession("web-01", "127.0.0.1", server.getPort(), "deploy", true, ""));
        var connection = ssh.connect("wi", new SshService.OpenRequest(id, null, null, null, null));
        assertEquals("web-01", connection.label());
        ssh.close(connection.id());
        assertThrows(ResponseStatusException.class,
                () -> ssh.connect("other", new SshService.OpenRequest(id, null, null, null, null)));
        assertThrows(ResponseStatusException.class,
                () -> ssh.save("wi", null, new SaveSshSession("x", "bad host", 22, "u", true, "p")));
        assertThrows(ResponseStatusException.class,
                () -> ssh.save("wi", null, new SaveSshSession("x", "h", 22, "u", true, "")));
        // Turning the switch off forgets the password; connecting then needs one from the user.
        ssh.save("wi", id, new SaveSshSession("web-01", "127.0.0.1", server.getPort(), "deploy", false, "ignored"));
        assertNull(db.rows.get(id).password());
        assertThrows(ResponseStatusException.class,
                () -> ssh.connect("wi", new SshService.OpenRequest(id, null, null, null, null)));
        ssh.close(ssh.connect("wi", new SshService.OpenRequest(id, null, null, null, "secret")).id());
    }

    @Test
    void terminalSendsReadyBeforeTheShellPrompt() throws Exception {
        var frames = new java.util.concurrent.LinkedBlockingQueue<Object>();
        var attributes = new HashMap<String, Object>();
        var socket = org.mockito.Mockito.mock(org.springframework.web.socket.WebSocketSession.class);
        org.mockito.Mockito.when(socket.getAttributes()).thenReturn(attributes);
        org.mockito.Mockito.when(socket.isOpen()).thenReturn(true);
        org.mockito.Mockito.when(socket.getId()).thenReturn("s1");
        org.mockito.Mockito.when(socket.getPrincipal()).thenReturn(() -> "wi");
        org.mockito.Mockito.doAnswer(call -> frames.add(call.getArgument(0))).when(socket).sendMessage(org.mockito.ArgumentMatchers.any());
        var handler = new local.dms.controller.ssh.SshTerminalHandler(ssh, new tools.jackson.databind.json.JsonMapper(), java.time.Duration.ofMinutes(30));
        handler.afterConnectionEstablished(socket);
        handler.handleMessage(socket, new org.springframework.web.socket.TextMessage(
                "{\"host\":\"127.0.0.1\",\"port\":" + server.getPort() + ",\"username\":\"deploy\",\"password\":\"secret\"}"));
        var first = frames.poll(5, java.util.concurrent.TimeUnit.SECONDS);
        assertInstanceOf(org.springframework.web.socket.TextMessage.class, first);
        assertTrue(((org.springframework.web.socket.TextMessage) first).getPayload().contains("\"ready\""));
        var prompt = new StringBuilder();
        while (!prompt.toString().contains("$ ")) {
            var frame = frames.poll(5, java.util.concurrent.TimeUnit.SECONDS);
            assertInstanceOf(org.springframework.web.socket.BinaryMessage.class, frame);
            var payload = ((org.springframework.web.socket.BinaryMessage) frame).getPayload();
            prompt.append(StandardCharsets.UTF_8.decode(payload));
        }
        handler.afterConnectionClosed(socket, org.springframework.web.socket.CloseStatus.NORMAL);
    }

    @Test
    void terminalClosesAnIdleShellOnTheNextPing() throws Exception {
        var frames = new java.util.concurrent.LinkedBlockingQueue<Object>();
        var attributes = new HashMap<String, Object>();
        var socket = org.mockito.Mockito.mock(org.springframework.web.socket.WebSocketSession.class);
        org.mockito.Mockito.when(socket.getAttributes()).thenReturn(attributes);
        org.mockito.Mockito.when(socket.isOpen()).thenReturn(true);
        org.mockito.Mockito.when(socket.getId()).thenReturn("s2");
        org.mockito.Mockito.when(socket.getPrincipal()).thenReturn(() -> "wi");
        org.mockito.Mockito.doAnswer(call -> frames.add(call.getArgument(0))).when(socket).sendMessage(org.mockito.ArgumentMatchers.any());
        var handler = new local.dms.controller.ssh.SshTerminalHandler(ssh, new tools.jackson.databind.json.JsonMapper(), java.time.Duration.ZERO);
        handler.afterConnectionEstablished(socket);
        handler.handleMessage(socket, new org.springframework.web.socket.TextMessage(
                "{\"host\":\"127.0.0.1\",\"port\":" + server.getPort() + ",\"username\":\"deploy\",\"password\":\"secret\"}"));
        handler.handleMessage(socket, new org.springframework.web.socket.TextMessage("{\"type\":\"ping\"}"));
        org.mockito.Mockito.verify(socket).close(org.springframework.web.socket.CloseStatus.GOING_AWAY);
        assertTrue(frames.stream().anyMatch(f -> f instanceof org.springframework.web.socket.TextMessage t
                && t.getPayload().contains("without activity")));
        handler.afterConnectionClosed(socket, org.springframework.web.socket.CloseStatus.GOING_AWAY);
    }

    @Test
    void trustsFirstHostKeyAndRejectsAChangedOne() throws Exception {
        ssh.close(ssh.connect("wi", adhoc("secret")).id());
        int port = server.getPort();
        server.stop(true);
        server = start(key(), port);
        var changed = assertThrows(SshService.HostKeyChanged.class, () -> ssh.connect("wi", adhoc("secret")));
        assertTrue(changed.fingerprint.startsWith("SHA256:"));
        ssh.forgetHostKey("127.0.0.1", port);
        ssh.close(ssh.connect("wi", adhoc("secret")).id());
        assertThrows(Exception.class, () -> ssh.connect("wi", adhoc("wrong")));
    }

    @Test
    void filesAreListedUploadedDownloadedAndMovedOnlyByTheOwner() throws Exception {
        var connection = ssh.connect("wi", adhoc("secret"));
        String id = connection.id();
        assertEquals("/", ssh.home("wi", id));
        ssh.mkdir("wi", id, "/app");
        ssh.upload("wi", id, "/app/.env", 3, new ByteArrayInputStream("A=1".getBytes(StandardCharsets.UTF_8)));
        var listing = ssh.list("wi", id, "/app");
        assertEquals(List.of(".env"), listing.stream().map(e -> e.name()).toList());
        assertEquals(3, listing.get(0).size());
        var out = new ByteArrayOutputStream();
        ssh.download("wi", id, "/app/.env", out);
        assertEquals("A=1", out.toString(StandardCharsets.UTF_8));
        ssh.mkdir("wi", id, "/shared");
        ssh.move("wi", id, "/app/.env", "/shared/.env");
        assertTrue(Files.exists(root.resolve("shared/.env")));
        assertThrows(ResponseStatusException.class, () -> ssh.move("wi", id, "/shared", "/shared/inner"));
        var gone = assertThrows(ResponseStatusException.class, () -> ssh.list("other", id, "/"));
        assertEquals(410, gone.getStatusCode().value());
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> ssh.list("wi", id, "/missing")).getStatusCode().value());
        ssh.mkdir("wi", id, "/shared/conf");
        ssh.upload("wi", id, "/shared/conf/a", -1, new ByteArrayInputStream("x".getBytes(StandardCharsets.UTF_8)));
        Files.createSymbolicLink(root.resolve("shared/conf/loop"), root.resolve("shared"));
        ssh.copy("wi", id, "/shared", "/backup");
        assertEquals("A=1", Files.readString(root.resolve("backup/.env")));
        assertEquals("x", Files.readString(root.resolve("backup/conf/a")));
        assertTrue(Files.isSymbolicLink(root.resolve("backup/conf/loop")));
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> ssh.copy("wi", id, "/shared", "/backup")).getStatusCode().value());
        assertThrows(ResponseStatusException.class, () -> ssh.copy("wi", id, "/shared", "/shared/x"));
        ssh.delete("wi", id, "/backup");
        assertFalse(Files.exists(root.resolve("backup")));
        assertTrue(Files.exists(root.resolve("shared")), "deleting a copied link must not follow it");
        assertThrows(ResponseStatusException.class, () -> ssh.delete("wi", id, "/"));
        // An editor save aborted by the browser never touches the existing file.
        Files.writeString(root.resolve("keep.conf"), "original");
        var broken = new java.io.InputStream() {
            int sent;
            @Override public int read() throws java.io.IOException {
                if (sent++ < 10) return 'x';
                throw new java.io.IOException("client aborted");
            }
        };
        assertThrows(ResponseStatusException.class, () -> ssh.upload("wi", id, "/keep.conf", 100, broken));
        assertEquals(400, assertThrows(ResponseStatusException.class, () -> ssh.upload("wi", id, "/keep.conf", 100,
                new ByteArrayInputStream("short".getBytes(StandardCharsets.UTF_8)))).getStatusCode().value());
        assertEquals("original", Files.readString(root.resolve("keep.conf")));
        ssh.upload("wi", id, "/keep.conf", 7, new ByteArrayInputStream("updated".getBytes(StandardCharsets.UTF_8)));
        assertEquals("updated", Files.readString(root.resolve("keep.conf")));
        // Per-user cap (2 here) refuses wi's third connection; the global cap (3) refuses a fourth.
        var second = ssh.connect("wi", adhoc("secret"));
        var perUser = assertThrows(ResponseStatusException.class, () -> ssh.connect("wi", adhoc("secret")));
        assertEquals(429, perUser.getStatusCode().value());
        assertEquals("user", perUser.getReason());
        var third = ssh.connect("other", adhoc("secret"));
        var global = assertThrows(ResponseStatusException.class, () -> ssh.connect("other", adhoc("secret")));
        assertEquals("server", global.getReason());
        ssh.close(third.id());
        ssh.close(second.id());
        // Closing released the slots: a new connection fits again.
        ssh.close(ssh.connect("other", adhoc("secret")).id());
        ssh.close(id);
        assertEquals(410, assertThrows(ResponseStatusException.class, () -> ssh.list("wi", id, "/")).getStatusCode().value());
    }
}
