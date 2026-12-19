package local.dms.repository.ssh;

import local.dms.domain.dto.ssh.SshSession;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * SQL access for WebSSH: saved sessions (always filtered by owner) and pinned host keys.
 */
@Repository
public class SshRepository {
    /** A saved session with its encrypted password (null when none is stored). */
    public record Stored(SshSession session, byte[] password) {}

    private final JdbcTemplate db;

    public SshRepository(JdbcTemplate db) {
        this.db = db;
    }

    public List<SshSession> list(String owner) {
        return db.query(
                "SELECT id, name, host, port, username, encrypted_password IS NOT NULL"
                        + " FROM wiki.dms_ssh_session WHERE owner=?"
                        + " ORDER BY lower(name), id",
                (r, i) ->
                        new SshSession(
                                r.getObject(1, UUID.class),
                                r.getString(2),
                                r.getString(3),
                                r.getInt(4),
                                r.getString(5),
                                r.getBoolean(6)),
                owner);
    }

    public Optional<Stored> find(String owner, UUID id) {
        return db.query(
                        "SELECT name, host, port, username, encrypted_password FROM"
                                + " wiki.dms_ssh_session WHERE owner=? AND id=?",
                        (r, i) ->
                                new Stored(
                                        new SshSession(
                                                id,
                                                r.getString(1),
                                                r.getString(2),
                                                r.getInt(3),
                                                r.getString(4),
                                                r.getBytes(5) != null),
                                        r.getBytes(5)),
                        owner,
                        id)
                .stream()
                .findFirst();
    }

    public void insert(String owner, SshSession s, byte[] password) {
        db.update(
                "INSERT INTO wiki.dms_ssh_session(id, owner, name, host, port, username,"
                        + " encrypted_password) VALUES (?,?,?,?,?,?,?)",
                s.id(), owner, s.name(), s.host(), s.port(), s.username(), password);
    }

    /** keep: null password keeps the stored one; otherwise null clears it. */
    public int update(String owner, SshSession s, byte[] password, boolean keep) {
        return db.update(
                "UPDATE wiki.dms_ssh_session SET name=?, host=?, port=?, username=?,"
                        + " encrypted_password=CASE WHEN ? THEN coalesce(?::bytea, encrypted_password)"
                        + " ELSE ?::bytea END WHERE owner=? AND id=?",
                s.name(), s.host(), s.port(), s.username(), keep, password, password, owner, s.id());
    }

    public int delete(String owner, UUID id) {
        return db.update("DELETE FROM wiki.dms_ssh_session WHERE owner=? AND id=?", owner, id);
    }

    /** Stores the key on first use and returns the key that is trusted for the host. */
    public String trust(String host, int port, String key) {
        db.update(
                "INSERT INTO wiki.dms_ssh_host_key(host, port, public_key) VALUES (?,?,?)"
                        + " ON CONFLICT DO NOTHING",
                host, port, key);
        return db.queryForObject(
                "SELECT public_key FROM wiki.dms_ssh_host_key WHERE host=? AND port=?",
                String.class, host, port);
    }

    public void forget(String host, int port) {
        db.update("DELETE FROM wiki.dms_ssh_host_key WHERE host=? AND port=?", host, port);
    }
}
