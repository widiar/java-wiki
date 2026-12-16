package local.dms.wiki;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

final class PageTree {
    private PageTree() {}

    static void lockSpace(JdbcTemplate db, long space) {
        if (db.queryForList("SELECT id FROM wiki.dms_space WHERE id = ? FOR UPDATE", Long.class, space).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    static long lockPageSpace(JdbcTemplate db, long id) {
        if (id == 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        long space = db.queryForList("SELECT space_id FROM wiki.dms_page WHERE id = ?", Long.class, id)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        lockSpace(db, space);
        return space;
    }

    static void checkParent(JdbcTemplate db, long space, Long parent) {
        if (parent != null && db.queryForList(
                "SELECT id FROM wiki.dms_page WHERE space_id = ? AND id = ? AND deleted_at IS NULL", Long.class, space, parent).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
