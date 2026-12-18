package local.dms.util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.json.JsonMapper;

class DocumentTest {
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
