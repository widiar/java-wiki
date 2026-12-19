package local.dms.service;

import local.dms.domain.entity.Image;
import local.dms.repository.ImageRepository;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

@Service
public class ImageService {
    private final ImageRepository db;

    public ImageService(ImageRepository db) {
        this.db = db;
    }

    public Image save(byte[] data) {
        var image = new Image(UUID.randomUUID(), detect(data));
        db.insert(image, data);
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
                    if (!Set.of("png", "jpeg", "webp").contains(format))
                        throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
                    long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                    if (pixels > 40_000_000) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
                    // Decode the whole stream to catch corrupt data, but keep at most ~1 MP in memory:
                    // a full 40 MP decode needs ~160 MB of heap per upload.
                    var param = reader.getDefaultReadParam();
                    int step = (int) Math.ceil(Math.sqrt(pixels / 1_000_000.0));
                    if (step > 1) param.setSourceSubsampling(step, step, 0, 0);
                    if (reader.read(0, param) != null) {
                        return "image/" + format;
                    }
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException | IllegalArgumentException invalid) {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Corrupt image", invalid);
        }
        throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    public ResponseEntity<byte[]> read(UUID id, boolean publicOnly) {
        try {
            var row = db.read(id, publicOnly);
            return ResponseEntity.ok()
                    .cacheControl(org.springframework.http.CacheControl.noStore())
                    .contentType(MediaType.parseMediaType((String) row.get("media_type")))
                    .body((byte[]) row.get("data"));
        } catch (EmptyResultDataAccessException missing) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
