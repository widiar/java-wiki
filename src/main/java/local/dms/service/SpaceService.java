package local.dms.service;

import local.dms.domain.dto.CreateSpace;
import local.dms.domain.entity.Space;
import local.dms.repository.PageRepository;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@org.springframework.stereotype.Service
public record SpaceService(PageRepository db) {

    public List<Space> list() {
        return db.spaces();
    }

    public Space create(CreateSpace input) {
        String name = input.name() == null ? "" : input.name().strip();
        if (name.isEmpty() || name.length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        try {
            String slug = Slugs.forSpace(db, name);
            long id = db.createSpace(name, slug);
            return new Space(id, name, slug);
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
