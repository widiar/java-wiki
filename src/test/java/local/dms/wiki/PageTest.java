package local.dms.wiki;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class PageTest {
    @Test
    void titleIsRequired() {
        assertEquals("A", PageApi.title("  A "));
        assertThrows(ResponseStatusException.class, () -> PageApi.title(" "));
        assertThrows(ResponseStatusException.class, () -> PageApi.title(null));
    }
}
