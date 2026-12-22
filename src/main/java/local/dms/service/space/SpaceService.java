package local.dms.service.space;

import local.dms.domain.dto.page.SidebarIcon;
import local.dms.domain.dto.space.CreateSpace;
import local.dms.domain.entity.Space;
import local.dms.repository.page.PageRepository;
import local.dms.service.page.PageTree;
import local.dms.service.page.Slugs;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Spaces are the top-level groups of the page tree (sidebar sections). */
@org.springframework.stereotype.Service
public class SpaceService {
    private final PageRepository db;

    public SpaceService(PageRepository db) {
        this.db = db;
    }

    public List<Space> list() {
        return db.spaces(false);
    }

    public List<Space> trash() {
        return db.spaces(true);
    }

    /** Trimmed space name, 1..120 chars, else 400. */
    private static String validName(CreateSpace input) {
        String name = input.name() == null ? "" : input.name().strip();
        if (name.isEmpty() || name.length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return name;
    }

    /** Renames a space; its slug follows the name and the old slug stays as a redirect. */
    @Transactional
    public Space rename(long id, CreateSpace input) {
        String name = validName(input);
        try {
            PageTree.lockSpace(db, id);
            String slug = Slugs.forSpace(db, name, id);
            String icon = db.renameSpace(id, name, slug);
            return new Space(id, name, slug, icon);
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    public void icon(long id, SidebarIcon input) {
        if (db.spaceIcon(id, input.icon()) != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    /** Moves a space before {@code before} (or to the end) in the sidebar order. */
    @Transactional
    public void move(long id, Long before) {
        db.lockSpaceOrder();
        var ids = list().stream().map(Space::id).toList();
        if (!ids.contains(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        db.orderSpaces(PageTree.insertBefore(ids, id, before));
    }

    /** Result of delete: {@code permanent} is false when the space went to Trash instead. */
    public record Deletion(boolean permanent) {}

    /**
     * A space that has (or ever had) pages goes to Trash with its pages; an empty one is deleted for
     * good right away.
     */
    @Transactional
    public Deletion delete(long id) {
        PageTree.lockSpace(db, id);
        if (db.spaceHasPages(id)) {
            db.trashSpace(id);
            return new Deletion(false);
        }
        db.deleteEmptySpace(id);
        return new Deletion(true);
    }

    /** Deletes a trashed space and all its pages; the caller must repeat the exact space name. */
    @Transactional
    public void purge(long id, String name) {
        if (!db.lockTrashedSpace(id, name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        db.purgeSpacePages(id);
        db.deleteEmptySpace(id);
    }

    /** Restores a trashed space and the pages that were trashed together with it. */
    @Transactional
    public void restore(long id) {
        if (!db.restoreSpace(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    public Space create(CreateSpace input) {
        String name = validName(input);
        try {
            String slug = Slugs.forSpace(db, name, null);
            long id = db.createSpace(name, slug);
            return new Space(id, name, slug, null);
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
