package local.dms.service;

import local.dms.repository.PageRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;

import java.util.Set;
import java.util.TreeSet;

public final class GraphReferences {
    private GraphReferences() {}

    public static Set<Long> ids(JsonNode doc) {
        var result = new TreeSet<Long>();
        collect(doc, result);
        return result;
    }

    private static void collect(JsonNode node, Set<Long> ids) {
        if ("graph".equals(node.path("type").asString("")))
            ids.add(node.path("attrs").path("id").asLong());
        for (var child : node.path("content")) collect(child, ids);
    }

    // Called after the conditional page update, while the page row is locked.
    public static void replace(PageRepository db, long page, JsonNode doc) {
        var next = ids(doc);
        var all = new TreeSet<>(db.graphIds(page));
        all.addAll(next);
        for (long graph : all) {
            if (db.lockGraph(graph).isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
        }
        db.clearGraphs(page);
        for (long graph : next) db.linkGraph(page, graph);
    }
}
