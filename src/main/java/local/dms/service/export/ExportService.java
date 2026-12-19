package local.dms.service.export;

import static local.dms.service.export.ExportConnectionService.require;

import jakarta.servlet.http.HttpServletResponse;

import local.dms.domain.dto.export.ExportColumn;
import local.dms.domain.dto.export.ExportPlan;
import local.dms.domain.dto.export.ExportQuery;
import local.dms.domain.dto.export.FilterJoin;
import local.dms.util.export.ExportFile;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.sql.*;
import java.util.*;
import java.util.concurrent.Semaphore;

/**
 * Runs exporter queries against an external source and streams the result as JSON preview, CSV or
 * XLSX. At most four exports run at once; extra requests get 429.
 */
@org.springframework.stereotype.Service
public class ExportService {

    private final ExportConnectionService connections;
    private final Semaphore slots = new Semaphore(4);

    public ExportService(ExportConnectionService connections) {
        this.connections = connections;
    }

    /** Quotes a SQL identifier ({@code "name"}, inner quotes doubled). */
    static String quote(String name) {
        return "\"" + name.replace("\"", "\"\"") + "\"";
    }

    /**
     * Builds the SELECT for a query.
     *
     * <p>Fields and filter columns must be real columns of the table, so they can be quoted safely;
     * filter values are always bind parameters. Filters are joined left to right with their AND/OR,
     * without grouping. LIKE means "contains" (strpos on the text value). Preview is capped at 100 rows.
     */
    static ExportPlan plan(
            String table, List<ExportColumn> columns, ExportQuery query, boolean preview) {
        var allowed = columns.stream().map(ExportColumn::name).toList();
        var fields = query.fields();
        require(
                fields != null
                        && !fields.isEmpty()
                        && new HashSet<>(fields).size() == fields.size()
                        && allowed.containsAll(fields)
                        && query.filters() != null);
        var where = new StringBuilder();
        var values = new ArrayList<String>();
        for (var f : query.filters()) {
            require(
                    f != null
                            && allowed.contains(f.field())
                            && f.value() != null
                            && f.operator() != null);
            if (!where.isEmpty()) where.append(f.join() == FilterJoin.OR ? " OR " : " AND ");
            var field = quote(f.field());
            if ("LIKE".equals(f.operator())) {
                where.append("strpos(CAST(" + field + " AS text), ?) > 0");
            } else {
                String operator =
                        switch (f.operator()) {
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
        return new ExportPlan(
                "SELECT "
                        + String.join(", ", fields.stream().map(ExportService::quote).toList())
                        + " FROM "
                        + table
                        + (where.isEmpty() ? "" : " WHERE " + where)
                        + (preview ? " LIMIT 100" : ""),
                values);
    }

    /** Reads the table's column names and types from an empty result set. */
    private List<ExportColumn> columns(ExportConnectionService.Target target) throws SQLException {
        try (var statement = target.connection().createStatement()) {
            statement.setQueryTimeout(30);
            try (var rows =
                    statement.executeQuery("SELECT * FROM " + target.table() + " LIMIT 0")) {
                var meta = rows.getMetaData();
                var result = new ArrayList<ExportColumn>();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    result.add(new ExportColumn(meta.getColumnName(i), meta.getColumnTypeName(i)));
                }
                return result;
            }
        }
    }

    /**
     * Handles one exporter action: {@code columns}, {@code preview}, {@code csv} or {@code xlsx}.
     *
     * <p>Returns the JSON body for columns/preview; for files it writes the response itself and
     * returns null. SQL errors map to 400 for bad input (SQLSTATE class 22/42) and 502 otherwise. If
     * the download already started, the error can only abort the stream.
     */
    public Object execute(String action, ExportQuery query, HttpServletResponse response)
            throws IOException {
        if (!slots.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        try (var target = connections.open(query.source(), query.table())) {
            var columns = columns(target);
            if ("columns".equals(action)) return columns;
            boolean preview = "preview".equals(action);
            var plan = plan(target.table(), columns, query, preview);
            try (var statement = target.connection().prepareStatement(plan.sql())) {
                statement.setQueryTimeout(120);
                statement.setFetchSize(500);
                for (int i = 0; i < plan.values().size(); i++) {
                    // Types.OTHER sends the value untyped, so PostgreSQL casts it to the column's type.
                    statement.setObject(i + 1, plan.values().get(i), Types.OTHER);
                }
                try (var rows = statement.executeQuery()) {
                    if (preview) {
                        var result = new ArrayList<String[]>();
                        while (rows.next()) result.add(ExportFile.row(rows, query.fields().size()));
                        return result;
                    }
                    boolean csv = "csv".equals(action);
                    response.setContentType(
                            csv
                                    ? "text/csv;charset=UTF-8"
                                    : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                    response.setHeader(
                            "Content-Disposition", "attachment; filename=export." + action);
                    if (csv) ExportFile.csv(response.getOutputStream(), query.fields(), rows);
                    else ExportFile.xlsx(response.getOutputStream(), query.fields(), rows);
                    return null;
                }
            }
        } catch (SQLException e) {
            if (response.isCommitted()) throw new IOException("Export interrupted");
            response.resetBuffer();
            String state = Objects.toString(e.getSQLState(), "");
            throw new ResponseStatusException(
                    state.startsWith("22") || state.startsWith("42")
                            ? HttpStatus.BAD_REQUEST
                            : HttpStatus.BAD_GATEWAY);
        } finally {
            slots.release();
        }
    }
}
