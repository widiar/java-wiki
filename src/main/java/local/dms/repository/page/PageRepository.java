package local.dms.repository.page;

import local.dms.domain.dto.page.CreatePage;
import local.dms.domain.dto.page.PageDetails;
import local.dms.domain.dto.page.PageItem;
import local.dms.domain.dto.page.PublicPage;
import local.dms.domain.dto.page.SavePage;
import local.dms.domain.dto.page.TrashedPage;
import local.dms.domain.entity.PageTreeRow;
import local.dms.domain.entity.Space;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.*;

/**
 * SQL access for pages and spaces: tree structure, content, slugs and their redirect history,
 * page-to-graph/image links, and Trash.
 *
 * <p>Slug history tables keep old URLs working after a rename or move. Most writes here expect the
 * caller to hold the space lock (see PageTree).
 */
@Repository
public class PageRepository {
    private final JdbcTemplate db;

    public PageRepository(JdbcTemplate db) {
        this.db = db;
    }

    public List<Long> graphIds(long page) {
        return db.queryForList(
                "SELECT graph_id FROM wiki.dms_page_graph WHERE page_id=?", Long.class, page);
    }

    public List<Long> lockGraph(long graph) {
        return db.queryForList(
                "SELECT id FROM wiki.dms_graph WHERE id=? FOR UPDATE", Long.class, graph);
    }

    public void clearGraphs(long page) {
        db.update("DELETE FROM wiki.dms_page_graph WHERE page_id=?", page);
    }

    public void linkGraph(long page, long graph) {
        db.update("INSERT INTO wiki.dms_page_graph(page_id,graph_id) VALUES (?,?)", page, graph);
    }

    public void clearRedirect(long space, String slug) {
        db.update(
                "DELETE FROM wiki.dms_page_slug_history WHERE space_id = ? AND slug = ?",
                space,
                slug);
    }

    public long create(CreatePage input, String title, String slug, String author) {
        return db.queryForObject(
                """
                INSERT INTO wiki.dms_page(space_id, title, author, parent_id, slug) VALUES (?, ?, ?, ?, ?) RETURNING id
                """,
                Long.class,
                input.space(),
                title,
                author,
                input.parent(),
                slug);
    }

    /** True if page {@code id} is {@code parent} or an ancestor of it, i.e. the move would create a cycle. */
    public boolean isAncestor(long id, Long parent) {
        return Boolean.TRUE.equals(db.queryForObject(
                """
                WITH RECURSIVE ancestors AS (
                    SELECT id, parent_id FROM wiki.dms_page WHERE id = ?
                    UNION
                    SELECT p.id, p.parent_id FROM wiki.dms_page p JOIN ancestors a ON p.id = a.parent_id
                ) SELECT EXISTS (SELECT FROM ancestors WHERE id = ?)
                """,
                Boolean.class,
                parent,
                id));
    }

    public record BranchPage(long id, String title, String slug) {}

    /**
     * A live page and all its descendants in the same space, deleted ones included, so a cross-space
     * move takes the whole branch along.
     */
    public List<BranchPage> branch(long space, long id) {
        return db.query(
                """
                WITH RECURSIVE branch AS (
                    SELECT id, title, slug FROM wiki.dms_page
                    WHERE space_id = ? AND id = ? AND deleted_at IS NULL
                    UNION
                    SELECT p.id, p.title, p.slug FROM wiki.dms_page p
                    JOIN branch b ON p.parent_id = b.id WHERE p.space_id = ?
                ) SELECT id, title, slug FROM branch ORDER BY id
                """,
                (r, n) -> new BranchPage(r.getLong(1), r.getString(2), r.getString(3)),
                space, id, space);
    }

    public void transfer(long id, long space, String slug) {
        db.update("UPDATE wiki.dms_page SET space_id = ?, slug = ? WHERE id = ?", space, slug, id);
    }

    public int reparent(long id, long space, Long parent) {
        return db.update(
                "UPDATE wiki.dms_page SET parent_id = ? WHERE id = ? AND space_id = ? AND deleted_at IS NULL",
                parent, id, space);
    }

    /** Locks all live spaces in id order before reordering them. */
    public void lockSpaceOrder() {
        db.queryForList("SELECT id FROM wiki.dms_space WHERE deleted_at IS NULL ORDER BY id FOR UPDATE", Long.class);
    }

    /** Live children of {@code parent} (null = space root), in sidebar order. */
    public List<Long> siblings(long space, Long parent) {
        return db.queryForList(
                """
                SELECT id FROM wiki.dms_page WHERE space_id = ? AND parent_id IS NOT DISTINCT FROM CAST(? AS bigint)
                  AND deleted_at IS NULL ORDER BY sort_order, id
                """, Long.class, space, parent);
    }

    public void orderSpaces(List<Long> ids) {
        db.batchUpdate("UPDATE wiki.dms_space SET sort_order = ? WHERE id = ?", positions(ids));
    }

    public void orderPages(List<Long> ids) {
        db.batchUpdate("UPDATE wiki.dms_page SET sort_order = ? WHERE id = ?", positions(ids));
    }

    /** Batch arguments that set {@code sort_order} to 1, 2, 3, ... in list order. */
    private static List<Object[]> positions(List<Long> ids) {
        var rows = new ArrayList<Object[]>();
        for (int i = 0; i < ids.size(); i++) rows.add(new Object[] {i + 1, ids.get(i)});
        return rows;
    }

    public List<PageItem> list() {
        return db.query(
                """
                SELECT p.id, p.space_id, p.parent_id, p.title, p.slug, s.slug, p.icon FROM wiki.dms_page p
                JOIN wiki.dms_space s ON s.id = p.space_id WHERE p.deleted_at IS NULL ORDER BY s.sort_order, s.id, p.sort_order, p.id
                """,
                (r, n) ->
                        new PageItem(
                                r.getLong(1),
                                r.getLong(2),
                                r.getObject(3, Long.class),
                                r.getString(4),
                                r.getString(5),
                                r.getString(6),
                                r.getString(7)));
    }

    /**
     * Finds a page by space slug and page slug, current or historical (renamed/moved pages). With
     * {@code publicOnly}, only live PUBLIC pages match.
     */
    public List<Long> resolve(String space, String slug, boolean publicOnly) {
        return db.queryForList(
                """
                WITH source AS (
                    SELECT id FROM wiki.dms_space WHERE slug = ?
                    UNION SELECT space_id FROM wiki.dms_space_slug_history WHERE slug = ?
                ), candidates AS (
                    SELECT id FROM wiki.dms_page WHERE space_id IN (SELECT id FROM source) AND slug = ?
                    UNION SELECT page_id FROM wiki.dms_page_slug_history
                          WHERE space_id IN (SELECT id FROM source) AND slug = ?
                )
                SELECT id FROM wiki.dms_page WHERE id IN (SELECT id FROM candidates)
                  AND deleted_at IS NULL AND (NOT ? OR visibility = 'PUBLIC')
                """,
                Long.class, space, space, slug, slug, publicOnly);
    }

    public List<PageDetails> find(long id) {
        return db.query(
                """
                SELECT p.id, p.title, p.content, COALESCE(a.display_name, ''), p.modified, p.visibility
                FROM wiki.dms_page p
                LEFT JOIN wiki.dms_account a ON a.username = p.author
                WHERE p.id = ? AND p.deleted_at IS NULL
                """,
                (r, n) ->
                        new PageDetails(
                                r.getLong(1),
                                r.getString(2),
                                r.getString(3),
                                r.getString(4),
                                r.getTimestamp(5).toInstant().toString(),
                                r.getString(6)),
                id);
    }

    /**
     * Conditional save; returns 0 if the page was deleted or {@code modified} no longer matches. The
     * new {@code modified} always grows by at least 1 microsecond.
     */
    public int save(long id, SavePage input, String title, String slug, String author) {
        return db.update(
                """
                UPDATE wiki.dms_page SET title = ?, slug = ?, content = ?::jsonb, visibility = ?, author = ?, modified = GREATEST(clock_timestamp(), modified + interval '1 microsecond')
                WHERE id = ? AND deleted_at IS NULL AND modified = ?
                """,
                title,
                slug,
                input.content().toString(),
                input.visibility(),
                author,
                id,
                Timestamp.from(input.modified()));
    }

    public void clearImages(long id) {
        db.update("DELETE FROM wiki.dms_page_image WHERE page_id = ?", id);
    }

    public void linkImage(long id, UUID asset) {
        db.update("INSERT INTO wiki.dms_page_image VALUES (?, ?)", id, asset);
    }

    public List<Map<String, Object>> currentSlug(long id) {
        return db.queryForList("SELECT space_id, title, slug FROM wiki.dms_page WHERE id = ?", id);
    }

    /** Records an old slug as a redirect to the page (an existing redirect is taken over). */
    public void redirect(long space, String old, long id) {
        db.update(
                """
                INSERT INTO wiki.dms_page_slug_history(space_id, slug, page_id) VALUES (?, ?, ?)
                ON CONFLICT (space_id, slug) DO UPDATE SET page_id = EXCLUDED.page_id
                """,
                space,
                old,
                id);
    }

    /** Share-locks an existing image so it cannot be removed while the page save links it. */
    public List<UUID> lockImage(UUID stored) {
        return db.queryForList(
                "SELECT id FROM wiki.dms_image WHERE id = ? FOR SHARE", UUID.class, stored);
    }

    public List<Long> lockSpace(long space) {
        return db.queryForList(
                "SELECT id FROM wiki.dms_space WHERE id = ? AND deleted_at IS NULL FOR UPDATE", Long.class, space);
    }

    public List<Long> pageSpace(long id) {
        return db.queryForList("SELECT space_id FROM wiki.dms_page WHERE id = ?", Long.class, id);
    }

    public List<Long> parent(long space, Long parent) {
        return db.queryForList(
                "SELECT id FROM wiki.dms_page WHERE space_id = ? AND id = ? AND deleted_at IS NULL",
                Long.class,
                space,
                parent);
    }

    /** All live pages with a visibility flag, in sidebar order; filtered by PublicTree. */
    public List<PageTreeRow> publicTree() {
        return db.query(
                """
                SELECT p.id, p.space_id, s.name, p.parent_id, p.title, p.visibility = 'PUBLIC', p.slug, s.slug, p.icon, s.icon
                FROM wiki.dms_page p JOIN wiki.dms_space s ON p.space_id=s.id
                WHERE p.deleted_at IS NULL ORDER BY s.sort_order, s.id, p.sort_order, p.id
                """,
                (r, i) ->
                        new PageTreeRow(
                                r.getLong(1),
                                r.getLong(2),
                                r.getString(3),
                                r.getObject(4, Long.class),
                                r.getString(5),
                                r.getBoolean(6),
                                r.getString(7),
                                r.getString(8),
                                r.getString(9),
                                r.getString(10)));
    }

    public List<PublicPage> publicPage(long id) {
        return db.query(
                """
                SELECT id, title, content FROM wiki.dms_page
                WHERE id = ? AND visibility = 'PUBLIC' AND deleted_at IS NULL
                """,
                (rs, i) -> new PublicPage(rs.getLong(1), rs.getString(2), rs.getString(3)),
                id);
    }

    /**
     * Slugs in the space that clash with {@code base} or {@code base-N}, current and historical,
     * ignoring the page {@code self}.
     */
    public List<String> pageSlugs(long space, String base, Long self) {
        return db.queryForList(
                """
                SELECT slug FROM (
                    SELECT space_id, slug, id FROM wiki.dms_page
                    UNION ALL SELECT space_id, slug, page_id FROM wiki.dms_page_slug_history
                ) reserved WHERE space_id = ? AND (slug = ? OR slug LIKE ?) AND id IS DISTINCT FROM ?
                """,
                String.class,
                space,
                base,
                base + "-%",
                self);
    }

    /** Like pageSlugs, for space slugs. */
    public List<String> spaceSlugs(String base, Long self) {
        return db.queryForList(
                """
                SELECT slug FROM (
                    SELECT id AS space_id, slug FROM wiki.dms_space
                    UNION ALL SELECT space_id, slug FROM wiki.dms_space_slug_history
                ) reserved WHERE (slug = ? OR slug LIKE ?) AND space_id IS DISTINCT FROM ?
                """,
                String.class,
                base,
                base + "-%",
                self);
    }

    public List<Space> spaces(boolean trashed) {
        return db.query(
                "SELECT id, name, slug, icon FROM wiki.dms_space WHERE (deleted_at IS NOT NULL) = ? ORDER BY sort_order, id",
                (row, n) -> new Space(row.getLong(1), row.getString(2), row.getString(3), row.getString(4)),
                trashed);
    }

    /** Keeps the old space slug as a redirect (if it changes), then renames. Returns the space's icon. */
    public String renameSpace(long id, String name, String slug) {
        db.update(
                """
                INSERT INTO wiki.dms_space_slug_history(slug, space_id)
                SELECT slug, id FROM wiki.dms_space WHERE id = ? AND slug <> ?
                ON CONFLICT (slug) DO NOTHING
                """, id, slug);
        return db.queryForObject(
                "UPDATE wiki.dms_space SET name = ?, slug = ? WHERE id = ? RETURNING icon", String.class, name, slug, id);
    }

    public int spaceIcon(long id, String icon) {
        return db.update("UPDATE wiki.dms_space SET icon = ? WHERE id = ? AND deleted_at IS NULL", icon, id);
    }

    /** Leaves {@code modified} alone so an open draft of the page can still be saved. */
    public int pageIcon(long id, String icon) {
        return db.update("UPDATE wiki.dms_page SET icon = ? WHERE id = ? AND id <> 0 AND deleted_at IS NULL", icon, id);
    }

    public boolean spaceHasPages(long id) {
        // Include pages deleted individually before the space was moved to Trash.
        return Boolean.TRUE.equals(db.queryForObject(
                "SELECT EXISTS (SELECT FROM wiki.dms_page WHERE space_id = ?)", Boolean.class, id));
    }

    /** Locks a trashed space only if {@code name} matches (purge confirmation). */
    public boolean lockTrashedSpace(long id, String name) {
        return !db.queryForList(
                "SELECT id FROM wiki.dms_space WHERE id = ? AND name = ? AND deleted_at IS NOT NULL FOR UPDATE",
                Long.class, id, name).isEmpty();
    }

    public void purgeSpacePages(long id) {
        // Page history and asset references cascade. The existing trigger releases unused images.
        db.update("DELETE FROM wiki.dms_page WHERE space_id = ?", id);
    }

    public void deleteEmptySpace(long id) {
        db.update("DELETE FROM wiki.dms_page_slug_history WHERE space_id = ?", id);
        db.update("DELETE FROM wiki.dms_space_slug_history WHERE space_id = ?", id);
        db.update("DELETE FROM wiki.dms_space WHERE id = ?", id);
    }

    /**
     * Moves a space to Trash with its live pages. Those pages are flagged {@code trashed_with_space}
     * so restoring the space brings back only them, not pages that were deleted on their own.
     */
    public void trashSpace(long id) {
        db.update("UPDATE wiki.dms_space SET deleted_at = now() WHERE id = ?", id);
        db.update(
                """
                UPDATE wiki.dms_page SET deleted_at = now(), trashed_with_space = true, modified = clock_timestamp()
                WHERE space_id = ? AND deleted_at IS NULL
                """, id);
    }

    public boolean restoreSpace(long id) {
        if (db.update("UPDATE wiki.dms_space SET deleted_at = NULL WHERE id = ? AND deleted_at IS NOT NULL", id) == 0)
            return false;
        db.update(
                """
                UPDATE wiki.dms_page SET deleted_at = NULL, trashed_with_space = false,
                    modified = clock_timestamp()
                WHERE space_id = ? AND trashed_with_space
                """, id);
        return true;
    }

    public long createSpace(String name, String slug) {
        return db.queryForObject(
                "INSERT INTO wiki.dms_space(name, slug) VALUES (?, ?) RETURNING id",
                Long.class,
                name,
                slug);
    }

    /** Pages in Trash whose space is still live (trashed spaces are listed separately). */
    public List<TrashedPage> removed() {
        return db.query(
                """
                SELECT p.id, p.title, s.name FROM wiki.dms_page p JOIN wiki.dms_space s ON s.id=p.space_id
                WHERE p.deleted_at IS NOT NULL AND s.deleted_at IS NULL ORDER BY p.deleted_at DESC
                """,
                (row, n) -> new TrashedPage(row.getLong(1), row.getString(2), row.getString(3)));
    }

    /** Soft-deletes a page only if it has no live children. */
    public int remove(long id) {
        return db.update(
                """
                UPDATE wiki.dms_page SET deleted_at = now(), modified = clock_timestamp()
                WHERE id = ? AND deleted_at IS NULL
                AND NOT EXISTS (SELECT FROM wiki.dms_page WHERE parent_id = ? AND deleted_at IS NULL)
                """,
                id,
                id);
    }

    /** Hard delete of a trashed page, only when {@code title} matches. */
    public int purge(long id, String title) {
        return db.update(
                "DELETE FROM wiki.dms_page WHERE id = ? AND deleted_at IS NOT NULL AND title = ?",
                id,
                title);
    }

    /** Restores a trashed page as PRIVATE; a deleted parent is replaced by the space root. */
    public int restore(long id) {
        return db.update(
                """
                UPDATE wiki.dms_page p SET deleted_at = NULL, visibility = 'PRIVATE', modified = clock_timestamp(),
                    parent_id = (SELECT id FROM wiki.dms_page parent
                                 WHERE parent.id = p.parent_id AND parent.deleted_at IS NULL)
                WHERE p.id = ? AND p.deleted_at IS NOT NULL
                """,
                id);
    }
}
