package local.dms.graph;

import java.security.Principal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/graphs")
class GraphApi {
    private final JdbcTemplate db;
    private final JsonMapper json;

    GraphApi(JdbcTemplate db, JsonMapper json) {
        this.db = db;
        this.json = json;
    }
    record Input(String name, JsonNode definition, Instant modified, boolean confirmPublic) {}
    record Graph(long id, String name, JsonNode definition, Instant modified) {}

    static String validate(Input input) {
        GraphValidator.validate(input.definition());
        if (input.name() == null || input.name().isBlank() || input.name().length() > 240) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return input.name().strip();
    }

    private Graph read(ResultSet row, int index) throws SQLException {
        return new Graph(row.getLong("id"), row.getString("name"),
                json.readTree(row.getString("definition")), row.getTimestamp("modified").toInstant());
    }

    @PostMapping
    Graph create(@RequestBody Input input, Principal member) {
        return db.queryForObject("""
                INSERT INTO wiki.dms_graph(name,definition,author) VALUES (?,?::jsonb,?)
                RETURNING id,name,definition,modified
                """, this::read, validate(input), input.definition().toString(), member.getName());
    }

    record Item(long id, String name) {}

    @GetMapping
    java.util.List<Item> list() {
        return db.query("SELECT id,name FROM wiki.dms_graph ORDER BY name,id",
                (rs, i) -> new Item(rs.getLong(1), rs.getString(2)));
    }

    @GetMapping("/{id}")
    Graph get(@PathVariable long id) {
        return db.query("SELECT id,name,definition,modified FROM wiki.dms_graph WHERE id=?", this::read, id)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PutMapping("/{id}")
    @org.springframework.transaction.annotation.Transactional
    public Graph update(@PathVariable long id, @RequestBody Input input, Principal member) {
        String name = validate(input);
        if (input.modified() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        var locked = db.queryForList("SELECT id FROM wiki.dms_graph WHERE id=? AND modified=? FOR UPDATE",
                Long.class, id, java.sql.Timestamp.from(input.modified()));
        if (locked.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT);
        // Separate statement after acquiring the lock sees concurrent page publications.
        boolean visible = Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS (SELECT FROM wiki.dms_page_graph r JOIN wiki.dms_page p ON p.id=r.page_id
                    WHERE r.graph_id=? AND p.visibility='PUBLIC' AND p.deleted_at IS NULL)
                """, Boolean.class, id));
        if (visible && !input.confirmPublic()) throw new ResponseStatusException(HttpStatus.PRECONDITION_FAILED);
        return db.query("""
                UPDATE wiki.dms_graph SET name=?, definition=?::jsonb, author=?,
                  modified=greatest(clock_timestamp(),modified + interval '1 microsecond')
                WHERE id=? AND modified=? RETURNING id,name,definition,modified
                """, this::read, name, input.definition().toString(), member.getName(), id,
                java.sql.Timestamp.from(input.modified())).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT));
    }
}
