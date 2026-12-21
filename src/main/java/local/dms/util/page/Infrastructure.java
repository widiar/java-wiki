package local.dms.util.page;

import static local.dms.util.page.DocumentValidator.require;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;

/**
 * Rules for the "infrastructure" editor block: a card listing servers and the accounts used on
 * them.
 *
 * <p>Account usernames and passwords never reach the database in clear text. On save they are
 * sealed into one AES-GCM blob per account ({@code encrypted}); on admin read they are opened
 * again. The key is {@code DMS_INFRA_KEY} (falls back to {@code DMS_EXPORT_KEY}); a missing or
 * wrong key answers 503.
 */
public final class Infrastructure {
    private static final JsonMapper JSON = new JsonMapper();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final List<String> SERVER_FIELDS = List.of("env", "host", "ip", "port", "notes");
    private static final List<String> ICONS = List.of("Server", "Database", "Messaging");
    private Infrastructure() {}

    private static void text(JsonNode value) {
        require(value.isString() && !value.asString().isBlank());
    }

    /**
     * Validates block attrs from the editor: a title, at least one server (unique numeric id, env,
     * host, optional port 1..65535), and accounts that reference existing servers. Each account's
     * username and password are either one shared value ({@code all}) or one value per server id.
     */
    static void validate(JsonNode attrs) {
        text(attrs.path("title"));
        if (attrs.has("showSsh")) require(attrs.path("showSsh").isBoolean());
        if (attrs.has("icon")) require(ICONS.contains(attrs.path("icon").asString("")));
        var servers = attrs.path("servers");
        require(servers.isArray() && !servers.isEmpty());
        var ids = new HashSet<String>();
        for (var server : servers) {
            String id = server.path("id").asString("");
            require(server.path("id").isString() && id.matches("[0-9]+") && ids.add(id));
            for (var field : SERVER_FIELDS) require(server.path(field).isString());
            if (server.has("active")) require(server.path("active").isBoolean());
            if (server.has("dns")) require(server.path("dns").isString());
            if (server.has("customFields")) {
                require(server.path("customFields").isArray());
                for (var field : server.path("customFields")) {
                    text(field.path("label"));
                    text(field.path("value"));
                }
            }
            text(server.path("env"));
            text(server.path("host"));
            var port = server.path("port").asString();
            require(port.isEmpty() || (port.matches("[0-9]{1,5}") && Integer.parseInt(port) > 0 && Integer.parseInt(port) <= 65535));
        }
        require(attrs.path("accounts").isArray());
        for (var account : attrs.path("accounts")) {
            text(account.path("label"));
            require(account.path("ids").isArray() && !account.path("ids").isEmpty());
            var assigned = new HashSet<String>();
            for (var id : account.path("ids")) {
                require(id.isString() && ids.contains(id.asString()) && assigned.add(id.asString()));
            }
            if (account.has("noPassword")) require(account.path("noPassword").isBoolean());
            for (String field : List.of("username", "password")) {
                var shared = account.path(field + "Shared");
                var values = account.path(field);
                require(shared.isBoolean() && values.isObject());
                if (field.equals("password") && account.path("noPassword").asBoolean(false)) {
                    require(!shared.asBoolean() && values.isEmpty());
                    continue;
                }
                require(values.size() == (shared.asBoolean() ? 1 : assigned.size()));
                if (shared.asBoolean()) text(values.path("all"));
                else for (String id : assigned) text(values.path(id));
            }
        }
    }

    // Allow-list public fields, even when projecting an unencrypted editor document.
    static ObjectNode project(JsonNode attrs) {
        var result = JSON.createObjectNode().put("title", attrs.path("title").asString(""));
        if (attrs.path("showSsh").isBoolean()) result.set("showSsh", attrs.path("showSsh"));
        String icon = attrs.path("icon").asString("");
        if (ICONS.contains(icon)) result.put("icon", icon);
        var servers = result.putArray("servers");
        for (var source : attrs.path("servers")) {
            var server = servers.addObject().put("id", source.path("id").asString(""));
            if (source.path("active").isBoolean()) server.set("active", source.path("active"));
            if (source.path("dns").isString()) server.put("dns", source.path("dns").asString());
            if (source.path("customFields").isArray()) {
                var fields = server.putArray("customFields");
                for (var field : source.path("customFields")) {
                    fields.addObject().put("label", field.path("label").asString(""))
                            .put("value", field.path("value").asString(""));
                }
            }
            for (String field : SERVER_FIELDS) server.put(field, source.path(field).asString(""));
        }
        var accounts = result.putArray("accounts");
        for (var source : attrs.path("accounts")) {
            var account = accounts.addObject().put("label", source.path("label").asString(""))
                    .put("usernameShared", source.path("usernameShared").asBoolean(false))
                    .put("passwordShared", source.path("passwordShared").asBoolean(false));
            var ids = account.putArray("ids");
            for (var id : source.path("ids")) if (id.isString()) ids.add(id.asString());
        }
        return result;
    }

    /**
     * Walks a page document and rewrites every infrastructure block in place.
     *
     * <p>{@code seal = true} (save): keep only allow-listed fields and replace each account's
     * credentials with an {@code encrypted} blob. {@code seal = false} (admin read): decrypt the blob
     * back into {@code username}/{@code password}. The page id and account index are bound in as
     * associated data, so a blob copied to another page or account fails to decrypt.
     */
    public static void transform(JsonNode doc, long page, String key, boolean seal) {
        if ("infrastructure".equals(doc.path("type").asString(""))) {
            var attrs = doc.path("attrs");
            var output = project(attrs);
            // Keep legacy database names on admin round trips, outside the public projection.
            for (int i = 0; i < attrs.path("servers").size(); i++) {
                var legacy = attrs.path("servers").get(i).path("database");
                if (legacy.isString()) ((ObjectNode) output.path("servers").get(i)).set("database", legacy);
            }
            for (int i = 0; i < attrs.path("accounts").size(); i++) {
                var source = attrs.path("accounts").get(i);
                var target = (ObjectNode) output.path("accounts").get(i);
                var context = ("wiki:infrastructure:v1:" + page + ":" + i).getBytes(StandardCharsets.UTF_8);
                if (seal) {
                    var secrets = JSON.createObjectNode();
                    if (source.has("noPassword")) secrets.set("noPassword", source.get("noPassword"));
                    secrets.set("username", source.get("username"));
                    secrets.set("password", source.get("password"));
                    target.put("encrypted", crypt(key, context, secrets.toString(), true));
                } else {
                    var secrets = JSON.readTree(crypt(key, context, source.path("encrypted").asString(""), false));
                    if (secrets.has("noPassword")) target.set("noPassword", secrets.get("noPassword"));
                    target.set("username", secrets.get("username"));
                    target.set("password", secrets.get("password"));
                }
            }
            ((ObjectNode) doc).set("attrs", output);
        }
        for (var child : doc.path("content")) transform(child, page, key, seal);
    }

    /** AES-256-GCM; the base64 blob is 12-byte nonce + ciphertext + 16-byte tag. */
    private static String crypt(String key, byte[] context, String input, boolean seal) {
        try {
            byte[] bytes = Base64.getDecoder().decode(key);
            if (bytes.length != 32) throw new IllegalArgumentException();
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            var nonce = new byte[12];
            byte[] payload = seal ? input.getBytes(StandardCharsets.UTF_8) : Base64.getDecoder().decode(input);
            if (seal) RANDOM.nextBytes(nonce);
            else {
                if (payload.length < 28) throw new IllegalArgumentException();
                System.arraycopy(payload, 0, nonce, 0, nonce.length);
            }
            cipher.init(seal ? Cipher.ENCRYPT_MODE : Cipher.DECRYPT_MODE,
                    new SecretKeySpec(bytes, "AES"), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(context);
            if (!seal) return new String(cipher.doFinal(payload, 12, payload.length - 12), StandardCharsets.UTF_8);
            var result = cipher.doFinal(payload);
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(12 + result.length).put(nonce).put(result).array());
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }
}
