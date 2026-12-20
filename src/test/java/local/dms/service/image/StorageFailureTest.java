package local.dms.service.image;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.repository.image.ImageRepository;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

class StorageFailureTest {
    private final JdbcTemplate db = mock(JdbcTemplate.class);

    @Test
    void readFailureIsNotAFalseSuccessOrAnEmptyImage() {
        var store = new ImageService(new ImageRepository(db));
        var id = UUID.randomUUID();
        when(db.queryForMap(anyString(), eq(id)))
                .thenThrow(new EmptyResultDataAccessException(1))
                .thenThrow(new DataAccessResourceFailureException("offline"));
        assertEquals(
                404,
                assertThrows(ResponseStatusException.class, () -> store.read(id, false))
                        .getStatusCode()
                        .value());
        assertThrows(DataAccessResourceFailureException.class, () -> store.read(id, false));
    }

    @Test
    void prepareValidatesWithoutTouchingTheDatabase() throws Exception {
        var store = new ImageService(new ImageRepository(db));
        var out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(
                new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", out);
        var upload = store.prepare(out.toByteArray());
        assertEquals("image/png", upload.image().type());
        verifyNoInteractions(db);
        store.store(upload);
        verify(db).update(anyString(), eq(upload.image().id()), eq("image/png"), eq(upload.data()));
    }

    @Test
    void noFilesystemWorkerOrDirectoryIsRequired() throws Exception {
        var resource = new org.springframework.core.io.ClassPathResource("application-local.yaml");
        assertFalse(
                resource.getContentAsString(java.nio.charset.StandardCharsets.UTF_8)
                        .contains("dms.images"));
        assertThrows(
                ClassNotFoundException.class,
                () -> Class.forName("local.dms.storage.ImageCleanup"));
    }
}
