package local.dms;

import java.sql.DriverManager;
import java.util.Properties;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

// Explicitly selected by the local operator. Never run by the default test suite.
public class MigrationProbe {
    static void validate(Properties settings, String url) {
        if (url == null || !url.matches("jdbc:postgresql://[a-zA-Z0-9.-]+:5433/wiki-dms(\\?currentSchema=wiki)?")
                || !"wiki".equals(settings.getProperty("spring.datasource.hikari.schema"))
                || !"wiki".equals(settings.getProperty("spring.flyway.schemas"))
                || !"wiki".equals(settings.getProperty("spring.flyway.default-schema"))
                || !"true".equals(settings.getProperty("spring.flyway.clean-disabled"))) {
            throw new IllegalArgumentException("Expected local wiki-dms database with wiki schema and clean disabled");
        }
    }

    public static String testUrl() {
        String url = System.getenv("DATASOURCE_URL");
        validate(MigrationTest.localSettings(), url);
        return url;
    }

    @Test
    void migrateTwiceInLocalDatabase() throws Exception {
        String url = testUrl();
        String user = System.getenv("DATASOURCE_USERNAME");
        String password = System.getenv("DATASOURCE_PASSWORD");
        var flyway = Flyway.configure().dataSource(url, user, password)
                .schemas("wiki").defaultSchema("wiki").cleanDisabled(true).load();
        flyway.migrate();
        assertEquals(0, flyway.migrate().migrationsExecuted);
        flyway.validate();
        try (var connection = DriverManager.getConnection(url, user, password);
             var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT count(*) FROM wiki.flyway_schema_history "
                     + "WHERE version = '1' AND success AND to_regclass('wiki.dms_account') IS NOT NULL")) {
            assertTrue(result.next());
            assertEquals(1, result.getInt(1));
        }
    }
}
