package local.dms.service.page;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.repository.page.PageRepository;
import local.dms.util.page.ReaderDocument;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

class PublicPageTest {
    @Test
    void removesPrivateAttributesAtAnyDepth() {
        var json =
                ReaderDocument.project(
                        """
                        {"type":"doc","author":"secret","content":[{"type":"blockquote","content":[
                        {"type":"diagram","attrs":{"id":"preview","xml":"secret","other":"secret"}},
                        {"type":"paragraph","attrs":{"parent":"secret"},"content":[{"type":"text","text":"visible"}]}]}]}
                        """);
        assertFalse(json.contains("secret"));
        assertTrue(json.contains("visible"));
        assertTrue(json.contains("preview"));
    }

    @Test
    void missingOrInaccessiblePageIsNotFound() {
        var api = new PublicPageService(new PageRepository(mock(JdbcTemplate.class)));
        assertEquals(
                404,
                assertThrows(ResponseStatusException.class, () -> api.page(1))
                        .getStatusCode()
                        .value());
    }

    @Test
    void exposesOnlyPreviewIdsAndNamesForDiagramPages() {
        var json =
                ReaderDocument.project(
                        """
                        {"type":"diagram","attrs":{"id":"a","xml":"secret","pages":[
                          {"id":"a","name":"Overview","xml":"secret"},{"id":"b","name":"Details","private":"secret"}]}}
                        """);
        assertFalse(json.contains("secret"));
        assertTrue(json.contains("Overview"));
        assertTrue(json.contains("Details"));
        assertTrue(json.contains("\"id\":\"b\""));
    }
}
