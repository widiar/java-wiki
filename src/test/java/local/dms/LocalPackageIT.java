package local.dms;

import java.nio.charset.StandardCharsets;
import java.util.jar.JarFile;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LocalPackageIT {
    @Test
    void localJarUsesExternalSettingsAndIncludesAllMigrations() throws Exception {
        try (var jar = new JarFile(System.getProperty("dms.jar"))) {
            var properties = jar.getEntry("BOOT-INF/classes/application-local.properties");
            assertNotNull(properties);
            var config = new String(jar.getInputStream(properties).readAllBytes(), StandardCharsets.UTF_8);
            assertFalse(config.contains("/mnt/data/"), "Host path leaked into JAR");
            assertTrue(config.contains("${DMS_DB_PASSWORD}"));
            assertTrue(config.contains("${DMS_IMAGE_DIR}"));
            assertEquals(7, jar.stream().filter(e -> e.getName().matches("BOOT-INF/classes/db/migration/V.*sql")).count());
            assertTrue(jar.stream().noneMatch(e -> e.getName().contains("/node_modules/")));
            assertNotNull(jar.getEntry("BOOT-INF/classes/static/drawio/js/app.min.js"));
        }
    }
}
