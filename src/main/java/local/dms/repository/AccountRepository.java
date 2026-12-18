package local.dms.repository;

import local.dms.domain.dto.EditUser;
import local.dms.domain.dto.UserAccount;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.*;

@Repository
public class AccountRepository {
    private final JdbcTemplate db;

    public AccountRepository(JdbcTemplate db) {
        this.db = db;
    }

    public int provision(String name, String hash) {
        return db.update(
                """
                INSERT INTO wiki.dms_account (username, display_name, role, password_hash)
                VALUES (?, ?, 'ADMIN', ?) ON CONFLICT (username) DO NOTHING
                """,
                name,
                name,
                hash);
    }

    public Map<String, Object> credentials(String name) {
        return db.queryForMap(
                """
                SELECT id,display_name,password_hash,role,enabled,must_change,session_version
                FROM wiki.dms_account WHERE username = ?
                """,
                name);
    }

    public int changePassword(String hash, long id, long version, boolean pending) {
        return db.update(
                """
                UPDATE wiki.dms_account SET password_hash=?, must_change=false, session_version=session_version+1
                WHERE id=? AND session_version=? AND must_change=? AND enabled
                """,
                hash,
                id,
                version,
                pending);
    }

    public boolean active(long id, long version, String role, boolean pending) {
        return Boolean.TRUE.equals(db.queryForObject(
                """
                SELECT EXISTS(SELECT 1 FROM wiki.dms_account
                WHERE id=? AND enabled AND session_version=? AND role=? AND must_change=?)
                """,
                Boolean.class,
                id,
                version,
                role,
                pending));
    }

    public List<UserAccount> list() {
        return db.query(
                """
                SELECT id,display_name,username,role,enabled,must_change,session_version
                FROM wiki.dms_account ORDER BY username
                """,
                (r, i) ->
                        new UserAccount(
                                r.getLong(1),
                                r.getString(2),
                                r.getString(3),
                                r.getString(4),
                                r.getBoolean(5),
                                r.getBoolean(6),
                                r.getLong(7)));
    }

    public int create(EditUser e, String hash) {
        return db.update(
                """
                INSERT INTO wiki.dms_account(display_name,username,role,enabled,password_hash,must_change)
                VALUES (?,?,?,?,?,true) ON CONFLICT (username) DO NOTHING
                """,
                e.name(),
                e.username(),
                e.role(),
                e.enabled(),
                hash);
    }

    public void lockAccounts() {
        db.execute("LOCK TABLE wiki.dms_account IN SHARE ROW EXCLUSIVE MODE");
    }

    public void update(long id, EditUser e, boolean pending, String hash) {
        db.update(
                """
                UPDATE wiki.dms_account SET display_name=?, username=?, role=?, enabled=?, must_change=?,
                password_hash=COALESCE(?,password_hash),session_version=session_version+1 WHERE id=?
                """,
                e.name(),
                e.username(),
                e.role(),
                e.enabled(),
                pending,
                hash,
                id);
    }
}
