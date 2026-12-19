package local.dms.service.export;

import static local.dms.service.export.ExportService.*;

import static org.junit.jupiter.api.Assertions.*;

import local.dms.domain.dto.export.ConnectionSettings;
import local.dms.domain.dto.export.ExportColumn;
import local.dms.domain.dto.export.ExportFilter;
import local.dms.domain.dto.export.ExportQuery;
import local.dms.domain.dto.export.FilterJoin;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.json.JsonMapper;

import java.util.*;

import javax.crypto.Cipher;

class ExportApiTest {
    private final List<ExportColumn> columns =
            List.of(new ExportColumn("key", "int4"), new ExportColumn("item", "text"));
    private final UUID id = UUID.randomUUID();
    private final ConnectionSettings settings =
            new ConnectionSettings(
                    "Reports",
                    "db.example",
                    5432,
                    "reports",
                    "sales",
                    "reader",
                    true,
                    List.of("orders"));

    @Test
    void checksIdentifiersAndBindsFiltersWithAnd() {
        var filters =
                List.of(
                        new ExportFilter("key", "GTE", "5"),
                        new ExportFilter("item", "LIKE", "%_'"));
        var q = new ExportQuery(id, "orders", List.of("item"), filters);
        var result = plan("orders", columns, q, true);
        assertEquals(
                "SELECT \"item\" FROM orders WHERE \"key\" >= ? AND strpos(CAST(\"item\" AS text),"
                    + " ?) > 0 LIMIT 100",
                result.sql());
        assertEquals(List.of("5", "%_'"), result.values());
        assertFalse(plan("orders", columns, q, false).sql().contains("LIMIT"));
        assertEquals("\"a\"\"b\"", quote("a\"b"));
        for (var op : List.of("GT", "LT", "GTE", "LTE", "EQUAL")) {
            var query =
                    new ExportQuery(
                            id,
                            "orders",
                            List.of("key"),
                            List.of(new ExportFilter("key", op, "12")));
            assertEquals(List.of("12"), plan("orders", columns, query, false).values());
        }
    }

    @Test
    void combinesOrAndAndInSqlOrderForPreviewAndDownload() {
        var q =
                new ExportQuery(
                        id,
                        "orders",
                        List.of("item"),
                        List.of(
                                new ExportFilter("key", "EQUAL", "1"),
                                new ExportFilter("key", "GT", "10", FilterJoin.OR),
                                new ExportFilter("key", "LTE", "20", FilterJoin.AND)));
        var sql = "SELECT \"item\" FROM orders WHERE \"key\" = ? OR \"key\" > ? AND \"key\" <= ?";
        assertEquals(sql, plan("orders", columns, q, false).sql());
        assertEquals(sql + " LIMIT 100", plan("orders", columns, q, true).sql());
        assertEquals(List.of("1", "10", "20"), plan("orders", columns, q, false).values());
    }

    @Test
    void refusesUnknownFieldsAndOperators() {
        for (var invalid :
                List.of(
                        new ExportQuery(id, "orders", List.of("*"), List.of()),
                        new ExportQuery(
                                id,
                                "orders",
                                List.of("item"),
                                List.of(new ExportFilter("missing", "GT", "1"))),
                        new ExportQuery(
                                id,
                                "orders",
                                List.of("item"),
                                List.of(new ExportFilter("key", "OTHER", "1"))))) {
            assertThrows(
                    ResponseStatusException.class, () -> plan("orders", columns, invalid, false));
        }
    }

    @Test
    void authenticatesEncryptedConnectionSettingsAndRejectsMissingKey() {
        var json = new JsonMapper();
        var service =
                new ExportConnectionService(
                        null, json, Base64.getEncoder().encodeToString(new byte[32]));
        byte[] clear = {1, 2, 3};
        var encrypted = service.crypt(Cipher.ENCRYPT_MODE, id, settings, clear);
        assertArrayEquals(clear, service.crypt(Cipher.DECRYPT_MODE, id, settings, encrypted));
        assertThrows(
                ResponseStatusException.class,
                () -> service.crypt(Cipher.DECRYPT_MODE, UUID.randomUUID(), settings, encrypted));
        encrypted[12] ^= 1;
        assertThrows(
                ResponseStatusException.class,
                () -> service.crypt(Cipher.DECRYPT_MODE, id, settings, encrypted));
        assertThrows(
                ResponseStatusException.class,
                () ->
                        new ExportConnectionService(null, json, "")
                                .crypt(Cipher.ENCRYPT_MODE, id, settings, clear));
    }
}
