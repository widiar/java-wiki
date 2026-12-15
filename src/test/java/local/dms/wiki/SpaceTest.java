package local.dms.wiki;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SpaceTest {
    @Test
    void trimsSpaceNamesAndRejectsBlankInput() {
        var db = mock(JdbcTemplate.class);
        var spaces = new SpaceApi(db);
        assertThrows(ResponseStatusException.class, () -> spaces.create(new SpaceApi.Name("  ")));
        verifyNoInteractions(db);
        when(db.queryForObject(anyString(), eq(Long.class), eq("Tim"))).thenReturn(7L);
        assertEquals(new SpaceApi.Space(7, "Tim"), spaces.create(new SpaceApi.Name(" Tim ")));
    }
}
