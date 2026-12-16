package local.dms.graph;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class GraphTest {
    static final JsonMapper JSON = new JsonMapper();
    static final String GRAPH = """
            {"nodes":[{"id":"a","type":"process","label":"A","x":0,"y":0,"width":160,"height":90,"color":"blue"}],
             "edges":[],"groups":[]}
            """;
    @Test
    void rejectsInvalidNamesAndUnexpectedInstructions() {
        var valid = JSON.readTree(GRAPH);
        assertEquals("Flow", GraphApi.validate(new GraphApi.Input(" Flow ", valid, null, false)));
        assertThrows(ResponseStatusException.class, () -> GraphApi.validate(new GraphApi.Input(" ", valid, null, false)));
        var invalid = JSON.readTree(GRAPH.replace("\"label\"", "\"callback\""));
        assertThrows(ResponseStatusException.class, () -> GraphApi.validate(new GraphApi.Input("F", invalid, null, false)));
    }
    @Test
    void rejectsAStaleUpdate() {
        var api = new GraphApi(org.mockito.Mockito.mock(org.springframework.jdbc.core.JdbcTemplate.class), JSON);
        var input = new GraphApi.Input("Test", JSON.readTree(GRAPH), java.time.Instant.EPOCH, false);
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> api.update(9L, input, () -> "user")).getStatusCode().value());
    }
}
