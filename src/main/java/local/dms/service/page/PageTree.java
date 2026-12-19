package local.dms.service.page;

import local.dms.repository.page.PageRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

/** Locking and ordering helpers for the page/space tree, shared by page, trash and space services. */
public final class PageTree {
    private PageTree() {}

    /**
     * Returns {@code siblings} with {@code id} moved (or added) right before {@code before}, or at the
     * end when {@code before} is null. 400 if {@code before} is not a sibling.
     */
    public static List<Long> insertBefore(List<Long> siblings, long id, Long before) {
        var ids = new ArrayList<>(siblings);
        ids.remove(Long.valueOf(id));
        int index = before == null ? ids.size() : ids.indexOf(before);
        if (index < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        ids.add(index, id);
        return ids;
    }

    /** Row-locks a live space; 404 if it does not exist or is in Trash. */
    public static void lockSpace(PageRepository db, long space) {
        if (db.lockSpace(space).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    /** Locks the space that holds page {@code id} and returns its id. */
    public static long lockPageSpace(PageRepository db, long id) {
        return lockPageSpace(db, id, null);
    }

    /**
     * Locks the page's space and, for a cross-space move, the destination too, always in ascending id
     * order to avoid deadlocks. Answers 409 if the page moved to another space while we waited.
     */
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

    /** 400 unless {@code parent} is null or a live page in {@code space}. */
    public static void checkParent(PageRepository db, long space, Long parent) {
        if (parent != null && db.parent(space, parent).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
