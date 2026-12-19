package local.dms.service.export;

import local.dms.domain.dto.export.ConnectionConfig;
import local.dms.domain.dto.export.ConnectionSettings;
import local.dms.domain.dto.export.ExportSource;
import local.dms.domain.dto.export.SaveConnection;
import local.dms.repository.export.ExportConnectionRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.*;
import java.util.*;

import javax.crypto.Cipher;
import javax.crypto.spec.*;

/**
 * Manages saved connections to external PostgreSQL databases used by the exporter.
 *
 * <p>Passwords are stored encrypted with AES-GCM under {@code DMS_EXPORT_KEY} (base64, 32 bytes).
 * Without a valid key, saving or opening a connection answers 503.
 */
@org.springframework.stereotype.Service
public class ExportConnectionService {

    /** An open read-only connection plus the quoted {@code schema.table} it may read. */
    record Target(Connection connection, String table) implements AutoCloseable {
        public void close() throws SQLException {
            connection.close();
        }
    }

    private final ExportConnectionRepository db;
    private final JsonMapper json;
    private final String key;

    public ExportConnectionService(
            ExportConnectionRepository db,
            JsonMapper json,
            @Value("${DMS_EXPORT_KEY:}") String key) {
        this.db = db;
        this.json = json;
        this.key = key;
    }

    static void require(boolean valid) {
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }

    /** A PostgreSQL identifier: non-blank, no NUL, at most 63 bytes (it is quoted later, not parsed). */
    static boolean identifier(String name) {
        return name != null
                && !name.isBlank()
                && name.indexOf(0) < 0
                && name.getBytes(StandardCharsets.UTF_8).length <= 63;
    }

    /**
     * Checks a connection definition: host name, port range, identifiers, a non-system schema, and at
     * least one allowed table.
     */
    static void validate(ConnectionSettings s) {
        require(s != null && s.name() != null && !s.name().isBlank());
        require(s.host() != null && s.host().matches("[a-zA-Z0-9][a-zA-Z0-9.-]{0,252}"));
        require(
                s.port() > 0
                        && s.port() <= 65535
                        && identifier(s.database())
                        && identifier(s.username()));
        require(
                identifier(s.schema())
                        && !s.schema().startsWith("pg_")
                        && !s.schema().equals("information_schema"));
        require(
                s.tables() != null
                        && !s.tables().isEmpty()
                        && s.tables().stream().allMatch(ExportConnectionService::identifier));
    }

    // Bind the password to the complete connection definition, including the allowed tables.
    /**
     * Encrypts or decrypts a password with AES-GCM. Stored format: 12-byte random nonce + ciphertext
     * + tag. The connection id and settings are the associated data, so a stored password only
     * decrypts together with the exact settings it was saved with (e.g. no table swapped in the DB).
     */
    byte[] crypt(int mode, UUID id, ConnectionSettings settings, byte[] input) {
        try {
            byte[] bytes = Base64.getDecoder().decode(key);
            if (bytes.length != 32) throw new IllegalArgumentException();
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            boolean encrypt = mode == Cipher.ENCRYPT_MODE;
            byte[] nonce = encrypt ? new byte[12] : Arrays.copyOf(input, 12);
            if (encrypt) new SecureRandom().nextBytes(nonce);
            cipher.init(mode, new SecretKeySpec(bytes, "AES"), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(json.writeValueAsBytes(new ConnectionConfig(id, settings)));
            if (!encrypt) return cipher.doFinal(input, 12, input.length - 12);
            var encrypted = cipher.doFinal(input);
            return java.nio.ByteBuffer.allocate(12 + encrypted.length)
                    .put(nonce)
                    .put(encrypted)
                    .array();
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    public List<ExportSource> sources() {
        return db.sources();
    }

    public List<ConnectionConfig> configurations() {
        return db.configurations();
    }

    /** Creates (no id) or replaces (with id) a connection; the password is always required again. */
    public UUID save(SaveConnection request) {
        var s = request.settings();
        validate(s);
        require(request.password() != null && !request.password().isEmpty());
        UUID id = request.id() == null ? UUID.randomUUID() : request.id();
        var password =
                crypt(
                        Cipher.ENCRYPT_MODE,
                        id,
                        s,
                        request.password().getBytes(StandardCharsets.UTF_8));
        String data = json.writeValueAsString(s);
        if (request.id() == null) {
            db.insert(data, password, id);
        } else if (db.update(data, password, id) != 1) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return id;
    }

    public void remove(UUID id) {
        db.delete(id);
    }

    /**
     * Opens a read-only JDBC connection to one allowed table of a saved source.
     *
     * <p>The session is forced read-only twice (driver flag and {@code default_transaction_read_only})
     * and {@code search_path} is set to pg_catalog, so unqualified names cannot resolve to user objects.
     * Unknown sources or tables answer 404.
     */
    Target open(UUID id, String table) throws SQLException {
        require(id != null && identifier(table));

        var source =
                db.find(id).stream()
                        .findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var s = source.settings();
        if (!s.tables().contains(table)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var props = new Properties();
        props.setProperty("user", s.username());
        props.setProperty(
                "password",
                new String(
                        crypt(Cipher.DECRYPT_MODE, id, s, source.password()),
                        StandardCharsets.UTF_8));
        props.setProperty("sslmode", s.tls() ? "verify-full" : "disable");
        props.setProperty("connectTimeout", "8");
        props.setProperty("socketTimeout", "120");
        props.setProperty("readOnly", "true");
        props.setProperty(
                "options", "-c default_transaction_read_only=on -c search_path=pg_catalog");
        String url =
                "jdbc:postgresql://"
                        + s.host()
                        + ":"
                        + s.port()
                        + "/"
                        + java.net.URLEncoder.encode(s.database(), StandardCharsets.UTF_8)
                                .replace("+", "%20");
        var connection = DriverManager.getConnection(url, props);
        try {
            connection.setReadOnly(true);
            connection.setAutoCommit(false);
            return new Target(
                    connection, ExportService.quote(s.schema()) + "." + ExportService.quote(table));
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
    }
}
