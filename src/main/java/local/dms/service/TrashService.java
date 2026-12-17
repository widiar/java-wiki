package local.dms.service;

import local.dms.domain.dto.PurgeConfirmation;
import local.dms.domain.dto.TrashedPage;
import local.dms.repository.PageRepository;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@org.springframework.stereotype.Service
public class TrashService {
    private final PageRepository db;

    public TrashService(PageRepository db) {
        this.db = db;
    }

    public List<TrashedPage> trash() {
        return db.removed();
    }

    @Transactional
    public void remove(long id) {
        PageTree.lockPageSpace(db, id);
        if (db.remove(id) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    @Transactional
    public void purge(long id, PurgeConfirmation confirmation) {
        PageTree.lockPageSpace(db, id);
        if (db.purge(id, confirmation.title()) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    @Transactional
    public void restore(long id) {
        PageTree.lockPageSpace(db, id);
        if (db.restore(id) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
