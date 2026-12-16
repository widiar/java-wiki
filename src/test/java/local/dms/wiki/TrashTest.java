package local.dms.wiki;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TrashTest {
    final JdbcTemplate db = mock(JdbcTemplate.class);

    @Test
    void cannotDeleteParentOrPurgeWithoutExactTitle() {
        when(db.queryForList(anyString(), eq(Long.class), anyLong())).thenReturn(List.of(1L));
        var trash = new TrashApi(db);
        assertThrows(ResponseStatusException.class, () -> trash.remove(1L));
        assertThrows(ResponseStatusException.class, () -> trash.purge(1L, new TrashApi.Confirmation("wrong")));
    }
    @Test
    void restoreMakesThePagePrivateInTheSameWrite() {
        when(db.queryForList(anyString(), eq(Long.class), anyLong())).thenReturn(List.of(1L));
        when(db.update(anyString(), anyLong())).thenReturn(1);
        new TrashApi(db).restore(9);
        verify(db).update(contains("visibility = 'PRIVATE'"), eq(9L));
    }
}
