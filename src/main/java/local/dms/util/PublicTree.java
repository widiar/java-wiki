package local.dms.util;

import local.dms.domain.dto.PublicPageItem;
import local.dms.domain.entity.PageTreeRow;

import java.util.*;

public final class PublicTree {

    public static List<PublicPageItem> project(List<PageTreeRow> rows) {
        var byId = new HashMap<Long, PageTreeRow>();
        for (var row : rows) byId.put(row.id(), row);
        var result = new ArrayList<PublicPageItem>();
        for (var row : rows) {
            if (!row.visible()) continue;
            var parent = byId.get(row.parent());
            var seen = new HashSet<Long>();
            while (parent != null && !parent.visible()) {
                if (!seen.add(parent.id())) {
                    parent = null;
                    break;
                }
                parent = byId.get(parent.parent());
            }
            Long ancestor = parent != null && parent.space() == row.space() ? parent.id() : null;
            result.add(
                    new PublicPageItem(
                            row.id(),
                            row.space(),
                            row.spaceName(),
                            ancestor,
                            row.title(),
                            row.slug(),
                            row.spaceSlug()));
        }
        return result;
    }
}
