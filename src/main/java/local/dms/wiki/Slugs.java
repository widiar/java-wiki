package local.dms.wiki;

import java.util.Collection;
import java.util.Locale;
import org.springframework.jdbc.core.JdbcTemplate;

/** URL slugs from titles. Keep base() in step with the backfill in V13__slugs.sql. */
final class Slugs {
    private Slugs() {}

    static String base(String text, String fallback) {
        String slug = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (slug.length() > 72) slug = slug.substring(0, 72).replaceAll("-+$", "");
        return slug.isEmpty() ? fallback : slug;
    }

    static String unique(String base, Collection<String> taken) {
        if (!taken.contains(base)) return base;
        for (int n = 2; ; n++) {
            String candidate = base + "-" + n;
            if (!taken.contains(candidate)) return candidate;
        }
    }

    /** Caller holds the space lock. self excludes the page being renamed. */
    static String forPage(JdbcTemplate db, long space, String title, Long self) {
        String base = base(title, "page");
        return unique(base, db.queryForList("""
                SELECT slug FROM wiki.dms_page WHERE space_id = ? AND (slug = ? OR slug LIKE ?) AND id IS DISTINCT FROM ?
                """, String.class, space, base, base + "-%", self));
    }

    static String forSpace(JdbcTemplate db, String name) {
        String base = base(name, "space");
        return unique(base, db.queryForList("SELECT slug FROM wiki.dms_space WHERE slug = ? OR slug LIKE ?",
                String.class, base, base + "-%"));
    }
}
