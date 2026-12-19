package local.dms.util.graph;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;

import java.util.HashSet;
import java.util.Set;

/**
 * Strict schema check for a graph definition before it is stored. Any unknown or missing key,
 * wrong type or dangling reference answers 400.
 */
public final class GraphValidator {
    private static final Set<String> COLORS =
            Set.of("blue", "green", "amber", "red", "purple", "cyan");
    private static final Set<String> TYPES =
            Set.of("process", "input", "output", "conditional", "database", "thread");

    private static void require(boolean valid) {
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }

    private static String text(JsonNode node, String key) {
        var value = node.path(key);
        require(value.isString() && value.asString().length() <= 240);
        return value.asString();
    }

    /** Checks a non-blank id that is unique across nodes, edges and groups, plus a known color. */
    private static void id(JsonNode node, Set<String> ids) {
        String value = text(node, "id");
        require(!value.isBlank() && ids.add(value) && COLORS.contains(text(node, "color")));
    }

    /**
     * Expected shape: {@code {nodes: [], edges: [], groups: []}}.
     *
     * <ul>
     *   <li>Node: id, label, type, color, finite x/y, positive width/height; optional sublabel;
     *       {@code condition} (boolean) only on conditional nodes.
     *   <li>Edge: id, from/to existing nodes, label, color, fromPort/toPort (top|bottom|left|right);
     *       optional order/delay (int >= 0), branch, sublabel.
     *   <li>Group: id, name, color and a non-empty list of distinct existing node ids.
     * </ul>
     */
    public static void validate(JsonNode graph) {
        require(
                graph != null
                        && graph.isObject()
                        && graph.propertyNames().equals(Set.of("nodes", "edges", "groups")));
        for (String key : graph.propertyNames()) require(graph.path(key).isArray());
        var ids = new HashSet<String>();
        for (var node : graph.path("nodes")) {
            var fields =
                    new HashSet<>(
                            Set.of("id", "label", "type", "color", "x", "y", "width", "height"));
            if (node.has("sublabel")) {
                text(node, "sublabel");
                fields.add("sublabel");
            }
            if (node.has("condition")) {
                require(
                        "conditional".equals(text(node, "type"))
                                && node.path("condition").isBoolean());
                fields.add("condition");
            }
            require(node.isObject() && node.propertyNames().equals(fields));
            id(node, ids);
            require(TYPES.contains(text(node, "type")) && !text(node, "label").isBlank());
            for (String key : new String[] {"x", "y", "width", "height"}) {
                var value = node.path(key);
                require(value.isNumber() && Double.isFinite(value.asDouble()));
                if (key.equals("width") || key.equals("height")) require(value.asDouble() > 0);
            }
        }
        var nodes = Set.copyOf(ids);
        var ports = Set.of("top", "bottom", "left", "right");
        for (var edge : graph.path("edges")) {
            var required = Set.of("id", "from", "to", "label", "color", "fromPort", "toPort");
            var allowed = new HashSet<>(required);
            allowed.addAll(Set.of("order", "delay", "branch", "sublabel"));
            if (edge.has("sublabel")) text(edge, "sublabel");
            if (edge.has("branch"))
                require(
                        Set.of("always", "success", "failure", "both")
                                .contains(text(edge, "branch")));
            require(
                    edge.isObject()
                            && edge.propertyNames().containsAll(required)
                            && allowed.containsAll(edge.propertyNames()));
            for (var key : new String[] {"order", "delay"}) {
                var number = edge.get(key);
                if (number != null) require(number.isInt() && number.asInt() >= 0);
            }
            id(edge, ids);
            text(edge, "label");
            require(nodes.contains(text(edge, "from")) && nodes.contains(text(edge, "to")));
            require(ports.contains(text(edge, "fromPort")) && ports.contains(text(edge, "toPort")));
        }
        for (var group : graph.path("groups")) {
            require(
                    group.isObject()
                            && group.propertyNames()
                                    .equals(Set.of("id", "name", "nodeIds", "color")));
            id(group, ids);
            require(!text(group, "name").isBlank());
            var members = group.path("nodeIds");
            require(members.isArray() && !members.isEmpty());
            var unique = new HashSet<String>();
            for (var member : members) {
                require(
                        member.isString()
                                && nodes.contains(member.asString())
                                && unique.add(member.asString()));
            }
        }
    }
}
