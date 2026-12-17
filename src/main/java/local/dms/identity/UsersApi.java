package local.dms.identity;

import java.util.List;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/users")
class UsersApi {
    private final JdbcTemplate db;
    private final PasswordEncoder encoder;
    UsersApi(JdbcTemplate db, PasswordEncoder encoder) {
        this.db = db;
        this.encoder = encoder;
    }

    record Account(long id, String name, String username, String role, boolean enabled, boolean mustChange, long version) {}
    record Edit(String name, String username, String role, boolean enabled, boolean reset, long version) {
        Edit {
            if (name == null || name.isBlank() || name.length()>160 || username == null ||
                    username.isBlank() || username.length()>80 || role == null || !Set.of("ADMIN","KLA").contains(role))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            name = name.strip();
            username = username.strip();
        }
    }

    @GetMapping
    List<Account> list() {
        return db.query("""
                SELECT id,display_name,username,role,enabled,must_change,session_version
                FROM wiki.dms_account ORDER BY username
                """,(r,i) -> new Account(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),
                r.getBoolean(5),r.getBoolean(6),r.getLong(7)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void create(@RequestBody Edit e) {
        int added = db.update("""
                INSERT INTO wiki.dms_account(display_name,username,role,enabled,password_hash,must_change)
                VALUES (?,?,?,?,?,true) ON CONFLICT (username) DO NOTHING
                """,e.name(),e.username(),e.role(),e.enabled(),encoder.encode(e.username()));
        if (added == 0) throw new ResponseStatusException(HttpStatus.CONFLICT);
    }

    @PutMapping("/{id}")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable long id, @RequestBody Edit e) {
        // Serialize changes to the set of usable administrators.
        db.execute("LOCK TABLE wiki.dms_account IN SHARE ROW EXCLUSIVE MODE");
        var users = list();
        var old = users.stream().filter(u -> u.id()==id).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (old.version()!=e.version()) throw new ResponseStatusException(HttpStatus.CONFLICT);
        boolean pending = old.mustChange() || e.reset();
        if (old.enabled() && old.role().equals("ADMIN") && !old.mustChange()
                && (!e.enabled() || !e.role().equals("ADMIN") || pending)
                && users.stream().noneMatch(u -> u.id()!=id && u.enabled() && u.role().equals("ADMIN") && !u.mustChange())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT);
        }
        boolean reset = e.reset() || old.mustChange() && !old.username().equals(e.username());
        try {
            db.update("""
                    UPDATE wiki.dms_account SET display_name=?, username=?, role=?, enabled=?, must_change=?,
                    password_hash=COALESCE(?,password_hash),session_version=session_version+1 WHERE id=?
                    """,e.name(),e.username(),e.role(),e.enabled(),pending,reset ? encoder.encode(e.username()) : null,id);
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
