package local.dms.graph;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PublicGraphTest {
    @Test
    void publicationAfterOpeningRequiresConfirmationAndVersionMustStillMatch() {
        var db = mock(JdbcTemplate.class);
        var api = new GraphApi(db, GraphTest.JSON);
        var graph = GraphTest.JSON.readTree(GraphTest.GRAPH);
        when(db.queryForList(contains("FOR UPDATE"), eq(Long.class), eq(1L), any())).thenReturn(List.of(1L));
        when(db.queryForObject(contains("visibility"), eq(Boolean.class), eq(1L))).thenReturn(true);
        var input = new GraphApi.Input("Graph", graph, Instant.EPOCH, false);
        var missing = assertThrows(ResponseStatusException.class, () -> api.update(1, input, () -> "User"));
        assertEquals(412, missing.getStatusCode().value());
        var accepted = new GraphApi.Input("Graph", graph, Instant.EPOCH, true);
        var conflict = assertThrows(ResponseStatusException.class, () -> api.update(1, accepted, () -> "User"));
        assertEquals(409, conflict.getStatusCode().value());
    }
}
