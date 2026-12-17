package local.dms.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.repository.ImageRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Base64;

import javax.imageio.ImageIO;

class ImageTest {
    JdbcTemplate db = mock(JdbcTemplate.class);

    @ParameterizedTest
    @ValueSource(strings = {"png", "jpeg", "webp"})
    void storesImagesByIdAndEnforcesExactLimit(String format) throws Exception {
        var bytes = new ByteArrayOutputStream();
        if (format.equals("webp")) {
            bytes.write(
                    Base64.getDecoder()
                            .decode(
                                    "UklGRjgAAABXRUJQVlA4ICwAAACQAQCdASoEAAQAAgA0JaACdLoAA5gA/vmTb/+QH/+QH/+QH/8gP+IXeyAwAA=="));
        } else {
            ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), format, bytes);
        }
        var store = new ImageService(new ImageRepository(db));
        byte[] content = Arrays.copyOf(bytes.toByteArray(), 5242880);
        var image = store.save(content);
        assertEquals("image/" + format, image.type());
        verify(db).update(anyString(), eq(image.id()), eq(image.type()), eq(content));
        when(db.queryForMap(anyString(), eq(image.id())))
                .thenReturn(java.util.Map.of("media_type", image.type(), "data", content));
        var reopened = new ImageService(new ImageRepository(db));
        assertArrayEquals(content, reopened.read(image.id(), false).getBody());
        assertEquals(
                413,
                assertThrows(
                                ResponseStatusException.class,
                                () -> store.save(Arrays.copyOf(content, 5242881)))
                        .getStatusCode()
                        .value());
    }

    @Test
    void rejectsFakeImages() {
        var store = new ImageService(new ImageRepository(db));
        assertEquals(
                415,
                assertThrows(ResponseStatusException.class, () -> store.save("fake".getBytes()))
                        .getStatusCode()
                        .value());
        verifyNoInteractions(db);
    }
}
