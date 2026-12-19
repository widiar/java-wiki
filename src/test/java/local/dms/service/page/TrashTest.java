package local.dms.service.page;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.domain.dto.page.PurgeConfirmation;
import local.dms.repository.page.PageRepository;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

class TrashTest {
    final JdbcTemplate db = mock(JdbcTemplate.class);

    @Test
    void cannotDeleteParentOrPurgeWithoutExactTitle() {
        when(db.queryForList(anyString(), eq(Long.class), anyLong())).thenReturn(List.of(1L));
        var trash = new TrashService(new PageRepository(db));
        assertThrows(ResponseStatusException.class, () -> trash.remove(1L));
        assertThrows(
                ResponseStatusException.class,
                () -> trash.purge(1L, new PurgeConfirmation("wrong")));
    }

    @Test
    void restoreMakesThePagePrivateInTheSameWrite() {
        when(db.queryForList(anyString(), eq(Long.class), anyLong())).thenReturn(List.of(1L));
        when(db.update(anyString(), anyLong())).thenReturn(1);
        new TrashService(new PageRepository(db)).restore(9);
        verify(db).update(contains("visibility = 'PRIVATE'"), eq(9L));
    }
}
