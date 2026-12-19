package local.dms.service.graph;

import static org.junit.jupiter.api.Assertions.*;

import local.dms.MigrationProbe;
import local.dms.domain.dto.graph.SaveGraph;
import local.dms.repository.graph.GraphRepository;
import local.dms.repository.page.PageRepository;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;
import java.util.concurrent.*;

// Opt-in. Run on the owner's disposable, migrated test database.
class GraphSharingProbe {
    @Test
    void publicationSerializesWithGraphSave() throws Exception {
        var source =
                new DriverManagerDataSource(
                        MigrationProbe.testUrl(),
                        System.getenv("DATASOURCE_USERNAME"),
                        System.getenv("DATASOURCE_PASSWORD"));
        var db = new JdbcTemplate(source);
        var tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        tx.setTimeout(15);
        var name = "probe-" + UUID.randomUUID();
        var api = new GraphService(new GraphRepository(db, GraphTest.JSON));
        var definition = GraphTest.JSON.readTree(GraphTest.GRAPH);
        var page =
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
                            return db.queryForObject(
                                    "INSERT INTO wiki.dms_page(space_id,title,author,slug) VALUES"
                                        + " (?,?,?,'probe') RETURNING id",
                                    Long.class,
                                    space,
                                    name,
                                    name);
                        });
        try (var pool = Executors.newSingleThreadExecutor()) {
            var original = api.create(new SaveGraph(name, definition, null, false), () -> name);
            long id = original.id();
            db.update("INSERT INTO wiki.dms_page_graph VALUES (?,?)", page, id);
            for (boolean publishFirst : new boolean[] {true, false}) {
                db.update("UPDATE wiki.dms_page SET visibility='PRIVATE' WHERE id=?", page);
                var version = api.get(id).modified();
                var edit = new SaveGraph("Updated", definition, version, false);
                Runnable publish =
                        () -> {
                            db.update(
                                    "UPDATE wiki.dms_page SET visibility='PUBLIC' WHERE id=?",
                                    page);
                            GraphReferences.replace(
                                    new PageRepository(db),
                                    page,
                                    GraphTest.JSON.readTree(
                                            "{\"content\":[{\"type\":\"graph\",\"attrs\":{\"id\":"
                                                    + id
                                                    + "}}]}"));
                        };
                Runnable save = () -> api.update(id, edit, () -> name);
                var started = new CountDownLatch(1);
                var second =
                        tx.execute(
                                status -> {
                                    (publishFirst ? publish : save).run();
                                    var future =
                                            pool.submit(
                                                    () ->
                                                            tx.executeWithoutResult(
                                                                    other -> {
                                                                        started.countDown();
                                                                        (publishFirst
                                                                                        ? save
                                                                                        : publish)
                                                                                .run();
                                                                    }));
                                    try {
                                        assertTrue(started.await(5, TimeUnit.SECONDS));
                                    } catch (InterruptedException e) {
                                        throw new AssertionError(e);
                                    }
                                    return future;
                                });
                if (publishFirst) {
                    var failure =
                            assertThrows(
                                    ExecutionException.class,
                                    () -> second.get(10, TimeUnit.SECONDS));
                    assertEquals(
                            412,
                            assertInstanceOf(ResponseStatusException.class, failure.getCause())
                                    .getStatusCode()
                                    .value());
                    assertEquals(version, api.get(id).modified());
                } else {
                    second.get(10, TimeUnit.SECONDS);
                    assertEquals(
                            "Updated",
                            new PublicGraphService(new GraphRepository(db, GraphTest.JSON))
                                    .read(id)
                                    .name());
                }
            }
        } finally {
            db.update("DELETE FROM wiki.dms_page WHERE author=?", name);
            db.update("DELETE FROM wiki.dms_graph WHERE author=?", name);
            db.update("DELETE FROM wiki.dms_space WHERE name=?", name);
            db.update("DELETE FROM wiki.dms_account WHERE username=?", name);
        }
    }
}
