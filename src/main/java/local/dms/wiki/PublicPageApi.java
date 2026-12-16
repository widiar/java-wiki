package local.dms.wiki;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/public")
record PublicPageApi(JdbcTemplate db) {
    record Page(long id, String title, String content) {}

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
