package local.dms.service;

import local.dms.domain.dto.GraphDetails;
import local.dms.domain.dto.GraphItem;
import local.dms.domain.dto.SaveGraph;
import local.dms.repository.GraphRepository;
import local.dms.util.GraphValidator;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;

@org.springframework.stereotype.Service
public class GraphService {
    private final GraphRepository db;

    public GraphService(GraphRepository db) {
        this.db = db;
    }

    static String validate(SaveGraph input) {
        GraphValidator.validate(input.definition());
        if (input.name() == null || input.name().isBlank() || input.name().length() > 240) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return input.name().strip();
    }

    public GraphDetails create(SaveGraph input, Principal member) {
        return db.create(validate(input), input.definition().toString(), member.getName());
    }

    public java.util.List<GraphItem> list() {
        return db.list();
    }

    public GraphDetails get(long id) {
        return db.find(id).stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @org.springframework.transaction.annotation.Transactional
    public GraphDetails update(long id, SaveGraph input, Principal member) {
        String name = validate(input);
        if (input.modified() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var locked = db.lockVersion(id, java.sql.Timestamp.from(input.modified()));
        if (locked.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT);
        // Separate statement after acquiring the lock sees concurrent page publications.
        boolean visible = Boolean.TRUE.equals(db.isPublic(id));
        if (visible && !input.confirmPublic())
            throw new ResponseStatusException(HttpStatus.PRECONDITION_FAILED);
        return db
                .update(
                        id,
                        name,
                        input.definition().toString(),
                        member.getName(),
                        java.sql.Timestamp.from(input.modified()))
                .stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT));
    }
}
