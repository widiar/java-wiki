package local.dms.wiki;

import java.security.Principal;
import java.time.Instant;
import java.sql.Timestamp;
import tools.jackson.databind.JsonNode;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/pages")
class PageApi {
    private final JdbcTemplate db;

    PageApi(JdbcTemplate db) {
        this.db = db;
    }

    record Create(long space, String title, Long parent) {}
    record Item(long id, long space, Long parent, String title) {}
    record Page(long id, String title, String content, String author, String modified) {}

    static String title(String value) {
        if (value == null || value.isBlank() || value.length() > 240) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return value.strip();
    }

    @Transactional
    @PostMapping
    long create(@RequestBody Create input, Principal user) {
        PageTree.lockSpace(db, input.space());
        PageTree.checkParent(db, input.space(), input.parent());
        return db.queryForObject("""
                INSERT INTO public.dms_page(space_id, title, author, parent_id) VALUES (?, ?, ?, ?) RETURNING id
                """, Long.class, input.space(), title(input.title()), user.getName(), input.parent());
    }

    record Destination(Long parent) {}

    @Transactional
    @PostMapping("/{id}/move")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void move(@PathVariable long id, @RequestBody Destination target) {
        long space = PageTree.lockPageSpace(db, id);
        PageTree.checkParent(db, space, target.parent());
        if (target.parent() != null && db.queryForObject("""
                WITH RECURSIVE ancestors AS (
                    SELECT id, parent_id FROM public.dms_page WHERE id = ?
                    UNION
                    SELECT p.id, p.parent_id FROM public.dms_page p JOIN ancestors a ON p.id = a.parent_id
                ) SELECT EXISTS (SELECT FROM ancestors WHERE id = ?)
                """, Boolean.class, target.parent(), id)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (db.update("UPDATE public.dms_page SET parent_id = ?, modified = clock_timestamp() WHERE id = ? AND deleted_at IS NULL",
                target.parent(), id) != 1) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping
    List<Item> list() {
        return db.query("SELECT id, space_id, parent_id, title FROM public.dms_page WHERE deleted_at IS NULL ORDER BY title, id",
                (r, n) -> new Item(r.getLong(1), r.getLong(2), r.getObject(3, Long.class), r.getString(4)));
    }

    @GetMapping("/{id}")
    Page get(@PathVariable long id) {
        return db.query("SELECT id, title, content, author, modified FROM public.dms_page WHERE id = ? AND deleted_at IS NULL",
                (r, n) -> new Page(r.getLong(1), r.getString(2), r.getString(3), r.getString(4),
                        r.getTimestamp(5).toInstant().toString()), id).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    record Save(String title, JsonNode content, Instant modified) {}

    @Transactional
    @PutMapping("/{id}")
    Page save(@PathVariable long id, @RequestBody Save input, Principal user) {
        if (input.modified() == null || input.content() == null || !"doc".equals(input.content().path("type").asString(""))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (db.update("""
                UPDATE public.dms_page SET title = ?, content = ?::jsonb, author = ?, modified = GREATEST(clock_timestamp(), modified + interval '1 microsecond')
                WHERE id = ? AND deleted_at IS NULL AND modified = ?
                """, title(input.title()), input.content().toString(), user.getName(), id, Timestamp.from(input.modified())) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        return get(id);
    }
}
