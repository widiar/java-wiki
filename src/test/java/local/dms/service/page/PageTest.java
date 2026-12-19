package local.dms.service.page;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class PageTest {
    @Test
    void titleIsRequired() {
        assertEquals("A", PageService.title("  A "));
        assertThrows(ResponseStatusException.class, () -> PageService.title(" "));
        assertThrows(ResponseStatusException.class, () -> PageService.title(null));
    }
}
