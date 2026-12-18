package local.dms.service;

import local.dms.domain.dto.CreateSpace;
import local.dms.domain.entity.Space;
import local.dms.repository.PageRepository;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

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

    private static String validName(CreateSpace input) {
        String name = input.name() == null ? "" : input.name().strip();
        if (name.isEmpty() || name.length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return name;
    }

    @Transactional
    public Space rename(long id, CreateSpace input) {
        String name = validName(input);
        try {
            PageTree.lockSpace(db, id);
            String slug = Slugs.forSpace(db, name, id);
            db.renameSpace(id, name, slug);
            return new Space(id, name, slug);
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    @Transactional
    public void move(long id, Long before) {
        db.lockSpaceOrder();
        var ids = list().stream().map(Space::id).toList();
        if (!ids.contains(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        db.orderSpaces(PageTree.insertBefore(ids, id, before));
    }

    public record Deletion(boolean permanent) {}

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

    @Transactional
    public void purge(long id, String name) {
        if (!db.lockTrashedSpace(id, name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        db.purgeSpacePages(id);
        db.deleteEmptySpace(id);
    }

    @Transactional
    public void restore(long id) {
        if (!db.restoreSpace(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    public Space create(CreateSpace input) {
        String name = validName(input);
        try {
            String slug = Slugs.forSpace(db, name, null);
            long id = db.createSpace(name, slug);
            return new Space(id, name, slug);
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
