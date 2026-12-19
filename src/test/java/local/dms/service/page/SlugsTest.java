package local.dms.service.page;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import local.dms.repository.page.PageRepository;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

class SlugsTest {
    @Test
    void slugsFollowTheTitle() {
        assertEquals("getting-started", Slugs.base("  Getting Started! ", "page"));
        assertEquals("api-v2-0-notes", Slugs.base("API v2.0 — Notes", "page"));
        assertEquals("page", Slugs.base("—", "page"));
        String longSlug = Slugs.base("a ".repeat(100), "page");
        assertTrue(longSlug.length() <= 72 && !longSlug.endsWith("-"), longSlug);
    }

    @Test
    void duplicateTitlesInASpaceGetTheNextFreeSuffix() {
        assertEquals("intro", Slugs.unique("intro", List.of("intro-2")));
        assertEquals("intro-3", Slugs.unique("intro", List.of("intro", "intro-2")));
        var db = mock(JdbcTemplate.class);
        when(db.queryForList(
                        anyString(), eq(String.class), eq(7L), eq("intro"), eq("intro-%"), eq(9L)))
                .thenReturn(List.of("intro"));
        assertEquals("intro-2", Slugs.forPage(new PageRepository(db), 7, "Intro", 9L));
    }
}
