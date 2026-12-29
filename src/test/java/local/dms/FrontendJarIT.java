package local.dms;

import java.nio.charset.StandardCharsets;
import java.util.jar.JarFile;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class FrontendJarIT {
    @Test
    void jarContainsEnglishPageAndItsLocalAssets() throws Exception {
        String root = "BOOT-INF/classes/static";
        try (var jar = new JarFile(System.getProperty("dms.jar"))) {
            boolean evaluation = System.getProperty("dms.jar").contains("/diagram-evaluation/");
            var editor = jar.stream().anyMatch(entry -> entry.getName().startsWith(root + "/drawio/"));
            assertTrue(editor);
            assertEquals(evaluation, jar.getJarEntry(root + "/diagram.html") != null);
            var index = jar.getJarEntry(root + "/index.html");
            assertNotNull(index, "Missing frontend entry point");
            String html = new String(jar.getInputStream(index).readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(html.contains("lang=\"en\""));
            var assets = Pattern.compile("(?:src|href)=\"(/assets/[^\"]+)\"").matcher(html);
            boolean hasScript = false;
            boolean graphEngine = false;
            assertTrue(jar.stream().anyMatch(e -> e.getName().startsWith(root + "/assets/excalidraw/fonts/Excalifont/")));
            while (assets.find()) {
                String path = assets.group(1);
                assertNotNull(jar.getJarEntry(root + path), path);
                hasScript |= path.endsWith(".js");
            }
            assertTrue(hasScript, "Expected a bundled JavaScript entry point");
            for (var script : jar.stream().filter(e -> e.getName().startsWith(root + "/assets/") && e.getName().endsWith(".js")).toList()) {
                String code = new String(jar.getInputStream(script).readAllBytes(), StandardCharsets.UTF_8);
                graphEngine |= code.contains("cinematic-flow");
                assertFalse(code.contains("https://esm.sh/"), script.getName());
            }
            assertTrue(graphEngine, "Missing local graph player");
            assertFalse(html.contains("src=\"https://"));
        }
    }
}
