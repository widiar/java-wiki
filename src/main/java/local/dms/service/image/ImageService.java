package local.dms.service.image;

import local.dms.domain.entity.Image;
import local.dms.repository.image.ImageRepository;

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

/** Stores uploaded page images in the database and serves them back. */
@Service
public class ImageService {
    private final ImageRepository db;

    public ImageService(ImageRepository db) {
        this.db = db;
    }

    /** A validated upload with its new random id, not stored yet. */
    public record Upload(Image image, byte[] data) {}

    /** Validates the upload and stores it under a new random id. */
    public Image save(byte[] data) {
        var upload = prepare(data);
        store(upload);
        return upload.image();
    }

    /**
     * Validates and decodes the upload without touching the database, so callers can run this slow
     * step before they open a transaction.
     */
    public Upload prepare(byte[] data) {
        return new Upload(new Image(UUID.randomUUID(), detect(data)), data);
    }

    public Upload prepareDiagramSvg(byte[] data) {
        if (data.length > 5242880) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
        if (!DiagramSvg.valid(data)) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        return new Upload(new Image(UUID.randomUUID(), "image/svg+xml"), data);
    }

    public void store(Upload upload) {
        db.insert(upload.image(), upload.data());
    }

    /**
     * Returns the media type of a valid PNG, JPEG or WebP image, judged by its content, not by its
     * name. Rejects files over 5 MB (413), other formats, images over 40 megapixels and data that
     * fails to decode (415).
     */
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

    /**
     * Image bytes with {@code no-store}, so a browser never keeps an image after its page becomes
     * private. With {@code publicOnly}, only images used by a live PUBLIC page are found.
     */
    public ResponseEntity<byte[]> read(UUID id, boolean publicOnly) {
        try {
            var row = db.read(id, publicOnly);
            var response = ResponseEntity.ok();
            if ("image/svg+xml".equals(row.get("media_type"))) {
                response.header("Content-Disposition", "attachment; filename=diagram.svg")
                        .header("X-Content-Type-Options", "nosniff")
                        .header("Content-Security-Policy",
                                "sandbox; default-src 'none'; style-src 'unsafe-inline'; img-src data:; font-src data:");
            }
            return response
                    .cacheControl(org.springframework.http.CacheControl.noStore())
                    .contentType(MediaType.parseMediaType((String) row.get("media_type")))
                    .body((byte[]) row.get("data"));
        } catch (EmptyResultDataAccessException missing) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
