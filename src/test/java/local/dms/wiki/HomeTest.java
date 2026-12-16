package local.dms.wiki;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HomeTest {
    @Test
    void homeCannotMoveOrEnterTrash() {
        var db = mock(JdbcTemplate.class);
        var pages = new PageApi(db, null);
        var trash = new TrashApi(db);
        assertThrows(ResponseStatusException.class, () -> pages.move(0, new PageApi.Destination(null)));
        assertThrows(ResponseStatusException.class, () -> trash.remove(0));
        assertThrows(ResponseStatusException.class, () -> trash.purge(0, new TrashApi.Confirmation("Home")));
        var hidden = new PageApi.Save("Home", null, java.time.Instant.EPOCH, "PRIVATE");
        var rejection = assertThrows(ResponseStatusException.class,
                () -> pages.save(0, hidden, java.util.Map.of(), () -> "team"));
        assertEquals(400, rejection.getStatusCode().value());
        verifyNoInteractions(db);
    }
}
