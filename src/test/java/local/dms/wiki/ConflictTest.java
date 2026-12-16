package local.dms.wiki;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConflictTest {
    @Test
    void staleUpdateIsRejected() {
        var db = mock(JdbcTemplate.class);
        var content = new JsonMapper().readTree("{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\"}]}");
        var input = new PageApi.Save("Draf", content, Instant.EPOCH, "PUBLIC");
        var api = new PageApi(db, null);
        var error = assertThrows(ResponseStatusException.class, () -> api.save(1, input, java.util.Map.of(), () -> "tim"));
        assertEquals(409, error.getStatusCode().value());
    }
}
