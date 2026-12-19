package local.dms.service.page;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import local.dms.domain.dto.page.SavePage;
import local.dms.repository.page.PageRepository;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

class ConflictTest {
    @Test
    void staleUpdateIsRejected() {
        var db = mock(JdbcTemplate.class);
        var content =
                new JsonMapper()
                        .readTree("{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\"}]}");
        var input = new SavePage("Draf", content, Instant.EPOCH, "PUBLIC");
        when(db.queryForList(startsWith("SELECT space_id FROM"), eq(Long.class), eq(1L)))
                .thenReturn(java.util.List.of(7L));
        when(db.queryForList(startsWith("SELECT id FROM wiki.dms_space"), eq(Long.class), eq(7L)))
                .thenReturn(java.util.List.of(7L));
        when(db.queryForList(startsWith("SELECT space_id, title, slug"), eq(1L)))
                .thenReturn(
                        java.util.List.of(
                                java.util.Map.of("space_id", 7L, "title", "Draf", "slug", "draf")));
        var api = new PageService(new PageRepository(db), null);
        var error =
                assertThrows(
                        ResponseStatusException.class,
                        () -> api.save(1, input, java.util.Map.of(), () -> "tim"));
        assertEquals(409, error.getStatusCode().value());
    }
}

class RenameTest {
    @Test
    void renamingKeepsTheOldSlugAsARedirect() {
        var db = mock(JdbcTemplate.class);
        var content =
                new JsonMapper()
                        .readTree("{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\"}]}");
        when(db.queryForList(startsWith("SELECT space_id FROM"), eq(Long.class), eq(1L)))
                .thenReturn(java.util.List.of(7L));
        when(db.queryForList(startsWith("SELECT id FROM wiki.dms_space"), eq(Long.class), eq(7L)))
                .thenReturn(java.util.List.of(7L));
        when(db.queryForList(startsWith("SELECT space_id, title, slug"), eq(1L)))
                .thenReturn(
                        java.util.List.of(
                                java.util.Map.of("space_id", 7L, "title", "Old", "slug", "old")));
        when(db.queryForList(
                        contains("slug LIKE"),
                        eq(String.class),
                        eq(7L),
                        eq("new-name"),
                        eq("new-name-%"),
                        eq(1L)))
                .thenReturn(java.util.List.of());
        var api = new PageService(new PageRepository(db), null);
        assertThrows(
                ResponseStatusException.class,
                () ->
                        api.save(
                                1,
                                new SavePage("New name", content, Instant.EPOCH, "PRIVATE"),
                                java.util.Map.of(),
                                () -> "tim"));
        verify(db)
                .update(
                        contains("INSERT INTO wiki.dms_page_slug_history"),
                        eq(7L),
                        eq("old"),
                        eq(1L));
        verify(db)
                .update(
                        contains("SET title = ?, slug = ?"),
                        eq("New name"),
                        eq("new-name"),
                        any(),
                        eq("PRIVATE"),
                        eq("tim"),
                        eq(1L),
                        any());
    }
}
