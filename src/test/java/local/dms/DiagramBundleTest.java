package local.dms;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DiagramBundleTest {
    @Test
    void onlyEvaluationBuildContainsLocalEditorAndTestPage() throws Exception {
        boolean evaluation = System.getProperty("drawio.war") != null;
        Path assets = Path.of(DiagramBundleTest.class.getProtectionDomain().getCodeSource()
                .getLocation().toURI()).resolveSibling("classes/static");
        for (String file : List.of("diagram.html", "drawio/index.html", "drawio/js/main.js",
                "drawio/js/bootstrap.js", "drawio/js/app.min.js", "drawio/styles/grapheditor.css",
                "drawio/resources/dia_id.txt", "drawio/styles/fonts/ArchitectsDaughter-Regular.ttf",
                "drawio/img/LICENSE", "drawio/shapes/LICENSE", "drawio/stencils/LICENSE",
                "drawio/templates/LICENSE")) {
            assertEquals(evaluation, Files.isRegularFile(assets.resolve(file)), file);
        }
        assertFalse(Files.exists(assets.resolve("drawio/WEB-INF")));
        assertFalse(Files.exists(assets.resolve("drawio/META-INF")));
    }
}
