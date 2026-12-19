package local.dms.service.graph;

import static org.junit.jupiter.api.Assertions.*;

import local.dms.domain.dto.graph.SaveGraph;
import local.dms.repository.graph.GraphRepository;
import local.dms.util.graph.GraphValidator;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.json.JsonMapper;

class GraphTest {
    static final JsonMapper JSON = new JsonMapper();
    static final String GRAPH =
            """
            {"nodes":[{"id":"a","type":"process","label":"A","x":0,"y":0,"width":160,"height":90,"color":"blue"}],
             "edges":[],"groups":[]}
            """;

    @Test
    void supportsOptionalTextSublabelsOnNodesAndConnections() {
        var graph = JSON.readTree(GRAPH);
        var node = (tools.jackson.databind.node.ObjectNode) graph.get("nodes").get(0);
        node.put("sublabel", "Source");
        var edges = (tools.jackson.databind.node.ArrayNode) graph.get("edges");
        var edge = edges.addObject();
        edge.put("id", "loop")
                .put("from", "a")
                .put("to", "a")
                .put("color", "blue")
                .put("fromPort", "right")
                .put("toPort", "top")
                .put("label", "")
                .put("sublabel", "Retry");
        GraphValidator.validate(graph);
        edge.put("sublabel", "x".repeat(241));
        assertThrows(ResponseStatusException.class, () -> GraphValidator.validate(graph));
        edge.put("sublabel", "");
        node.put("sublabel", true);
        assertThrows(ResponseStatusException.class, () -> GraphValidator.validate(graph));
    }

    @Test
    void acceptsOnlyBooleanOverridesOnConditionalNodes() {
        var graph = JSON.readTree(GRAPH);
        var process = (tools.jackson.databind.node.ObjectNode) graph.get("nodes").get(0);
        process.put("condition", false);
        assertThrows(ResponseStatusException.class, () -> GraphValidator.validate(graph));
        process.put("type", "conditional");
        GraphValidator.validate(graph);
        process.put("condition", true);
        GraphValidator.validate(graph);
        process.put("condition", "false");
        assertThrows(ResponseStatusException.class, () -> GraphValidator.validate(graph));
    }

    @Test
    void rejectsInvalidNamesAndUnexpectedInstructions() {
        var valid = JSON.readTree(GRAPH);
        assertEquals("Flow", GraphService.validate(new SaveGraph(" Flow ", valid, null, false)));
        assertThrows(
                ResponseStatusException.class,
                () -> GraphService.validate(new SaveGraph(" ", valid, null, false)));
        var invalid = JSON.readTree(GRAPH.replace("\"label\"", "\"callback\""));
        assertThrows(
                ResponseStatusException.class,
                () -> GraphService.validate(new SaveGraph("F", invalid, null, false)));
    }

    @Test
    void rejectsAStaleUpdate() {
        var api =
                new GraphService(
                        new GraphRepository(
                                org.mockito.Mockito.mock(
                                        org.springframework.jdbc.core.JdbcTemplate.class),
                                JSON));
        var input = new SaveGraph("Test", JSON.readTree(GRAPH), java.time.Instant.EPOCH, false);
        assertEquals(
                409,
                assertThrows(
                                ResponseStatusException.class,
                                () -> api.update(9L, input, () -> "user"))
                        .getStatusCode()
                        .value());
    }
}
