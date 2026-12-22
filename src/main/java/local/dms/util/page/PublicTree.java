package local.dms.util.page;

import local.dms.domain.dto.page.PublicPageItem;
import local.dms.domain.entity.PageTreeRow;

import java.util.*;

/** Turns the full page tree into the public sidebar tree. */
public final class PublicTree {

    /**
     * Keeps only visible (PUBLIC) pages, in sidebar order. A public page under a private one is
     * attached to its nearest visible ancestor, or becomes a root. Rows must come in sidebar order
     * (space, then sort order).
     */
    public static List<PublicPageItem> project(List<PageTreeRow> rows) {
        // Walk in sidebar order so a hidden parent's children keep its position.
        var children = new HashMap<Long, List<PageTreeRow>>();
        for (var row : rows) children.computeIfAbsent(row.parent(), key -> new ArrayList<>()).add(row);
        record Entry(PageTreeRow row, Long visibleParent) {}
        var pending = new ArrayDeque<Entry>();
        for (var root : children.getOrDefault(null, List.of())) pending.addLast(new Entry(root, null));
        var result = new ArrayList<PublicPageItem>();
        while (!pending.isEmpty()) {
            var entry = pending.removeFirst();
            var row = entry.row();
            Long ancestor = entry.visibleParent();
            Long parent = row.visible() ? Long.valueOf(row.id()) : ancestor;
            var nested = children.getOrDefault(row.id(), List.of());
            for (int i = nested.size() - 1; i >= 0; i--) {
                var child = nested.get(i);
                if (child.space() == row.space()) pending.addFirst(new Entry(child, parent));
            }
            if (!row.visible()) continue;
            result.add(
                    new PublicPageItem(
                            row.id(),
                            row.space(),
                            row.spaceName(),
                            ancestor,
                            row.title(),
                            row.slug(),
                            row.spaceSlug(),
                            row.icon(),
                            row.spaceIcon()));
        }
        return result;
    }
}
