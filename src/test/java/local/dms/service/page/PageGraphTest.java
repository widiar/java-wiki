package local.dms.service.page;

import local.dms.repository.page.PageRepository;
import local.dms.service.graph.GraphReferences;
import local.dms.util.page.DocumentValidator;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PageGraphTest {
    @Test
    void collectsUniqueIdsAndRejectsMissingGraphs() {
        var doc = new JsonMapper().readTree("""
          {"type":"doc","content":[{"type":"graph","attrs":{"id":7}},
          {"type":"blockquote","content":[{"type":"graph","attrs":{"id":7}}]}]}
          """);
        DocumentValidator.validate(doc);
        assertEquals(Set.of(7L), GraphReferences.ids(doc));
        assertThrows(ResponseStatusException.class, () -> GraphReferences.replace(new PageRepository(mock(JdbcTemplate.class)), 1L, doc));
        assertThrows(ResponseStatusException.class, () -> DocumentValidator.validate(new JsonMapper().readTree("""
          {"type":"doc","content":[{"type":"graph","attrs":{"id":0}}]}
          """)));
    }
}
