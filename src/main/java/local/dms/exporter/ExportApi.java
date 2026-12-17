package local.dms.exporter;

import java.io.IOException;
import java.sql.*;
import java.util.*;
import java.util.concurrent.Semaphore;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static local.dms.exporter.ExportConnections.require;

@RestController
@RequestMapping("/api/public/export")
class ExportApi {
    record Column(String name, String type) {}
    enum Join { AND, OR }
    record Filter(String field, String operator, String value, Join join) {
        Filter(String field, String operator, String value) { this(field, operator, value, null); }
    }
    record Query(UUID source, String table, List<String> fields, List<Filter> filters) {}
    record Plan(String sql, List<String> values) {}
    private final ExportConnections connections;
    private final Semaphore slots = new Semaphore(4);
    ExportApi(ExportConnections connections) { this.connections = connections; }

    static String quote(String name) {
        return "\"" + name.replace("\"", "\"\"") + "\"";
    }

    static Plan plan(String table, List<Column> columns, Query query, boolean preview) {
        var allowed = columns.stream().map(Column::name).toList();
        var fields = query.fields();
        require(fields != null && !fields.isEmpty() && new HashSet<>(fields).size() == fields.size()
                && allowed.containsAll(fields) && query.filters() != null);
        var where = new StringBuilder();
        var values = new ArrayList<String>();
        for (var f : query.filters()) {
            require(f != null && allowed.contains(f.field()) && f.value() != null && f.operator() != null);
            if (!where.isEmpty()) where.append(f.join() == Join.OR ? " OR " : " AND ");
            var field = quote(f.field());
            if ("LIKE".equals(f.operator())) {
                where.append("strpos(CAST(" + field + " AS text), ?) > 0");
            } else {
                String operator = switch (f.operator()) {
                    case "EQUAL" -> "=";
                    case "GT" -> ">";
                    case "LT" -> "<";
                    case "GTE" -> ">=";
                    case "LTE" -> "<=";
                    default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
                };
                where.append(field + " " + operator + " ?");
            }
            values.add(f.value());
        }
        return new Plan("SELECT " + String.join(", ",fields.stream().map(ExportApi::quote).toList())
                + " FROM " + table + (where.isEmpty() ? "" : " WHERE " + where)
                + (preview ? " LIMIT 100" : ""), values);
    }

    private List<Column> columns(ExportConnections.Target target) throws SQLException {
        try (var statement = target.connection().createStatement()) {
            statement.setQueryTimeout(30);
            try (var rows = statement.executeQuery("SELECT * FROM " + target.table() + " LIMIT 0")) {
                var meta = rows.getMetaData();
                var result = new ArrayList<Column>();
                for (int i=1; i<=meta.getColumnCount(); i++) {
                    result.add(new Column(meta.getColumnName(i),meta.getColumnTypeName(i)));
                }
                return result;
            }
        }
    }

    @PostMapping("/{action:columns|preview|csv|xlsx}")
    Object execute(@PathVariable String action, @RequestBody Query query, HttpServletResponse response) throws IOException {
        if (!slots.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        try (var target = connections.open(query.source(),query.table())) {
            var columns = columns(target);
            if ("columns".equals(action)) return columns;
            boolean preview = "preview".equals(action);
            var plan = plan(target.table(),columns,query,preview);
            try (var statement = target.connection().prepareStatement(plan.sql())) {
                statement.setQueryTimeout(120);
                statement.setFetchSize(500);
                for (int i=0; i<plan.values().size(); i++) {
                    statement.setObject(i+1,plan.values().get(i),Types.OTHER);
                }
                try (var rows = statement.executeQuery()) {
                    if (preview) {
                        var result = new ArrayList<String[]>();
                        while (rows.next()) result.add(ExportFile.row(rows,query.fields().size()));
                        return result;
                    }
                    boolean csv = "csv".equals(action);
                    response.setContentType(csv ? "text/csv;charset=UTF-8" :
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                    response.setHeader("Content-Disposition","attachment; filename=export." + action);
                    if (csv) ExportFile.csv(response.getOutputStream(),query.fields(),rows);
                    else ExportFile.xlsx(response.getOutputStream(),query.fields(),rows);
                    return null;
                }
            }
        } catch (SQLException e) {
            if (response.isCommitted()) throw new IOException("Export interrupted");
            response.resetBuffer();
            String state = Objects.toString(e.getSQLState(),"");
            throw new ResponseStatusException(state.startsWith("22") || state.startsWith("42")
                    ? HttpStatus.BAD_REQUEST : HttpStatus.BAD_GATEWAY);
        } finally {
            slots.release();
        }
    }
}
