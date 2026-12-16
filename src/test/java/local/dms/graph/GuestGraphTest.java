package local.dms.graph;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GuestGraphTest {
    @Test
    void returnsNoMetadataForUnpublishedGraphs() {
        var db = mock(JdbcTemplate.class);
        var api = new PublicGraphApi(db, GraphTest.JSON);
        var failure = assertThrows(ResponseStatusException.class, () -> api.read(8L));
        assertEquals(404, failure.getStatusCode().value());
        verify(db).query(contains("p.visibility='PUBLIC' AND p.deleted_at IS NULL"),
                org.mockito.ArgumentMatchers.<org.springframework.jdbc.core.RowMapper<PublicGraphApi.Playback>>any(), eq(8L));
        assertEquals(3, PublicGraphApi.Playback.class.getRecordComponents().length);
    }
}
