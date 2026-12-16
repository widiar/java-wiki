package local.dms.storage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ImageStore {
    private final JdbcTemplate db;

    public ImageStore(JdbcTemplate db) {
        this.db = db;
    }

    public record Image(UUID id, String type) {}

    public Image save(byte[] data) {
        var image = new Image(UUID.randomUUID(), detect(data));
        db.update("INSERT INTO wiki.dms_image (id, media_type, data) VALUES (?, ?, ?)",
                image.id(), image.type(), data);
        return image;
    }

    private String detect(byte[] data) {
        if (data.length > 5242880) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
        }
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(input);
            if (readers.hasNext()) {
                var reader = readers.next();
                try {
                    String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                    reader.setInput(input);
                    if (Set.of("png", "jpeg", "webp").contains(format)
                            && (long) reader.getWidth(0) * reader.getHeight(0) <= 40_000_000
                            && reader.read(0) != null) {
                        return "image/" + format;
                    }
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException | IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Corrupt image", invalid);
        }
        throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    ResponseEntity<byte[]> read(UUID id, boolean publicOnly) {
        String sql = "SELECT media_type, data FROM wiki.dms_image i WHERE i.id = ?";
        if (publicOnly) sql += """
                 AND EXISTS (SELECT FROM wiki.dms_page_image r JOIN wiki.dms_page p ON p.id = r.page_id
                             WHERE r.image_id = i.id AND p.visibility = 'PUBLIC' AND p.deleted_at IS NULL)
                """;
        try {
            var row = db.queryForMap(sql, id);
            return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).contentType(MediaType.parseMediaType((String) row.get("media_type")))
                    .body((byte[]) row.get("data"));
        } catch (EmptyResultDataAccessException missing) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
