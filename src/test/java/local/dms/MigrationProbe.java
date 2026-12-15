package local.dms;

import java.sql.DriverManager;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

// Explicitly selected by the local operator. Never run by the default test suite.
class MigrationProbe {
    @Test
    void migrateTwiceInLocalDatabase() throws Exception {
        var config = new java.util.Properties();
        try (var input = getClass().getResourceAsStream("/application-local.properties")) {
            config.load(input);
        }
        String url = config.getProperty("spring.datasource.url").replace("${DMS_DB_HOST}", System.getenv("DMS_DB_HOST"));
        assertEquals("jdbc:postgresql://100.122.215.73:5433/wiki-dms?currentSchema=public", url);
        String user = System.getenv("DMS_DB_USER");
        String password = System.getenv("DMS_DB_PASSWORD");
        var flyway = Flyway.configure().dataSource(url, user, password)
                .schemas("public").cleanDisabled(true).load();
        flyway.migrate();
        assertEquals(0, flyway.migrate().migrationsExecuted);
        try (var connection = DriverManager.getConnection(url, user, password);
             var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT count(*) FROM public.flyway_schema_history "
                     + "WHERE version = '1' AND success AND to_regclass('public.dms_account') IS NOT NULL")) {
            assertTrue(result.next());
            assertEquals(1, result.getInt(1));
        }
    }
}
