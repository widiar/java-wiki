package local.dms.storage;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StorageFailureTest {
    private final JdbcTemplate db = mock(JdbcTemplate.class);

    @Test
    void readFailureIsNotAFalseSuccessOrAnEmptyImage() {
        var store = new ImageStore(db);
        var id = UUID.randomUUID();
        when(db.queryForMap(anyString(), eq(id))).thenThrow(new EmptyResultDataAccessException(1))
                .thenThrow(new DataAccessResourceFailureException("offline"));
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> store.read(id, false)).getStatusCode().value());
        assertThrows(DataAccessResourceFailureException.class, () -> store.read(id, false));
    }
    @Test
    void noFilesystemWorkerOrDirectoryIsRequired() throws Exception {
        var resource = new org.springframework.core.io.ClassPathResource("application-local.yaml");
        assertFalse(resource.getContentAsString(java.nio.charset.StandardCharsets.UTF_8).contains("dms.images"));
        assertThrows(ClassNotFoundException.class, () -> Class.forName("local.dms.storage.ImageCleanup"));
    }
}
