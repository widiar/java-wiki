package local.dms;

import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import static org.junit.jupiter.api.Assertions.*;

class MigrationTest {
    static Properties localSettings() {
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application-local.yaml"));
        return yaml.getObject();
    }

    @Test
    void onlyWikiSchemaIsUsed() {
        var settings = localSettings();
        assertEquals("wiki", settings.getProperty("spring.datasource.hikari.schema"));
        assertEquals("wiki", settings.getProperty("spring.flyway.schemas"));
        assertEquals("wiki", settings.getProperty("spring.flyway.default-schema"));
        assertEquals("true", settings.getProperty("spring.flyway.clean-disabled"));
        assertEquals("${DATASOURCE_URL}", settings.getProperty("spring.datasource.url"));
        assertEquals("${DATASOURCE_USERNAME}", settings.getProperty("spring.datasource.username"));
        assertEquals("${DATASOURCE_PASSWORD}", settings.getProperty("spring.datasource.password"));
        assertNull(getClass().getResource("/application-local.properties"));
        assertNotNull(getClass().getResource("/db/migration/V1__accounts.sql"));
    }

    @Test
    void probeRejectsWrongTargetBeforeConnecting() {
        var settings = localSettings();
        String url = "jdbc:postgresql://localhost:5433/wiki-dms";
        MigrationProbe.validate(settings, url);
        for (var invalid : new String[]{url + "2", url + "?currentSchema=public", url.replace("5433", "5432")}) {
            assertThrows(IllegalArgumentException.class, () -> MigrationProbe.validate(settings, invalid));
        }
        settings.setProperty("spring.flyway.clean-disabled", "false");
        assertThrows(IllegalArgumentException.class, () -> MigrationProbe.validate(settings, url));
    }
    @Test
    void imageMigrationRefusesToReplaceLegacyMetadataWithEmptyBytes() throws Exception {
        try (var in = getClass().getResourceAsStream("/db/migration/V8__image_bytes.sql")) {
            assertNotNull(in);
            var sql = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(sql.contains("RAISE EXCEPTION"));
            assertTrue(sql.contains("octet_length(data)"));
        }
    }
}
