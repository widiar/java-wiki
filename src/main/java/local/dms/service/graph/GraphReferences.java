package local.dms.service.graph;

import local.dms.repository.page.PageRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;

import java.util.Set;
import java.util.TreeSet;

/**
 * Keeps {@code wiki.dms_page_graph} (which pages embed which graphs) in sync with page content.
 * The link table decides whether a graph is public: a graph is readable by guests only while a
 * live PUBLIC page embeds it.
 */
public final class GraphReferences {
    private GraphReferences() {}

    /** Ids of all {@code graph} nodes in a page document (TipTap JSON), sorted. */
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
    /**
     * Replaces the page's graph links with the graphs in {@code doc}.
     *
     * <p>Locks every old and new graph row in ascending id order (avoids deadlocks) so this cannot
     * interleave with GraphService.update, which checks public exposure under the same lock. An
     * unknown graph id answers 400.
     */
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
