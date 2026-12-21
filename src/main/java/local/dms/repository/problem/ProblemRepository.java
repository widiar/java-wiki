package local.dms.repository.problem;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ProblemRepository {
    private final JdbcTemplate db;

    public ProblemRepository(JdbcTemplate db) {
        this.db = db;
    }

    public record ProblemRow(
            long id,
            LocalDate date,
            String title,
            String category,
            String explanation,
            String explanationImagesJson,
            String pic,
            String stepsJson,
            String createdBy,
            Instant updatedAt) {}

    private static final String FIELDS =
            "id, problem_date, title, category, explanation, explanation_images::text, pic,"
                    + " steps::text, created_by, updated_at";

    private static ProblemRow mapRow(java.sql.ResultSet r, int i) throws java.sql.SQLException {
        Timestamp updated = r.getTimestamp(10);
        return new ProblemRow(
                r.getLong(1),
                r.getObject(2, LocalDate.class),
                r.getString(3),
                r.getString(4),
                r.getString(5),
                r.getString(6),
                r.getString(7),
                r.getString(8),
                r.getString(9),
                updated.toInstant());
    }

    public List<ProblemRow> list() {
        return db.query(
                "SELECT " + FIELDS + " FROM wiki.dms_problem ORDER BY problem_date DESC, id DESC",
                ProblemRepository::mapRow);
    }

    public Optional<ProblemRow> find(long id) {
        return db.query(
                        "SELECT " + FIELDS + " FROM wiki.dms_problem WHERE id = ?",
                        ProblemRepository::mapRow,
                        id)
                .stream()
                .findFirst();
    }

    public long insert(
            LocalDate date,
            String title,
            String category,
            String explanation,
            String explanationImagesJson,
            String pic,
            String stepsJson,
            String createdBy) {
        return db.queryForObject(
                """
                INSERT INTO wiki.dms_problem(
                    problem_date, title, category, explanation, explanation_images, pic, steps, created_by)
                VALUES (?, ?, ?, ?, ?::jsonb, ?, ?::jsonb, ?)
                RETURNING id
                """,
                Long.class,
                date,
                title,
                category,
                explanation,
                explanationImagesJson,
                pic,
                stepsJson,
                createdBy);
    }

    public int update(
            long id,
            LocalDate date,
            String title,
            String category,
            String explanation,
            String explanationImagesJson,
            String pic,
            String stepsJson) {
        return db.update(
                """
                UPDATE wiki.dms_problem
                SET problem_date = ?, title = ?, category = ?, explanation = ?,
                    explanation_images = ?::jsonb, pic = ?, steps = ?::jsonb,
                    updated_at = clock_timestamp()
                WHERE id = ?
                """,
                date,
                title,
                category,
                explanation,
                explanationImagesJson,
                pic,
                stepsJson,
                id);
    }

    public int delete(long id) {
        return db.update("DELETE FROM wiki.dms_problem WHERE id = ?", id);
    }

    public List<UUID> lockImage(UUID stored) {
        return db.queryForList(
                "SELECT id FROM wiki.dms_image WHERE id = ? FOR SHARE", UUID.class, stored);
    }

    public void clearImages(long problemId) {
        db.update("DELETE FROM wiki.dms_problem_image WHERE problem_id = ?", problemId);
    }

    public void linkImage(long problemId, UUID imageId) {
        db.update(
                "INSERT INTO wiki.dms_problem_image(problem_id, image_id) VALUES (?, ?)",
                problemId,
                imageId);
    }
}
