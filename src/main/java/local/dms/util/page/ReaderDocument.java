package local.dms.util.page;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.Set;

/**
 * Builds the guest-safe copy of a page document.
 *
 * <p>Every node is rebuilt from an allow-list of attributes per type, so unknown or editor-only
 * data never leaks. Blurred text is replaced by a placeholder, and infrastructure blocks keep only
 * their public fields (no credentials, not even encrypted).
 */
public final class ReaderDocument {
    private static final JsonMapper JSON = new JsonMapper();

    public static String project(String content) {
        return projectNode(JSON.readTree(content)).toString();
    }

    private static ObjectNode projectNode(JsonNode node) {
        String type = node.path("type").asString("");
        var result = JSON.createObjectNode().put("type", type);
        if ("infrastructure".equals(type)) {
            result.set("attrs", Infrastructure.project(node.path("attrs")));
            return result;
        }
        if ("text".equals(type)) {
            for (var mark : node.path("marks")) {
                if ("blur".equals(mark.path("type").asString(""))) {
                    // Drop the original text and all metadata, including auto-linked URLs.
                    result.put("text", "••••••••");
                    result.putArray("marks").addObject().put("type", "blur");
                    return result;
                }
            }
            result.put("text", node.path("text").asString(""));
        }
        Set<String> allowed =
                switch (type) {
                    case "graph", "diagram", "excalidraw", "image" -> Set.of("id");
                    case "linkCard" -> Set.of("title", "description");
                    case "teamsLink" -> Set.of("url", "label");
                    case "callout" -> Set.of("color");
                    case "collapsible" -> Set.of("title");
                    case "heading" -> Set.of("level", "textAlign");
                    case "paragraph" -> Set.of("textAlign");
                    case "table" -> Set.of("interactive", "stickyHeader", "headerColor", "bodyColor", "borderColor");
                    case "tableRow" -> Set.of("rowHeight");
                    case "tableCell", "tableHeader" ->
                            Set.of("rowspan", "colspan", "colwidth", "align", "cellFill", "cellInk");
                    case "codeBlock" -> Set.of("language");
                    case "taskItem" -> Set.of("checked");
                    case "orderedList" -> Set.of("start", "type");
                    case "link" -> Set.of("href", "title");
                    case "textStyle", "highlight" -> Set.of("color");
                    default -> Set.of();
                };
        if (!allowed.isEmpty()) {
            var attrs = result.putObject("attrs");
            if ("linkCard".equals(type)) {
                var links = attrs.putArray("links");
                for (var link : node.path("attrs").path("links")) {
                    links.addObject()
                            .put("label", link.path("label").asString(""))
                            .put("url", link.path("url").asString(""));
                }
            }
            if ("diagram".equals(type) && node.path("attrs").path("pages").isArray()) {
                var pages = attrs.putArray("pages");
                for (var page : node.path("attrs").path("pages")) {
                    pages.addObject()
                            .put("id", page.path("id").asString(""))
                            .put("name", page.path("name").asString(""));
                }
            }
            for (var key : allowed) {
                var value = node.path("attrs").get(key);
                if (value == null) continue;
                if (value.isArray() && key.equals("colwidth")) {
                    var widths = attrs.putArray(key);
                    for (var width : value) if (width.isInt()) widths.add(width.asInt());
                } else if (value.isValueNode()) attrs.set(key, value);
            }
        }
        for (String name : new String[] {"content", "marks"}) {
            if (node.path(name).isArray()) {
                var array = result.putArray(name);
                for (var child : node.path(name)) array.add(projectNode(child));
            }
        }
        return result;
    }
}
