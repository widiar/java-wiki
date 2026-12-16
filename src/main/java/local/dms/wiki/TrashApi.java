package local.dms.wiki;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
class TrashApi {
    private final JdbcTemplate db;

    TrashApi(JdbcTemplate db) {
        this.db = db;
    }

    record Removed(long id, String title, String space) {}
    record Confirmation(String title) {}

    @GetMapping("/api/trash")
    List<Removed> trash() {
        return db.query("""
                SELECT p.id, p.title, s.name FROM wiki.dms_page p JOIN wiki.dms_space s ON s.id=p.space_id
                WHERE p.deleted_at IS NOT NULL ORDER BY p.deleted_at DESC
                """, (row, n) -> new Removed(row.getLong(1), row.getString(2), row.getString(3)));
    }

    @Transactional
    @DeleteMapping("/api/pages/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable long id) {
        PageTree.lockPageSpace(db, id);
        if (db.update("""
                UPDATE wiki.dms_page SET deleted_at = now(), modified = clock_timestamp()
                WHERE id = ? AND deleted_at IS NULL
                AND NOT EXISTS (SELECT FROM wiki.dms_page WHERE parent_id = ? AND deleted_at IS NULL)
                """, id, id) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    @Transactional
    @DeleteMapping("/api/trash/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void purge(@PathVariable long id, @RequestBody Confirmation confirmation) {
        PageTree.lockPageSpace(db, id);
        if (db.update("DELETE FROM wiki.dms_page WHERE id = ? AND deleted_at IS NOT NULL AND title = ?",
                id, confirmation.title()) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    @Transactional
    @PostMapping("/api/trash/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void restore(@PathVariable long id) {
        PageTree.lockPageSpace(db, id);
        if (db.update("""
                UPDATE wiki.dms_page p SET deleted_at = NULL, visibility = 'PRIVATE', modified = clock_timestamp(),
                    parent_id = (SELECT id FROM wiki.dms_page parent
                                 WHERE parent.id = p.parent_id AND parent.deleted_at IS NULL)
                WHERE p.id = ? AND p.deleted_at IS NOT NULL
                """, id) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
