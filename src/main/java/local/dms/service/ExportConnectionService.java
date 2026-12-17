package local.dms.service;

import local.dms.domain.dto.ConnectionConfig;
import local.dms.domain.dto.ConnectionSettings;
import local.dms.domain.dto.ExportSource;
import local.dms.domain.dto.SaveConnection;
import local.dms.repository.ExportConnectionRepository;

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

@org.springframework.stereotype.Service
public class ExportConnectionService {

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

    static boolean identifier(String name) {
        return name != null
                && !name.isBlank()
                && name.indexOf(0) < 0
                && name.getBytes(StandardCharsets.UTF_8).length <= 63;
    }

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
