package local.dms.util.page;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.json.JsonMapper;

class DocumentTest {
    @Test
    void projectsSectionsAndCalloutsWithoutBlurredTextOrLinkMetadata() {
        String block = """
                {"type":"collapsible","attrs":{"title":"Section"},"content":[
                  {"type":"callout","attrs":{"color":"#123abc"},"content":[
                    {"type":"paragraph","content":[{"type":"text","text":"visible"},
                      {"type":"text","text":"secret","marks":[
                        {"type":"link","attrs":{"href":"https://secret.example"}},
                        {"type":"blur"}]}]}]}]}
                """;
        check(block);
        var reader = ReaderDocument.project(block);
        assertFalse(reader.contains("secret"));
        for (String value : new String[] {"visible", "blur", "#123abc", "Section"})
            assertTrue(reader.contains(value));
        assertThrows(ResponseStatusException.class, () -> check(block.replace("#123abc", "invalid")));
    }

    @Test
    void acceptsExcalidrawScenesWithoutImagesAndHidesThemFromReaders() {
        String good = scene("{\"type\":\"excalidraw\",\"elements\":[{\"type\":\"text\",\"text\":\"secret\"}],\"files\":{}}");
        check(good);
        var reader = ReaderDocument.project(good);
        assertTrue(reader.contains("preview"));
        assertFalse(reader.contains("secret"));
        for (String bad : new String[] {"", "{", "null", "{\"type\":\"other\",\"elements\":[{\"type\":\"text\"}]}",
                "{\"type\":\"excalidraw\",\"elements\":[]}",
                "{\"type\":\"excalidraw\",\"elements\":[{\"type\":\"image\"}]}",
                "{\"type\":\"excalidraw\",\"elements\":[{\"type\":\"text\"}],\"files\":{\"a\":{}}}",
                "{\"type\":\"excalidraw\",\"elements\":[{\"type\":\"text\",\"text\":\"" + "x".repeat(2097152) + "\"}]}"}) {
            assertThrows(ResponseStatusException.class, () -> check(scene(bad)));
        }
    }

    private static String scene(String value) {
        var node = new JsonMapper().createObjectNode().put("type", "excalidraw");
        node.putObject("attrs").put("id", "preview").put("scene", value);
        return node.toString();
    }

    void check(String block) {
        DocumentValidator.validate(
                new JsonMapper().readTree("{\"type\":\"doc\",\"content\":[" + block + "]}"));
    }

    @Test
    void allowsHeadingsAndRejectsUnknownNodesAndUnsafeLinks() {
        check(
                """
                {"type":"heading","attrs":{"level":3},"content":[{"type":"text","text":"Isi","marks":[{"type":"bold"}]}]}
                """);
        assertThrows(ResponseStatusException.class, () -> check("{\"type\":\"custom\"}"));
        assertThrows(
                ResponseStatusException.class,
                () ->
                        check(
                                """
                                {"type":"paragraph","content":[{"type":"text","text":"X","marks":[
                                 {"type":"link","attrs":{"href":"javascript:alert(1)"}}]}]}
                                """));
    }

    @Test
    void validatesAlignment() {
        for (String value : new String[] {"left", "center", "right", "justify"}) {
            check(
                    """
                    {"type":"paragraph","attrs":{"textAlign":"%s"}}
                    """
                            .formatted(value));
        }
        assertThrows(
                ResponseStatusException.class,
                () ->
                        check(
                                """
                                {"type":"heading","attrs":{"level":1,"textAlign":"other"}}
                                """));
    }

    @Test
    void preservesTableReaderPreferencesAndRejectsNonBooleans() {
        String table = """
                {"type":"table","attrs":{"interactive":true,"stickyHeader":false}}
                """;
        check(table);
        var projected = new JsonMapper().readTree(ReaderDocument.project(table));
        assertTrue(projected.at("/attrs/interactive").asBoolean());
        assertTrue(projected.at("/attrs/stickyHeader").isBoolean());
        assertThrows(ResponseStatusException.class, () -> check(table.replace("true", "1")));
        assertThrows(ResponseStatusException.class, () -> check(table.replace("false", "1")));
    }

    @Test
    void validatesAndPreservesTableColorsForReaders() {
        String table =
                """
                {"type":"table","attrs":{"headerColor":"#135aCE","bodyColor":"#ffffff","borderColor":"#000000"}}
                """;
        check(table);
        var projected = ReaderDocument.project(table);
        for (String color : new String[] {"#135aCE", "#ffffff", "#000000"})
            assertTrue(projected.contains(color));
        assertThrows(
                ResponseStatusException.class,
                () -> check(table.replace("#ffffff", "red;display:none")));
    }

    @Test
    void preservesImportedCellColorsAndRejectsInvalidStyles() {
        for (String type : new String[] {"tableCell", "tableHeader"}) {
            String cell =
                    """
                    {"type":"%s","attrs":{"cellFill":"#abcdef","cellInk":"#123456","rowspan":2}}
                    """
                            .formatted(type);
            check(cell);
            var projected = new JsonMapper().readTree(ReaderDocument.project(cell));
            assertEquals("#abcdef", projected.at("/attrs/cellFill").asString());
            assertEquals("#123456", projected.at("/attrs/cellInk").asString());
            assertThrows(
                    ResponseStatusException.class, () -> check(cell.replace("#abcdef", "red")));
            assertThrows(
                    ResponseStatusException.class, () -> check(cell.replace("#123456", "bad")));
        }
    }

    @Test
    void preservesTableDimensionsAndRejectsInvalidRowHeight() {
        String row =
                """
                {"type":"tableRow","attrs":{"rowHeight":90},"content":[
                {"type":"tableCell","attrs":{"colwidth":[130]}}]}
                """;
        check(row);
        var projected = new JsonMapper().readTree(ReaderDocument.project(row));
        assertEquals(90, projected.at("/attrs/rowHeight").asInt());
        assertEquals(130, projected.at("/content/0/attrs/colwidth/0").asInt());
        assertThrows(ResponseStatusException.class, () -> check(row.replace("90", "-1")));
    }

    @Test
    void validatesCardLinksAndProjectsOnlyReaderFields() {
        String card =
                """
                {"type":"linkCard","attrs":{"title":"OCP","description":"Pods","links":[
                {"label":"DEV","url":"https://dev.example.org","extra":"private"},
                {"label":"UAT","url":"http://uat.example.org"}]},
                "content":[{"type":"paragraph","content":[{"type":"text","text":"Use VPN"}]}]}
                """;
        check(card);
        var projected = new JsonMapper().readTree(ReaderDocument.project(card));
        assertEquals("OCP", projected.at("/attrs/title").asString());
        assertEquals("http://uat.example.org", projected.at("/attrs/links/1/url").asString());
        assertFalse(projected.at("/attrs/links/0").has("extra"));
        assertEquals("Use VPN", projected.at("/content/0/content/0/text").asString());
        for (var invalid : new String[] {"javascript:alert(1)", "https://user:pass@host", ""}) {
            assertThrows(
                    ResponseStatusException.class,
                    () -> check(card.replace("http://uat.example.org", invalid)));
        }
        assertThrows(ResponseStatusException.class, () -> check(card.replace("DEV", " ")));
    }
}
