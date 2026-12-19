package local.dms.service.image;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.controller.image.ImageController;
import local.dms.repository.image.ImageRepository;

import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

class ImageAccessTest {
    @Test
    void anonymousReadsRequireAnActivePublicReferenceEveryTime() {
        var db = mock(JdbcTemplate.class);
        var id = UUID.randomUUID();
        var api = new ImageController(new ImageService(new ImageRepository(db)));
        var row = Map.<String, Object>of("media_type", "image/png", "data", new byte[] {1});
        when(db.queryForMap(contains("p.visibility = 'PUBLIC' AND p.deleted_at IS NULL"), eq(id)))
                .thenReturn(row)
                .thenThrow(new EmptyResultDataAccessException(1));
        var image = api.get(id, null);
        assertArrayEquals(new byte[] {1}, image.getBody());
        assertEquals("no-store", image.getHeaders().getCacheControl());
        assertEquals(
                404,
                assertThrows(ResponseStatusException.class, () -> api.get(id, null))
                        .getStatusCode()
                        .value());
        when(db.queryForMap(notPublic(), eq(id))).thenReturn(row);
        var kla =
                new org.springframework.security.authentication.TestingAuthenticationToken(
                        "reader", null, "ROLE_KLA");
        var admin =
                new org.springframework.security.authentication.TestingAuthenticationToken(
                        "owner", null, "ROLE_ADMIN");
        assertEquals(
                404,
                assertThrows(ResponseStatusException.class, () -> api.get(id, kla))
                        .getStatusCode()
                        .value());
        assertArrayEquals(new byte[] {1}, api.get(id, admin).getBody());
    }

    private String notPublic() {
        return argThat((String sql) -> sql != null && !sql.contains("visibility"));
    }
}
