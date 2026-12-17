package local.dms.exporter;

import java.util.*;
import javax.crypto.Cipher;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;
import static local.dms.exporter.ExportApi.*;

class ExportApiTest {
    private final List<Column> columns = List.of(new Column("key","int4"), new Column("item","text"));
    private final UUID id = UUID.randomUUID();
    private final ExportConnections.Settings settings = new ExportConnections.Settings("Reports","db.example",5432,
            "reports","sales","reader",true,List.of("orders"));

    @Test void checksIdentifiersAndBindsFiltersWithAnd() {
        var filters = List.of(new Filter("key","GTE","5"),new Filter("item","LIKE","%_'"));
        var q = new Query(id,"orders",List.of("item"),filters);
        var result = plan("orders",columns,q,true);
        assertEquals("SELECT \"item\" FROM orders WHERE \"key\" >= ? AND strpos(CAST(\"item\" AS text), ?) > 0 LIMIT 100", result.sql());
        assertEquals(List.of("5","%_'"),result.values());
        assertFalse(plan("orders",columns,q,false).sql().contains("LIMIT"));
        assertEquals("\"a\"\"b\"",quote("a\"b"));
        for (var op : List.of("GT","LT","GTE","LTE","EQUAL")) {
            var query = new Query(id,"orders",List.of("key"),List.of(new Filter("key",op,"12")));
            assertEquals(List.of("12"),plan("orders",columns,query,false).values());
        }
    }

    @Test void combinesOrAndAndInSqlOrderForPreviewAndDownload() {
        var q = new Query(id,"orders",List.of("item"),List.of(
                new Filter("key","EQUAL","1"),
                new Filter("key","GT","10", Join.OR),
                new Filter("key","LTE","20", Join.AND)));
        var sql = "SELECT \"item\" FROM orders WHERE \"key\" = ? OR \"key\" > ? AND \"key\" <= ?";
        assertEquals(sql,plan("orders",columns,q,false).sql());
        assertEquals(sql + " LIMIT 100",plan("orders",columns,q,true).sql());
        assertEquals(List.of("1","10","20"),plan("orders",columns,q,false).values());
    }

    @Test void refusesUnknownFieldsAndOperators() {
        for (var invalid : List.of(
                new Query(id,"orders",List.of("*"),List.of()),
                new Query(id,"orders",List.of("item"),List.of(new Filter("missing","GT","1"))),
                new Query(id,"orders",List.of("item"),List.of(new Filter("key","OTHER","1"))))) {
            assertThrows(ResponseStatusException.class, () -> plan("orders",columns,invalid,false));
        }
    }

    @Test void authenticatesEncryptedConnectionSettingsAndRejectsMissingKey() {
        var json = new JsonMapper();
        var service = new ExportConnections(null,json,Base64.getEncoder().encodeToString(new byte[32]));
        byte[] clear = {1,2,3};
        var encrypted = service.crypt(Cipher.ENCRYPT_MODE,id,settings,clear);
        assertArrayEquals(clear,service.crypt(Cipher.DECRYPT_MODE,id,settings,encrypted));
        assertThrows(ResponseStatusException.class, () -> service.crypt(Cipher.DECRYPT_MODE,UUID.randomUUID(),settings,encrypted));
        encrypted[12] ^= 1;
        assertThrows(ResponseStatusException.class, () -> service.crypt(Cipher.DECRYPT_MODE,id,settings,encrypted));
        assertThrows(ResponseStatusException.class, () -> new ExportConnections(null,json,"").crypt(Cipher.ENCRYPT_MODE,id,settings,clear));
    }
}
