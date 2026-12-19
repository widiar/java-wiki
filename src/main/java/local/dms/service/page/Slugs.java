package local.dms.service.page;

import local.dms.repository.page.PageRepository;

import java.util.Collection;
import java.util.Locale;

/** URL slugs from titles. Keep base() in step with the backfill in V13__slugs.sql. */
public final class Slugs {
    private Slugs() {}

    /** Lowercase ASCII words joined by "-", at most 72 chars; {@code fallback} if nothing is left. */
    public static String base(String text, String fallback) {
        String slug =
                text.toLowerCase(Locale.ROOT)
                        .replaceAll("[^a-z0-9]+", "-")
                        .replaceAll("^-+|-+$", "");
        if (slug.length() > 72) slug = slug.substring(0, 72).replaceAll("-+$", "");
        return slug.isEmpty() ? fallback : slug;
    }

    /** {@code base}, or the first free {@code base-2}, {@code base-3}, ... */
    public static String unique(String base, Collection<String> taken) {
        if (!taken.contains(base)) return base;
        for (int n = 2; ; n++) {
            String candidate = base + "-" + n;
            if (!taken.contains(candidate)) return candidate;
        }
    }

    /** Caller holds the space lock. self excludes the page being renamed. */
    public static String forPage(PageRepository db, long space, String title, Long self) {
        String base = base(title, "page");
        return unique(base, db.pageSlugs(space, base, self));
    }

    public static String forSpace(PageRepository db, String name, Long self) {
        String base = base(name, "space");
        return unique(base, db.spaceSlugs(base, self));
    }
}
