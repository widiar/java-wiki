package local.dms.util.export;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;

import java.io.*;
import java.sql.ResultSet;
import java.util.List;
import java.util.zip.ZipFile;

class ExportFileTest {
    private ResultSet data() throws Exception {
        var rs = mock(ResultSet.class);
        when(rs.next()).thenReturn(true, true, false);
        when(rs.getString(1)).thenReturn("=SUM(1,2)", "0012");
        when(rs.getString(2)).thenReturn("a,\"b", "Jakarta");
        return rs;
    }

    @Test
    void csvEscapesQuotesAndFormulaPrefixes() throws Exception {
        var out = new ByteArrayOutputStream();
        ExportFile.csv(out, List.of("id", "city"), data());
        assertEquals(
                "\ufeff\"id\",\"city\"\r\n\"'=SUM(1,2)\",\"a,\"\"b\"\r\n\"0012\",\"Jakarta\"\r\n",
                out.toString(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    void excelKeepsLeadingZerosAndNeverWritesFormulaCells() throws Exception {
        var out = new ByteArrayOutputStream();
        ExportFile.xlsx(out, List.of("id", "city"), data());
        var path = java.nio.file.Files.createTempFile("dms-export-", ".xlsx");
        try {
            java.nio.file.Files.write(path, out.toByteArray());
            try (var zip = new ZipFile(path.toFile())) {
                var part = zip.getEntry("xl/worksheets/sheet1.xml");
                var xml =
                        new String(
                                zip.getInputStream(part).readAllBytes(),
                                java.nio.charset.StandardCharsets.UTF_8);
                assertTrue(
                        xml.contains("0012")
                                && xml.contains("=SUM(1,2)")
                                && xml.contains("Jakarta"));
                assertFalse(xml.contains("<f>"));
            }
        } finally {
            java.nio.file.Files.deleteIfExists(path);
        }
    }
}
