package local.dms.util;

import org.dhatim.fastexcel.Workbook;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.List;

public final class ExportFile {
    public static String[] row(ResultSet results, int width) throws SQLException {
        var values = new String[width];
        for (int i = 0; i < width; i++) values[i] = results.getString(i + 1);
        return values;
    }

    public static void csv(OutputStream output, List<String> fields, ResultSet results)
            throws IOException, SQLException {
        var writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
        writer.write('\ufeff');
        csvLine(writer, fields.toArray(String[]::new));
        while (results.next()) csvLine(writer, row(results, fields.size()));
        writer.flush();
    }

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
