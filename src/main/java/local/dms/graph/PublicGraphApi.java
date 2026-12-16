package local.dms.graph;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@RestController
record PublicGraphApi(JdbcTemplate db, JsonMapper json) {
    record Playback(long id, String name, JsonNode definition) {}

    @GetMapping("/api/public/graphs/{id}")
    Playback read(@PathVariable long id) {
        return db.query("""
                SELECT g.id, g.name, g.definition FROM wiki.dms_graph g WHERE g.id=? AND EXISTS (
                  SELECT FROM wiki.dms_page_graph r JOIN wiki.dms_page p ON p.id=r.page_id
                  WHERE r.graph_id=g.id AND p.visibility='PUBLIC' AND p.deleted_at IS NULL)
                """, (rs, i) -> new Playback(rs.getLong(1), rs.getString(2),
                        json.readTree(rs.getString(3))), id).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
