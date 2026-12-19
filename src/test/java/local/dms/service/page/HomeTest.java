package local.dms.service.page;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.domain.dto.page.MovePage;
import local.dms.domain.dto.page.PurgeConfirmation;
import local.dms.domain.dto.page.SavePage;
import local.dms.repository.page.PageRepository;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

class HomeTest {
    @Test
    void homeCannotMoveOrEnterTrash() {
        var db = mock(JdbcTemplate.class);
        var pages = new PageService(new PageRepository(db), null);
        var trash = new TrashService(new PageRepository(db));
        assertThrows(ResponseStatusException.class, () -> pages.move(0, new MovePage(null)));
        assertThrows(ResponseStatusException.class, () -> trash.remove(0));
        assertThrows(
                ResponseStatusException.class, () -> trash.purge(0, new PurgeConfirmation("Home")));
        var hidden = new SavePage("Home", null, java.time.Instant.EPOCH, "PRIVATE");
        var rejection =
                assertThrows(
                        ResponseStatusException.class,
                        () -> pages.save(0, hidden, java.util.Map.of(), () -> "team"));
        assertEquals(400, rejection.getStatusCode().value());
        verifyNoInteractions(db);
    }
}
