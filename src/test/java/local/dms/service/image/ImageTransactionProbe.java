package local.dms.service.image;

import static org.junit.jupiter.api.Assertions.*;

import local.dms.MigrationProbe;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

// Explicit operator test against a migrated, disposable local database only.
class ImageTransactionProbe {
    @Test
    void releaseOnlyAfterLastReference() throws Exception {
        var source =
                new DriverManagerDataSource(
                        MigrationProbe.testUrl(),
                        System.getenv("DATASOURCE_USERNAME"),
                        System.getenv("DATASOURCE_PASSWORD"));
        var tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        var db = new JdbcTemplate(source);
        var id = UUID.randomUUID();
        var name = "probe-" + id;
        var bytes = new byte[] {1, 2, 3};
        var pages =
                tx.execute(
                        status -> {
                            db.update(
                                    "INSERT INTO"
                                        + " wiki.dms_account(username,display_name,role,password_hash)"
                                        + " VALUES (?, 'Probe', 'KLA', 'disabled')",
                                    name);
                            var space =
                                    db.queryForObject(
                                            "INSERT INTO wiki.dms_space(name, slug) VALUES (?, ?)"
                                                + " RETURNING id",
                                            Long.class,
                                            name,
                                            name);
                            db.update(
                                    "INSERT INTO wiki.dms_image(id,media_type,data) VALUES"
                                        + " (?,'image/png',?)",
                                    id,
                                    bytes);
                            var keys =
                                    db.queryForList(
                                            """
                                            INSERT INTO wiki.dms_page(space_id,title,author,deleted_at,slug)
                                            VALUES (?, 'active', ?, null, 'active'), (?, 'trashed', ?, now(), 'trashed') RETURNING id
                                            """,
                                            Long.class,
                                            space,
                                            name,
                                            space,
                                            name);
                            for (long key : keys)
                                db.update("INSERT INTO wiki.dms_page_image VALUES (?, ?)", key, id);
                            return keys;
                        });
        try {
            tx.executeWithoutResult(
                    status -> {
                        db.update("DELETE FROM wiki.dms_page_image WHERE image_id=?", id);
                        db.execute("SET CONSTRAINTS ALL IMMEDIATE");
                        assertEquals(
                                0,
                                db.queryForObject(
                                        "SELECT count(*) FROM wiki.dms_image WHERE id=?",
                                        Integer.class,
                                        id));
                        status.setRollbackOnly();
                    });
            assertArrayEquals(
                    bytes,
                    db.queryForObject(
                            "SELECT data FROM wiki.dms_image WHERE id=?", byte[].class, id));
            tx.executeWithoutResult(
                    status -> {
                        db.update(
                                "DELETE FROM wiki.dms_page_image WHERE page_id=?",
                                pages.getFirst());
                        db.update(
                                "INSERT INTO wiki.dms_page_image VALUES (?,?)",
                                pages.getFirst(),
                                id);
                    });
            try (var workers = Executors.newFixedThreadPool(2)) {
                var futures =
                        pages.stream()
                                .map(
                                        key ->
                                                workers.submit(
                                                        () ->
                                                                tx.executeWithoutResult(
                                                                        status -> {
                                                                            db.execute(
                                                                                    "SET LOCAL"
                                                                                        + " lock_timeout"
                                                                                        + " = '5s'");
                                                                            db.update(
                                                                                    "DELETE FROM"
                                                                                        + " wiki.dms_page_image"
                                                                                        + " WHERE"
                                                                                        + " page_id=?",
                                                                                    key);
                                                                        })))
                                .toList();
                for (var result : futures) result.get(15, TimeUnit.SECONDS);
            }
            assertEquals(
                    0,
                    db.queryForObject(
                            "SELECT count(*) FROM wiki.dms_image WHERE id=?", Integer.class, id));
        } finally {
            db.update("DELETE FROM wiki.dms_page WHERE author=?", name);
            db.update("DELETE FROM wiki.dms_image WHERE id=?", id);
            db.update("DELETE FROM wiki.dms_space WHERE name=?", name);
            db.update("DELETE FROM wiki.dms_account WHERE username=?", name);
        }
    }
}
