package local.dms.wiki;

import java.util.*;

final class PublicTree {
    record Row(long id, long space, String spaceName, Long parent, String title, boolean visible, String slug, String spaceSlug) {}
    record Item(long id, long space, String spaceName, Long parent, String title, String slug, String spaceSlug) {}

    static List<Item> project(List<Row> rows) {
        var byId = new HashMap<Long, Row>();
        for (var row : rows) byId.put(row.id(), row);
        var result = new ArrayList<Item>();
        for (var row : rows) {
            if (!row.visible()) continue;
            var parent = byId.get(row.parent());
            var seen = new HashSet<Long>();
            while (parent != null && !parent.visible()) {
                if (!seen.add(parent.id())) { parent = null; break; }
                parent = byId.get(parent.parent());
            }
            Long ancestor = parent != null && parent.space() == row.space() ? parent.id() : null;
            result.add(new Item(row.id(), row.space(), row.spaceName(), ancestor, row.title(), row.slug(), row.spaceSlug()));
        }
        return result;
    }
}
