package local.dms.repository;

import local.dms.domain.entity.Image;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.*;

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
