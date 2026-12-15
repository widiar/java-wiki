package local.dms;

import java.nio.charset.StandardCharsets;
import java.util.jar.JarFile;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrontendJarIT {
    @Test
    void jarContainsIndonesianPageAndItsLocalAssets() throws Exception {
        String root = "BOOT-INF/classes/static";
        try (var jar = new JarFile(System.getProperty("dms.jar"))) {
            boolean evaluation = System.getProperty("dms.jar").contains("/diagram-evaluation/");
            var editor = jar.stream().anyMatch(entry -> entry.getName().startsWith(root + "/drawio/"));
            assertTrue(editor);
            assertEquals(evaluation, jar.getJarEntry(root + "/diagram.html") != null);
            var index = jar.getJarEntry(root + "/index.html");
            assertNotNull(index, "Missing frontend entry point");
            String html = new String(jar.getInputStream(index).readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(html.contains("lang=\"id\""));
            var assets = Pattern.compile("(?:src|href)=\"(/assets/[^\"]+)\"").matcher(html);
            boolean hasScript = false;
            while (assets.find()) {
                String path = assets.group(1);
                assertNotNull(jar.getJarEntry(root + path), path);
                hasScript |= path.endsWith(".js");
            }
            assertTrue(hasScript, "Expected a bundled JavaScript entry point");
        }
    }
}
