package local.dms.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@ConditionalOnWebApplication
class ImageCleanup {
    private static final Logger LOG = LoggerFactory.getLogger(ImageCleanup.class);
    private final Path directory;
    private final JdbcTemplate db;

    ImageCleanup(@Value("${dms.images}") Path directory, JdbcTemplate db) {
        this.directory = directory;
        this.db = db;
    }

    @Scheduled(fixedDelay = 5000)
    void drain() {
        var pending = db.queryForList("""
                SELECT image_id FROM public.dms_image_cleanup ORDER BY queued_at LIMIT 50
                """, UUID.class);
        for (UUID id : pending) {
            try {
                Files.deleteIfExists(directory.resolve(id.toString()));
                db.update("DELETE FROM public.dms_image_cleanup WHERE image_id = ?", id);
            } catch (IOException failure) {
                LOG.warn("Gagal menghapus gambar {}, akan dicoba ulang", id, failure);
                db.update("UPDATE public.dms_image_cleanup SET queued_at = clock_timestamp() WHERE image_id = ?", id);
            }
        }
    }
}
