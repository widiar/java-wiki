package local.dms.wiki;

import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/spaces")
record SpaceApi(JdbcTemplate db) {
    record Name(String name) {}
    record Space(long id, String name, String slug) {}

    @GetMapping
    List<Space> list() {
        return db.query("SELECT id, name, slug FROM wiki.dms_space ORDER BY name",
                (row, n) -> new Space(row.getLong(1), row.getString(2), row.getString(3)));
    }

    @PostMapping
    Space create(@RequestBody Name input) {
        String name = input.name() == null ? "" : input.name().strip();
        if (name.isEmpty() || name.length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        try {
            String slug = Slugs.forSpace(db, name);
            long id = db.queryForObject("INSERT INTO wiki.dms_space(name, slug) VALUES (?, ?) RETURNING id", Long.class, name, slug);
            return new Space(id, name, slug);
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
