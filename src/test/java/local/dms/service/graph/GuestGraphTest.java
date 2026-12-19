package local.dms.service.graph;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.domain.dto.graph.GraphPlayback;
import local.dms.repository.graph.GraphRepository;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

class GuestGraphTest {
    @Test
    void returnsNoMetadataForUnpublishedGraphs() {
        var db = mock(JdbcTemplate.class);
        var api = new PublicGraphService(new GraphRepository(db, GraphTest.JSON));
        var failure = assertThrows(ResponseStatusException.class, () -> api.read(8L));
        assertEquals(404, failure.getStatusCode().value());
        verify(db)
                .query(
                        contains("p.visibility='PUBLIC' AND p.deleted_at IS NULL"),
                        org.mockito.ArgumentMatchers
                                .<org.springframework.jdbc.core.RowMapper<GraphPlayback>>any(),
                        eq(8L));
        assertEquals(3, GraphPlayback.class.getRecordComponents().length);
    }
}
