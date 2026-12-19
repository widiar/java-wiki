package local.dms.repository.graph;

import local.dms.domain.dto.graph.GraphDetails;
import local.dms.domain.dto.graph.GraphItem;
import local.dms.domain.dto.graph.GraphPlayback;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.*;

/** SQL access to {@code wiki.dms_graph}. A graph's version is its {@code modified} timestamp. */
@Repository
public class GraphRepository {
    private final JdbcTemplate db;
    private final JsonMapper json;

    public GraphRepository(JdbcTemplate db, JsonMapper json) {
        this.db = db;
        this.json = json;
    }

    private GraphDetails read(ResultSet row, int index) throws SQLException {
        return new GraphDetails(
                row.getLong("id"),
                row.getString("name"),
                json.readTree(row.getString("definition")),
                row.getTimestamp("modified").toInstant());
    }

    public GraphDetails create(String name, String definition, String author) {
        return db.queryForObject(
                """
                INSERT INTO wiki.dms_graph(name,definition,author) VALUES (?,?::jsonb,?)
                RETURNING id,name,definition,modified
                """,
                this::read,
                name,
                definition,
                author);
    }

    public List<GraphItem> list() {
        return db.query(
                "SELECT id,name FROM wiki.dms_graph ORDER BY name,id",
                (rs, i) -> new GraphItem(rs.getLong(1), rs.getString(2)));
    }

    public List<GraphDetails> find(long id) {
        return db.query(
                "SELECT id,name,definition,modified FROM wiki.dms_graph WHERE id=?",
                this::read,
                id);
    }

    /** Row-locks the graph only if it is still at the version the client edited. */
    public List<Long> lockVersion(long id, Timestamp modified) {
        return db.queryForList(
                "SELECT id FROM wiki.dms_graph WHERE id=? AND modified=? FOR UPDATE",
                Long.class,
                id,
                modified);
    }

    /** True if any non-deleted PUBLIC page embeds the graph. */
    public boolean isPublic(long id) {
        return Boolean.TRUE.equals(db.queryForObject(
                """
                SELECT EXISTS (SELECT FROM wiki.dms_page_graph r JOIN wiki.dms_page p ON p.id=r.page_id
                    WHERE r.graph_id=? AND p.visibility='PUBLIC' AND p.deleted_at IS NULL)
                """,
                Boolean.class,
                id));
    }

    /**
     * Conditional update; empty when the version changed. The new {@code modified} is forced to grow
     * by at least 1 microsecond so two quick saves never share a version.
     */
    public List<GraphDetails> update(
            long id, String name, String definition, String author, Timestamp modified) {
        return db.query(
                """
                UPDATE wiki.dms_graph SET name=?, definition=?::jsonb, author=?,
                  modified=greatest(clock_timestamp(),modified + interval '1 microsecond')
                WHERE id=? AND modified=? RETURNING id,name,definition,modified
                """,
                this::read,
                name,
                definition,
                author,
                id,
                modified);
    }

    /** The graph for guests, only while some live PUBLIC page embeds it; empty otherwise. */
    public List<GraphPlayback> playback(long id) {
        return db.query(
                """
                SELECT g.id, g.name, g.definition FROM wiki.dms_graph g WHERE g.id=? AND EXISTS (
                  SELECT FROM wiki.dms_page_graph r JOIN wiki.dms_page p ON p.id=r.page_id
                  WHERE r.graph_id=g.id AND p.visibility='PUBLIC' AND p.deleted_at IS NULL)
                """,
                (rs, i) ->
                        new GraphPlayback(
                                rs.getLong(1), rs.getString(2), json.readTree(rs.getString(3))),
                id);
    }
}
