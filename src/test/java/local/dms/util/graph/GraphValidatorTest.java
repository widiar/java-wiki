package local.dms.util.graph;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class GraphValidatorTest {
    static final String MODEL =
            """
            {"nodes":[{"id":"a","type":"input","label":"A","x":0,"y":0,"width":180,"height":70,"color":"blue"},
                      {"id":"b","type":"output","label":"B","x":300,"y":0,"width":180,"height":70,"color":"green"}],
             "edges":[{"id":"e","from":"a","to":"b","label":"Next","color":"blue","fromPort":"right","toPort":"left"}],"groups":[]}
            """;

    static void check(String model) {
        GraphValidator.validate(new tools.jackson.databind.json.JsonMapper().readTree(model));
    }

    static void reject(String model) {
        assertThrows(ResponseStatusException.class, () -> check(model));
    }

    @Test
    void validatesEndpointsAndPorts() {
        check(MODEL);
        reject(MODEL.replace("right", "unknown"));
        reject(MODEL.replace("\"to\":\"b\"", "\"to\":\"missing\""));
        reject(MODEL.replace("\"id\":\"b\"", "\"id\":\"a\""));
        reject(MODEL.replace("\"x\":0", "\"x\":null"));
    }

    @Test
    void validatesTimingAndMembership() {
        String timed = MODEL.replace("\"id\":\"e\"", "\"id\":\"e\",\"order\":2,\"delay\":0");
        check(timed);
        reject(timed.replace("\"delay\":0", "\"delay\":-1"));
        reject(timed.replace("\"order\":2", "\"order\":1.5"));
        var grouped =
                MODEL.replace(
                        "\"groups\":[]",
                        """
                        "groups":[{"id":"g","name":"Pair","color":"cyan","nodeIds":["a","b"]}]
                        """);
        check(grouped);
        reject(grouped.replace("[\"a\",\"b\"]", "[\"a\",\"a\"]"));
        reject(grouped.replace("[\"a\",\"b\"]", "[\"a\",\"missing\"]"));
    }
}
