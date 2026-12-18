package local.dms.service;

import local.dms.repository.PageRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

final class PageTree {
    private PageTree() {}

    static List<Long> insertBefore(List<Long> siblings, long id, Long before) {
        var ids = new ArrayList<>(siblings);
        ids.remove(Long.valueOf(id));
        int index = before == null ? ids.size() : ids.indexOf(before);
        if (index < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        ids.add(index, id);
        return ids;
    }

    public static void lockSpace(PageRepository db, long space) {
        if (db.lockSpace(space).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    public static long lockPageSpace(PageRepository db, long id) {
        return lockPageSpace(db, id, null);
    }

    static long lockPageSpace(PageRepository db, long id, Long destination) {
        if (id == 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        long space =
                db.pageSpace(id).stream()
                        .findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        // All cross-space operations take locks in ascending order.
        if (destination != null && destination < space) lockSpace(db, destination);
        lockSpace(db, space);
        if (destination != null && destination > space) lockSpace(db, destination);
        if (!db.pageSpace(id).contains(space)) throw new ResponseStatusException(HttpStatus.CONFLICT);
        return space;
    }

    public static void checkParent(PageRepository db, long space, Long parent) {
        if (parent != null && db.parent(space, parent).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
