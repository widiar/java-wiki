package local.dms.graph;

import java.util.HashSet;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

final class GraphValidator {
    private static final Set<String> COLORS = Set.of("blue","green","amber","red","purple","cyan");
    private static final Set<String> TYPES = Set.of("process","input","output","conditional","database","thread");

    private static void require(boolean valid) {
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }

    private static String text(JsonNode node, String key) {
        var value = node.path(key);
        require(value.isString() && value.asString().length() <= 240);
        return value.asString();
    }

    private static void id(JsonNode node, Set<String> ids) {
        String value = text(node, "id");
        require(!value.isBlank() && ids.add(value) && COLORS.contains(text(node, "color")));
    }

    static void validate(JsonNode graph) {
        require(graph != null && graph.isObject() && graph.propertyNames().equals(Set.of("nodes","edges","groups")));
        for (String key : graph.propertyNames()) require(graph.path(key).isArray());
        var ids = new HashSet<String>();
        for (var node : graph.path("nodes")) {
            require(node.isObject() && node.propertyNames().equals(Set.of("id","label","type","color","x","y","width","height")));
            id(node, ids);
            require(TYPES.contains(text(node, "type")) && !text(node, "label").isBlank());
            for (String key : new String[]{"x","y","width","height"}) {
                var value = node.path(key);
                require(value.isNumber() && Double.isFinite(value.asDouble()));
                if (key.equals("width") || key.equals("height")) require(value.asDouble() > 0);
            }
        }
        require(graph.path("edges").isEmpty() && graph.path("groups").isEmpty());
    }
}
