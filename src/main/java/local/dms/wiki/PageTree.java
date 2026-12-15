package local.dms.wiki;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

final class PageTree {
    private PageTree() {}

    static void lockSpace(JdbcTemplate db, long space) {
        if (db.queryForList("SELECT id FROM public.dms_space WHERE id = ? FOR UPDATE", Long.class, space).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    static void checkParent(JdbcTemplate db, long space, Long parent) {
        if (parent != null && db.queryForList(
                "SELECT id FROM public.dms_page WHERE space_id = ? AND id = ?", Long.class, space, parent).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
