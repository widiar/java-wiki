package local.dms.util.export;

import org.dhatim.fastexcel.Workbook;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.List;

/** Writes exporter result sets as CSV or XLSX; every value is written as text. */
public final class ExportFile {
    public static String[] row(ResultSet results, int width) throws SQLException {
        var values = new String[width];
        for (int i = 0; i < width; i++) values[i] = results.getString(i + 1);
        return values;
    }

    /** UTF-8 CSV with a BOM (so Excel detects the encoding) and CRLF line endings. */
    public static void csv(OutputStream output, List<String> fields, ResultSet results)
            throws IOException, SQLException {
        var writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
        writer.write('\ufeff');
        csvLine(writer, fields.toArray(String[]::new));
        while (results.next()) csvLine(writer, row(results, fields.size()));
        writer.flush();
    }

    /**
     * Writes one CSV row; every non-null value is quoted and null stays empty. Values that start with
     * = + - @ (formula injection), except plain negative numbers, get a leading apostrophe.
     */
    private static void csvLine(Writer writer, String[] values) throws IOException {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) writer.write(',');
            String value = values[i];
            if (value == null) continue;
            writer.write('"');
            String trimmed = value.stripLeading();
            if (!trimmed.isEmpty()
                    && "=+-@".indexOf(trimmed.charAt(0)) >= 0
                    && !trimmed.matches("-[0-9]+([.][0-9]+)?")) writer.write("'");
            writer.write(value.replace("\"", "\"\""));
            writer.write('"');
        }
        writer.write("\r\n");
    }

    /**
     * Streams rows into XLSX, starting a new sheet ("Data 2", ...) whenever one reaches Excel's
     * 1,048,576-row limit (header included). Flushes every 1000 rows to keep memory flat.
     */
    public static void xlsx(OutputStream output, List<String> fields, ResultSet results)
            throws IOException, SQLException {
        try (var book = new Workbook(output, "DMS", "1.0")) {
            int number = 0;
            boolean more = results.next();
            do {
                var sheet = book.newWorksheet("Data " + ++number);
                for (int i = 0; i < fields.size(); i++) sheet.inlineString(0, i, fields.get(i));
                int index = 1;
                while (more && index < 1048576) {
                    var values = row(results, fields.size());
                    for (int i = 0; i < values.length; i++) {
                        if (values[i] != null) sheet.inlineString(index, i, values[i]);
                    }
                    if (++index % 1000 == 0) sheet.flush();
                    more = results.next();
                }
                sheet.finish();
            } while (more);
        }
    }
}
