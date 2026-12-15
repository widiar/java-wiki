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
    record Space(long id, String name) {}

    @GetMapping
    List<Space> list() {
        return db.query("SELECT id, name FROM public.dms_space ORDER BY name",
                (row, n) -> new Space(row.getLong(1), row.getString(2)));
    }

    @PostMapping
    Space create(@RequestBody Name input) {
        String name = input.name() == null ? "" : input.name().strip();
        if (name.isEmpty() || name.length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        try {
            long id = db.queryForObject("INSERT INTO public.dms_space(name) VALUES (?) RETURNING id", Long.class, name);
            return new Space(id, name);
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
