package local.dms.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.domain.dto.CreateSpace;
import local.dms.domain.entity.Space;
import local.dms.repository.PageRepository;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

class SpaceTest {
    @Test
    void trimsSpaceNamesAndRejectsBlankInput() {
        var db = mock(JdbcTemplate.class);
        var spaces = new SpaceService(new PageRepository(db));
        assertThrows(ResponseStatusException.class, () -> spaces.create(new CreateSpace("  ")));
        verifyNoInteractions(db);
        when(db.queryForList(anyString(), eq(String.class), eq("tim"), eq("tim-%")))
                .thenReturn(List.of("tim"));
        when(db.queryForObject(anyString(), eq(Long.class), eq("Tim"), eq("tim-2"))).thenReturn(7L);
        assertEquals(new Space(7, "Tim", "tim-2"), spaces.create(new CreateSpace(" Tim ")));
    }
}
