package local.dms;

import java.io.IOException;
import java.util.Properties;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MigrationTest {
    @Test
    void localMigrationTargetsOnlyWikiDatabaseAndPublicSchema() throws IOException {
        var settings = new Properties();
        try (var config = getClass().getResourceAsStream("/application-local.properties")) {
            assertNotNull(config, "Missing local database configuration");
            settings.load(config);
        }
        assertEquals("jdbc:postgresql://${DMS_DB_HOST}:5433/wiki-dms?currentSchema=public",
                settings.getProperty("spring.datasource.url"));
        assertEquals("public", settings.getProperty("spring.flyway.schemas"));
        assertEquals("true", settings.getProperty("spring.flyway.clean-disabled"));
        assertNotNull(getClass().getResource("/db/migration/V1__accounts.sql"));
    }
}
