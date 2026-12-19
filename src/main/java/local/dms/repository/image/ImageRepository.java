package local.dms.repository.image;

import local.dms.domain.entity.Image;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.*;

/** SQL access to {@code wiki.dms_image} (bytes stored in the row). */
@Repository
public class ImageRepository {
    private final JdbcTemplate db;

    public ImageRepository(JdbcTemplate db) {
        this.db = db;
    }

    public void insert(Image image, byte[] data) {
        db.update(
                "INSERT INTO wiki.dms_image (id, media_type, data) VALUES (?, ?, ?)",
                image.id(),
                image.type(),
                data);
    }

    /**
     * Loads one image. {@code publicOnly} adds the guest rule: the image must be linked (via
     * {@code dms_page_image}) to a non-deleted PUBLIC page. Throws EmptyResultDataAccessException
     * when not found.
     */
    public Map<String, Object> read(UUID id, boolean publicOnly) {
        String sql = "SELECT media_type, data FROM wiki.dms_image i WHERE i.id = ?";
        if (publicOnly)
            sql +=
                    """
                     AND EXISTS (SELECT FROM wiki.dms_page_image r JOIN wiki.dms_page p ON p.id = r.page_id
                                 WHERE r.image_id = i.id AND p.visibility = 'PUBLIC' AND p.deleted_at IS NULL)
                    """;
        return db.queryForMap(sql, id);
    }
}
