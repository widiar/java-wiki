package local.dms.service.image;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.web.server.ResponseStatusException;
import local.dms.controller.image.ImageController;
import local.dms.repository.image.ImageRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class DiagramSvgTest {
    private static final String SVG = "<svg xmlns='http://www.w3.org/2000/svg'><text>Overview</text></svg>";

    @Test
    void storesOneSvgAndChecksPublicAccess() {
        var db = mock(JdbcTemplate.class);
        var service = new ImageService(new ImageRepository(db));
        var svg = SVG.getBytes(StandardCharsets.UTF_8);
        var upload = service.prepareDiagramSvg(svg);
        service.store(upload);
        var id = upload.image().id();
        verify(db).update(anyString(), eq(id), eq("image/svg+xml"), eq(svg));
        when(db.queryForMap(contains("p.visibility = 'PUBLIC' AND p.deleted_at IS NULL"), eq(id)))
                .thenReturn(Map.of("media_type", "image/svg+xml", "data", svg));
        var api = new ImageController(service);
        var vector = api.get(id, null);
        assertArrayEquals(svg, vector.getBody());
        assertTrue(vector.getHeaders().getFirst("Content-Security-Policy").contains("sandbox"));
        assertEquals("no-store", vector.getHeaders().getCacheControl());
        assertThrows(ResponseStatusException.class, () -> service.prepare(svg));
        assertThrows(ResponseStatusException.class, () -> service.prepareDiagramSvg("<html/>".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void rejectsActiveContentAndEditorMetadata() {
        for (String bad : new String[] {"<script/>", "<image href='https://example.org'/>",
                "<rect onclick='run()'/>", "<foreignObject><iframe/></foreignObject>"}) {
            assertFalse(DiagramSvg.valid(SVG.replace("<text>", bad + "<text>").getBytes(StandardCharsets.UTF_8)));
        }
        assertFalse(DiagramSvg.valid(("<!DOCTYPE svg>" + SVG).getBytes(StandardCharsets.UTF_8)));
        assertFalse(DiagramSvg.valid(SVG.replace("<svg ", "<svg content='xml' ").getBytes(StandardCharsets.UTF_8)));
    }
}
