package local.dms.graph;

import java.util.Set;
import java.util.TreeSet;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

public final class GraphReferences {
    private GraphReferences() {}

    public static Set<Long> ids(JsonNode doc) {
        var result = new TreeSet<Long>();
        collect(doc, result);
        return result;
    }

    private static void collect(JsonNode node, Set<Long> ids) {
        if ("graph".equals(node.path("type").asString(""))) ids.add(node.path("attrs").path("id").asLong());
        for (var child : node.path("content")) collect(child, ids);
    }

    // Called after the conditional page update, while the page row is locked.
    public static void replace(JdbcTemplate db, long page, JsonNode doc) {
        var next = ids(doc);
        var all = new TreeSet<>(db.queryForList(
                "SELECT graph_id FROM wiki.dms_page_graph WHERE page_id=?", Long.class, page));
        all.addAll(next);
        for (long graph : all) {
            if (db.queryForList("SELECT id FROM wiki.dms_graph WHERE id=? FOR UPDATE", Long.class, graph).isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
        }
        db.update("DELETE FROM wiki.dms_page_graph WHERE page_id=?", page);
        for (long graph : next) db.update("INSERT INTO wiki.dms_page_graph(page_id,graph_id) VALUES (?,?)", page, graph);
    }
}
