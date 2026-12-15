package local.dms.wiki;

import java.security.Principal;
import java.util.List;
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

    record Create(long space, String title) {}
    record Item(long id, long space, Long parent, String title) {}
    record Page(long id, String title, String content, String author, String modified) {}

    static String title(String value) {
        if (value == null || value.isBlank() || value.length() > 240) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return value.strip();
    }

    @PostMapping
    long create(@RequestBody Create input, Principal user) {
        return db.queryForObject("""
                INSERT INTO public.dms_page(space_id, title, author) VALUES (?, ?, ?) RETURNING id
                """, Long.class, input.space(), title(input.title()), user.getName());
    }

    @GetMapping
    List<Item> list() {
        return db.query("SELECT id, space_id, parent_id, title FROM public.dms_page ORDER BY title, id",
                (r, n) -> new Item(r.getLong(1), r.getLong(2), r.getObject(3, Long.class), r.getString(4)));
    }

    @GetMapping("/{id}")
    Page get(@PathVariable long id) {
        return db.query("SELECT id, title, content, author, modified FROM public.dms_page WHERE id = ?",
                (r, n) -> new Page(r.getLong(1), r.getString(2), r.getString(3), r.getString(4),
                        r.getTimestamp(5).toInstant().toString()), id).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
