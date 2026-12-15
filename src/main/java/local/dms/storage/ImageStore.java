package local.dms.storage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ImageStore {
    private final Path directory;
    private final JdbcTemplate db;

    public ImageStore(@Value("${dms.images}") Path directory, JdbcTemplate db) {
        this.directory = directory;
        this.db = db;
    }

    public record Image(UUID id, String type) {}

    public Image save(byte[] data) throws IOException {
        var image = new Image(UUID.randomUUID(), detect(data));
        Files.createDirectories(directory);
        Path file = directory.resolve(image.id().toString());
        Files.createFile(file);
        try {
            Files.write(file, data, StandardOpenOption.WRITE);
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status == STATUS_ROLLED_BACK) {
                            try {
                                Files.deleteIfExists(file);
                            } catch (IOException failure) {
                                org.slf4j.LoggerFactory.getLogger(ImageStore.class)
                                        .error("Gagal membersihkan gambar setelah rollback {}", image.id(), failure);
                            }
                        }
                    }
                });
            }
            db.update("INSERT INTO public.dms_image (id, media_type) VALUES (?, ?)", image.id(), image.type());
        } catch (IOException | RuntimeException failure) {
            Files.deleteIfExists(file);
            throw failure;
        }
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
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Gambar rusak", invalid);
        }
        throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    ResponseEntity<byte[]> read(UUID id) throws IOException {
        try {
            String type = db.queryForObject("SELECT media_type FROM public.dms_image WHERE id = ?", String.class, id);
            return ResponseEntity.ok().contentType(MediaType.parseMediaType(type))
                    .body(Files.readAllBytes(directory.resolve(id.toString())));
        } catch (EmptyResultDataAccessException missing) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
