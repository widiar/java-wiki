package local.dms.wiki;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

class DocumentTest {
    void check(String block) {
        DocumentValidator.validate(new JsonMapper().readTree("{\"type\":\"doc\",\"content\":[" + block + "]}"));
    }

    @Test
    void allowsHeadingsAndRejectsUnknownNodesAndUnsafeLinks() {
        check("""
                {"type":"heading","attrs":{"level":3},"content":[{"type":"text","text":"Isi","marks":[{"type":"bold"}]}]}
                """);
        assertThrows(ResponseStatusException.class, () -> check("{\"type\":\"custom\"}"));
        assertThrows(ResponseStatusException.class, () -> check("""
                {"type":"paragraph","content":[{"type":"text","text":"X","marks":[
                 {"type":"link","attrs":{"href":"javascript:alert(1)"}}]}]}
                """));
    }

    @Test
    void validatesAlignment() {
        for (String value : new String[]{"left", "center", "right", "justify"}) {
            check("""
                    {"type":"paragraph","attrs":{"textAlign":"%s"}}
                    """.formatted(value));
        }
        assertThrows(ResponseStatusException.class, () -> check("""
                {"type":"heading","attrs":{"level":1,"textAlign":"other"}}
                """));
    }
}
