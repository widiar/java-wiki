package local.dms.util.page;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.util.Base64;
import java.util.List;

class InfrastructureTest {
    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);
    private static final String DOC = """
            {"type":"doc","content":[{"type":"callout","content":[{"type":"infrastructure","attrs":{
             "title":"Batch","servers":[
              {"id":"1","env":"DEV","host":"dev-01","port":"22","ip":"","database":"","notes":""},
              {"id":"2","env":"UAT","host":"uat-01","port":"22","ip":"","database":"","notes":""}],
             "accounts":[{"label":"Support","ids":["1","2"],"usernameShared":true,"passwordShared":false,
                "username":{"all":"private-user"},"password":{"1":"private-dev","2":"private-uat"}}]
            }}]}]}
            """;

    @Test
    void preservesExtraFieldsAndAccountsWithoutPasswords() {
        var json = new JsonMapper();
        var data = DOC.replace("\"env\":\"DEV\"", """
                "env":"DEV","customFields":[{"label":"Service","value":"api"},{"label":"Zone","value":"east"}]""")
                .replace("\"password\":{\"1\":\"private-dev\",\"2\":\"private-uat\"}", "\"noPassword\":true,\"password\":{}");
        var doc = json.readTree(data);
        DocumentValidator.validate(doc);
        Infrastructure.transform(doc, 7, KEY, true);
        assertFalse(doc.toString().contains("private-user"));
        var projected = ReaderDocument.project(doc.toString());
        assertFalse(projected.contains("noPassword"));
        assertFalse(ReaderDocument.project(data).contains("noPassword"));
        assertTrue(projected.contains("api"));
        assertTrue(projected.contains("east"));
        assertFalse(projected.contains("private-user"));
        Infrastructure.transform(doc, 7, KEY, false);
        assertEquals(json.readTree(data), doc);
        for (var invalid : List.of(data.replace("api", " "), data.replace("\"password\":{}", "\"password\":{\"1\":\"old\"}"),
                data.replace("\"noPassword\":true", "\"noPassword\":\"true\""))) {
            assertThrows(ResponseStatusException.class, () -> DocumentValidator.validate(json.readTree(invalid)));
        }
    }

    @Test
    void encryptsBeforeStorageAndShowsOnlyMetadataToReaders() {
        var doc = new JsonMapper().readTree(DOC);
        DocumentValidator.validate(doc);
        var original = doc.deepCopy();
        Infrastructure.transform(doc, 7, KEY, true);
        assertFalse(doc.toString().contains("private-"));
        assertTrue(doc.toString().contains("encrypted"));
        for (var input : new String[]{DOC, doc.toString()}) {
            var projected = ReaderDocument.project(input);
            assertTrue(projected.contains("Support"));
            assertTrue(projected.contains("uat-01"));
            assertFalse(projected.contains("private-"));
            assertFalse(projected.contains("encrypted"));
        }
        assertThrows(ResponseStatusException.class, () -> Infrastructure.transform(doc, 8, KEY, false));
        Infrastructure.transform(doc, 7, KEY, false);
        assertEquals(original, doc);
    }

    @Test
    void acceptsCardsWithoutDatabaseAndOmitsLegacyDatabaseFromPublicData() {
        var json = new JsonMapper();
        var doc = json.readTree(DOC.replace("\"database\":\"\",", ""));
        DocumentValidator.validate(doc);
        Infrastructure.transform(doc, 7, KEY, true);
        Infrastructure.transform(doc, 7, KEY, false);
        assertFalse(doc.toString().contains("database"));
        assertFalse(ReaderDocument.project(DOC).contains("database"));
    }

    @Test
    void preservesBlockIconAndDnsForReaders() {
        var json = new JsonMapper();
        var data = DOC.replace("\"title\":", "\"icon\":\"Messaging\",\"title\":")
                .replace("\"env\":\"DEV\"", "\"dns\":\"batch.example.org\",\"env\":\"DEV\"");
        var doc = json.readTree(data);
        DocumentValidator.validate(doc);
        Infrastructure.transform(doc, 7, KEY, true);
        var projected = ReaderDocument.project(doc.toString());
        assertTrue(projected.contains("Messaging"));
        assertTrue(projected.contains("batch.example.org"));
        assertThrows(ResponseStatusException.class, () ->
                DocumentValidator.validate(json.readTree(data.replace("Messaging", "unknown"))));
    }

    @Test
    void preservesSshPreferenceAndServerStatus() {
        var json = new JsonMapper();
        var data = DOC.replace("\"title\":", "\"showSsh\":false,\"title\":")
                .replace("\"env\":\"DEV\"", "\"active\":true,\"env\":\"DEV\"");
        var doc = json.readTree(data);
        DocumentValidator.validate(doc);
        Infrastructure.transform(doc, 7, KEY, true);
        var projected = ReaderDocument.project(doc.toString());
        assertTrue(projected.contains("\"active\":true"));
        assertTrue(projected.contains("\"showSsh\":false"));
        Infrastructure.transform(doc, 7, KEY, false);
        assertEquals(json.readTree(data), doc);
    }

    @Test
    void rejectsMissingKeysUnassignedServersAndMissingFields() {
        var json = new JsonMapper();
        assertThrows(ResponseStatusException.class, () -> Infrastructure.transform(json.readTree(DOC), 7, "", true));
        for (String invalid : new String[]{DOC.replace("\"1\",\"2\"", "\"1\",\"3\""),
                DOC.replace("private-dev", ""), DOC.replace("22", "70000")}) {
            assertThrows(ResponseStatusException.class, () -> DocumentValidator.validate(json.readTree(invalid)));
        }
    }
}
