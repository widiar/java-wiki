package local.dms.wiki;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/public")
record PublicPageApi(JdbcTemplate db) {
    record Page(long id, String title, String content) {}

    @GetMapping("/pages")
    java.util.List<PublicTree.Item> tree() {
        return PublicTree.project(db.query("""
                SELECT p.id, p.space_id, s.name, p.parent_id, p.title, p.visibility = 'PUBLIC', p.slug, s.slug
                FROM wiki.dms_page p JOIN wiki.dms_space s ON p.space_id=s.id
                WHERE p.deleted_at IS NULL ORDER BY s.name, p.title, p.id
                """, (r, i) -> new PublicTree.Row(r.getLong(1), r.getLong(2), r.getString(3),
                        r.getObject(4, Long.class), r.getString(5), r.getBoolean(6), r.getString(7), r.getString(8))));
    }

    @GetMapping("/resolve")
    long resolve(@RequestParam String space, @RequestParam String slug) {
        return PageApi.resolve(db, space, slug, true);
    }

    @GetMapping("/pages/{id}")
    Page page(@PathVariable long id) {
        return db.query("""
                SELECT id, title, content FROM wiki.dms_page
                WHERE id = ? AND visibility = 'PUBLIC' AND deleted_at IS NULL
                """, (rs, i) -> new Page(rs.getLong(1), rs.getString(2),
                        ReaderDocument.project(rs.getString(3))), id).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
