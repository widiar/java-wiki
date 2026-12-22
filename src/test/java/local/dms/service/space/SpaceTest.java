package local.dms.service.space;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.domain.dto.page.SidebarIcon;
import local.dms.domain.dto.space.CreateSpace;
import local.dms.domain.entity.Space;
import local.dms.repository.page.PageRepository;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;


class SpaceTest {
    @Test
    void deletesAnEmptySpaceDirectlyWithoutDeletingAnyPages() {
        var db = mock(PageRepository.class);
        when(db.lockSpace(2)).thenReturn(List.of(2L));
        assertTrue(new SpaceService(db).delete(2).permanent());
        var order = inOrder(db);
        order.verify(db).lockSpace(2);
        order.verify(db).spaceHasPages(2);
        order.verify(db).deleteEmptySpace(2);
        verify(db, never()).purgeSpacePages(anyLong());
        verify(db, never()).trashSpace(anyLong());
    }

    @Test
    void onlyPurgesAfterLockingTheNamedSpaceInTrash() {
        var db = mock(PageRepository.class);
        var service = new SpaceService(db);
        when(db.lockTrashedSpace(2, "Docs")).thenReturn(true);
        assertThrows(ResponseStatusException.class, () -> service.purge(2, "docs"));
        assertThrows(ResponseStatusException.class, () -> service.purge(1, "Docs"));
        verify(db, never()).purgeSpacePages(anyLong());
        verify(db, never()).deleteEmptySpace(anyLong());
        service.purge(2, "Docs");
        var order = inOrder(db);
        order.verify(db).lockTrashedSpace(2, "Docs");
        order.verify(db).purgeSpacePages(2);
        order.verify(db).deleteEmptySpace(2);
    }

    @Test
    void movesTheWholeSpaceUnderLockAndRestoresIt() {
        var db = mock(PageRepository.class);
        var service = new SpaceService(db);
        when(db.lockSpace(1)).thenReturn(List.of(1L));
        when(db.spaceHasPages(1)).thenReturn(true);
        when(db.restoreSpace(1)).thenReturn(true);
        assertFalse(service.delete(1).permanent());
        verify(db, never()).deleteEmptySpace(1);
        var order = inOrder(db);
        order.verify(db).lockSpace(1);
        order.verify(db).spaceHasPages(1);
        order.verify(db).trashSpace(1);
        service.restore(1);
        verify(db).restoreSpace(1);
        assertThrows(ResponseStatusException.class, () -> service.delete(3));
        assertThrows(ResponseStatusException.class, () -> service.restore(3));
        verify(db, never()).trashSpace(3);
    }

    @Test
    void renamesOnlyTheSelectedSpaceAndReportsConflicts() {
        var db = mock(PageRepository.class);
        var service = new SpaceService(db);
        var renamed = new Space(7, "Roadmap", "roadmap-2", "🚀");
        when(db.lockSpace(7)).thenReturn(List.of(7L));
        when(db.spaceSlugs("roadmap", 7L)).thenReturn(List.of("roadmap"));
        doThrow(new org.springframework.dao.DuplicateKeyException("name"))
                .when(db).renameSpace(7, "Taken", "taken");
        when(db.renameSpace(7, "Roadmap", "roadmap-2")).thenReturn("🚀");
        assertEquals(renamed, service.rename(7, new CreateSpace(" Roadmap ")));
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> service.rename(7, new CreateSpace(" "))).getStatusCode().value());
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> service.rename(7, new CreateSpace("Taken"))).getStatusCode().value());
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> service.rename(8, new CreateSpace("Missing"))).getStatusCode().value());
    }

    @Test
    void setsAndClearsTheSidebarIcon() {
        var db = mock(PageRepository.class);
        var service = new SpaceService(db);
        when(db.spaceIcon(7, "🚀")).thenReturn(1);
        when(db.spaceIcon(7, null)).thenReturn(1);
        service.icon(7, new SidebarIcon("🚀"));
        service.icon(7, new SidebarIcon(null));
        assertThrows(ResponseStatusException.class, () -> service.icon(8, new SidebarIcon("🚀")));
        for (String invalid : new String[] {"", " ", "x".repeat(33)}) {
            assertThrows(ResponseStatusException.class, () -> new SidebarIcon(invalid));
        }
    }

    @Test
    void trimsSpaceNamesAndRejectsBlankInput() {
        var db = mock(JdbcTemplate.class);
        var spaces = new SpaceService(new PageRepository(db));
        assertThrows(ResponseStatusException.class, () -> spaces.create(new CreateSpace("  ")));
        verifyNoInteractions(db);
        when(db.queryForList(anyString(), eq(String.class), eq("tim"), eq("tim-%"), isNull()))
                .thenReturn(List.of("tim"));
        when(db.queryForObject(anyString(), eq(Long.class), eq("Tim"), eq("tim-2"))).thenReturn(7L);
        assertEquals(new Space(7, "Tim", "tim-2", null), spaces.create(new CreateSpace(" Tim ")));
    }
}
