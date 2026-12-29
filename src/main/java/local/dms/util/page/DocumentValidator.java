package local.dms.util.page;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Allow-list check for a page document (TipTap/ProseMirror JSON) before it is stored.
 *
 * <p>Only known node and mark types are accepted, nesting is capped at 64 levels, and custom
 * blocks get their own checks (graph ids, draw.io XML, Teams/SharePoint links, colors, ...). Any
 * violation answers 400.
 */
public final class DocumentValidator {
    private static final Set<String> NODES =
            Set.of(
                    "graph",
                    "diagram",
                    "excalidraw",
                    "teamsLink",
                    "infrastructure",
                    "linkCard",
                    "image",
                    "paragraph",
                    "text",
                    "heading",
                    "hardBreak",
                    "blockquote",
                    "codeBlock",
                    "horizontalRule",
                    "bulletList",
                    "orderedList",
                    "listItem",
                    "taskList",
                    "taskItem",
                    "callout",
                    "collapsible",
                    "table",
                    "tableRow",
                    "tableCell",
                    "tableHeader");
    private static final Set<String> MARKS =
            Set.of(
                    "bold",
                    "italic",
                    "underline",
                    "strike",
                    "code",
                    "link",
                    "textStyle",
                    "highlight",
                    "blur");

    private static final int SCENE_LIMIT = 2097152;
    private static final JsonMapper JSON = new JsonMapper();

    private DocumentValidator() {}

    /** Validates a whole document: root type {@code doc} with at least one child. */
    public static void validate(JsonNode root) {
        require(root != null && "doc".equals(root.path("type").asString("")));
        require(root.path("content").isArray() && !root.path("content").isEmpty());
        for (var child : root.path("content")) {
            validateNode(child, 1);
        }
    }

    /** Validates one node and, recursively, its children. */
    private static void validateNode(JsonNode node, int depth) {
        String type = node.path("type").asString("");
        require(depth <= 64 && NODES.contains(type));
        if ("graph".equals(type)) {
            var attrs = node.path("attrs");
            var id = attrs.path("id");
            require(
                    attrs.isObject()
                            && attrs.size() == 1
                            && (id.isInt() || id.isLong())
                            && id.asLong() > 0);
            require(!node.has("content"));
        }
        if ("diagram".equals(type)) {
            var pages = node.path("attrs").get("pages");
            if (pages != null && !pages.isNull()) {
                require(pages.isArray() && pages.size() > 1);
                require(pages.get(0).path("id").equals(node.path("attrs").path("id")));
                for (var page : pages) {
                    require(
                            page.isObject()
                                    && page.path("id").isString()
                                    && page.path("name").isString()
                                    && !page.path("name").asString("").isBlank());
                }
            }
            String xml = node.path("attrs").path("xml").asString("");
            require(xml.startsWith("<mxfile") || xml.startsWith("<mxGraphModel"));
        }
        if ("excalidraw".equals(type)) {
            require(!node.has("content"));
            validateScene(node.path("attrs").path("scene").asString(""));
        }
        if ("infrastructure".equals(type)) {
            require(!node.has("content") && !node.has("marks"));
            Infrastructure.validate(node.path("attrs"));
        }
        if ("linkCard".equals(type)) {
            var attrs = node.path("attrs");
            require(attrs.path("title").isString() && !attrs.path("title").asString("").isBlank());
            require(attrs.path("description").isString());
            var links = attrs.path("links");
            require(links.isArray() && !links.isEmpty());
            for (var link : links) {
                require(link.path("label").isString() && !link.path("label").asString("").isBlank());
                require(webLink(link.path("url").asString("")));
            }
            require(node.path("content").isArray() && !node.path("content").isEmpty());
        }
        if ("teamsLink".equals(type)) {
            String href = node.path("attrs").path("url").asString("");
            require(webLink(href));
            URI uri = URI.create(href);
            String host = uri.getHost().toLowerCase(java.util.Locale.ROOT);
            require(
                    "https".equalsIgnoreCase(uri.getScheme())
                            && (uri.getPort() == -1 || uri.getPort() == 443));
            require(
                    host.equals("teams.microsoft.com")
                            || host.equals("teams.cloud.microsoft")
                            || host.endsWith(".sharepoint.com"));
            require(!node.path("attrs").path("label").asString("").isBlank());
        }
        if ("text".equals(type))
            require(node.path("text").isString() && !node.path("text").asString().isEmpty());
        if ("tableRow".equals(type)) {
            var height = node.path("attrs").get("rowHeight");
            require(height == null || height.isNull() || (height.isInt() && height.asInt() > 0));
        }
        if ("collapsible".equals(type)) {
            require(node.path("attrs").path("title").isString());
            require(node.path("content").isArray() && !node.path("content").isEmpty());
        }
        if ("callout".equals(type)) {
            var color = node.path("attrs").get("color");
            require(color == null || color.isNull() || color.asString("").matches("#[a-fA-F0-9]{6}"));
        }
        if ("table".equals(type)) {
            for (String name : Set.of("interactive", "stickyHeader")) {
                if (node.path("attrs").has(name)) require(node.path("attrs").path(name).isBoolean());
            }
        }
        if (Set.of("table", "tableCell", "tableHeader").contains(type)) {
            var colors =
                    "table".equals(type)
                            ? Set.of("headerColor", "bodyColor", "borderColor")
                            : Set.of("cellFill", "cellInk");
            for (String name : colors) {
                var color = node.path("attrs").get(name);
                require(
                        color == null
                                || color.isNull()
                                || color.asString("").matches("#[a-fA-F0-9]{6}"));
            }
        }
        var alignment = node.path("attrs").get("textAlign");
        if (alignment != null && !alignment.isNull()) {
            require(Set.of("heading", "paragraph").contains(type));
            require(Set.of("left", "center", "right", "justify").contains(alignment.asString("")));
        }
        if ("heading".equals(type)) {
            int level = node.path("attrs").path("level").asInt(0);
            require(level >= 1 && level <= 6);
        }
        require(!node.has("marks") || node.path("marks").isArray());
        for (var mark : node.path("marks")) {
            String name = mark.path("type").asString("");
            require(MARKS.contains(name));
            if ("blur".equals(name)) require("text".equals(type) || "hardBreak".equals(type));
            if ("link".equals(name)) require(webLink(mark.path("attrs").path("href").asString("")));
        }
        require(!node.has("content") || node.path("content").isArray());
        for (var child : node.path("content")) validateNode(child, depth + 1);
    }

    /** An Excalidraw scene of at most 2 MiB, without images or embedded files. */
    private static void validateScene(String scene) {
        require(scene.getBytes(StandardCharsets.UTF_8).length <= SCENE_LIMIT);
        JsonNode root;
        try {
            root = JSON.readTree(scene);
        } catch (JacksonException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        require("excalidraw".equals(root.path("type").asString("")));
        require(root.path("files").isEmpty());
        var elements = root.path("elements");
        require(elements.isArray() && !elements.isEmpty());
        for (var element : elements) {
            require(element.path("type").isString());
            require(!"image".equals(element.path("type").asString()));
        }
    }

    /** An absolute http(s) URL with a host and no user info. */
    public static boolean webLink(String href) {
        try {
            var uri = URI.create(href);
            return uri.getHost() != null
                    && uri.getUserInfo() == null
                    && ("https".equalsIgnoreCase(uri.getScheme())
                            || "http".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    public static void require(boolean valid) {
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
}
