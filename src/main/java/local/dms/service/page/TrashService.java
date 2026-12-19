package local.dms.service.page;

import local.dms.domain.dto.page.PurgeConfirmation;
import local.dms.domain.dto.page.TrashedPage;
import local.dms.repository.page.PageRepository;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Soft delete, restore and permanent delete of single pages. */
@org.springframework.stereotype.Service
public class TrashService {
    private final PageRepository db;

    public TrashService(PageRepository db) {
        this.db = db;
    }

    public List<TrashedPage> trash() {
        return db.removed();
    }

    /** Moves a page to Trash; 409 if it is already deleted or still has live children. */
    @Transactional
    public void remove(long id) {
        PageTree.lockPageSpace(db, id);
        if (db.remove(id) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    /** Deletes a trashed page for good; the caller must repeat its exact title as confirmation. */
    @Transactional
    public void purge(long id, PurgeConfirmation confirmation) {
        PageTree.lockPageSpace(db, id);
        if (db.purge(id, confirmation.title()) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    /**
     * Restores a trashed page as PRIVATE. If its parent is still deleted, it comes back at the space
     * root.
     */
    @Transactional
    public void restore(long id) {
        PageTree.lockPageSpace(db, id);
        if (db.restore(id) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
