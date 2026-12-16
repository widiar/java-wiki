package local.dms;

import java.nio.charset.StandardCharsets;
import java.util.jar.JarFile;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LocalPackageIT {
    @Test
    void localJarUsesExternalSettingsAndIncludesAllMigrations() throws Exception {
        try (var jar = new JarFile(System.getProperty("dms.jar"))) {
            assertNull(jar.getEntry("BOOT-INF/classes/application-local.properties"));
            var properties = jar.getEntry("BOOT-INF/classes/application-local.yaml");
            assertNotNull(properties);
            var config = new String(jar.getInputStream(properties).readAllBytes(), StandardCharsets.UTF_8);
            assertFalse(config.contains("/mnt/data/"), "Host path leaked into JAR");
            assertTrue(config.contains("${DATASOURCE_PASSWORD}"));
            assertTrue(config.contains("${DMS_IMAGES_PATH}"));
            try (var files = java.nio.file.Files.list(java.nio.file.Path.of("src/main/resources/db/migration"))) {
                var prefix = "BOOT-INF/classes/db/migration/";
                var expected = files.map(file -> prefix + file.getFileName()).sorted().toList();
                assertFalse(expected.isEmpty());
                assertEquals(expected, jar.stream().map(entry -> entry.getName())
                        .filter(name -> name.startsWith(prefix) && name.endsWith(".sql")).sorted().toList());
            }
            assertTrue(jar.stream().noneMatch(e -> e.getName().contains("/node_modules/")));
            assertNotNull(jar.getEntry("BOOT-INF/classes/static/drawio/js/app.min.js"));
        }
    }
}
