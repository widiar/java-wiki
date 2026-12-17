package local.dms.service;

import local.dms.repository.PageRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class PageTree {
    private PageTree() {}

    public static void lockSpace(PageRepository db, long space) {
        if (db.lockSpace(space).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    public static long lockPageSpace(PageRepository db, long id) {
        if (id == 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        long space =
                db.pageSpace(id).stream()
                        .findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        lockSpace(db, space);
        return space;
    }

    public static void checkParent(PageRepository db, long space, Long parent) {
        if (parent != null && db.parent(space, parent).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
