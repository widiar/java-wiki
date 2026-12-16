package local.dms.graph;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class GraphValidatorTest {
    static final String MODEL = """
        {"nodes":[{"id":"a","type":"input","label":"A","x":0,"y":0,"width":180,"height":70,"color":"blue"},
                  {"id":"b","type":"output","label":"B","x":300,"y":0,"width":180,"height":70,"color":"green"}],
         "edges":[{"id":"e","from":"a","to":"b","label":"Next","color":"blue","fromPort":"right","toPort":"left"}],"groups":[]}
        """;
    static void check(String model) { GraphValidator.validate(GraphTest.JSON.readTree(model)); }
    static void reject(String model) { assertThrows(ResponseStatusException.class, () -> check(model)); }

    @Test
    void validatesEndpointsAndPorts() {
        check(MODEL);
        reject(MODEL.replace("right","unknown"));
        reject(MODEL.replace("\"to\":\"b\"", "\"to\":\"missing\""));
        reject(MODEL.replace("\"id\":\"b\"", "\"id\":\"a\""));
        reject(MODEL.replace("\"x\":0", "\"x\":null"));
    }
}
