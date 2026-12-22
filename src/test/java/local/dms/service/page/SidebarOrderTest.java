package local.dms.service.page;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.domain.dto.page.MovePage;
import local.dms.domain.entity.Space;
import local.dms.repository.page.PageRepository.BranchPage;
import local.dms.repository.page.PageRepository;
import local.dms.service.space.SpaceService;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

class SidebarOrderTest {
    private final PageRepository db = mock(PageRepository.class);
    private final PageService pages = new PageService(db, null);

    @Test
    void movesTheBranchWithRedirectsAndUniqueDestinationSlugs() {
        when(db.pageSpace(7)).thenReturn(List.of(2L));
        when(db.lockSpace(1)).thenReturn(List.of(1L));
        when(db.lockSpace(2)).thenReturn(List.of(2L));
        when(db.branch(2, 7)).thenReturn(List.of(
                new BranchPage(7, "Guide", "guide"), new BranchPage(9, "FAQ", "faq")));
        when(db.pageSlugs(1, "guide", 7L)).thenReturn(List.of("guide"));
        when(db.siblings(1, null)).thenReturn(List.of(3L, 4L));
        when(db.reparent(7, 1, null)).thenReturn(1);
        pages.move(7, new MovePage(null, 1L, 4L));
        var order = inOrder(db);
        order.verify(db).lockSpace(1);
        order.verify(db).lockSpace(2);
        order.verify(db).redirect(2, "guide", 7);
        order.verify(db).transfer(7, 1, "guide-2");
        order.verify(db).redirect(2, "faq", 9);
        order.verify(db).transfer(9, 1, "faq");
        order.verify(db).orderPages(List.of(3L, 7L, 4L));
    }

    @Test
    void rejectsCyclesAndMissingAnchorsBeforeWriting() {
        when(db.pageSpace(7)).thenReturn(List.of(2L));
        when(db.lockSpace(2)).thenReturn(List.of(2L));
        when(db.parent(2, 9L)).thenReturn(List.of(9L));
        when(db.isAncestor(7, 9L)).thenReturn(true);
        assertThrows(ResponseStatusException.class, () -> pages.move(7, new MovePage(9L)));
        assertThrows(ResponseStatusException.class, () -> pages.move(7, new MovePage(null, 2L, 5L)));
        verify(db, never()).reparent(anyLong(), anyLong(), any());
    }

    @Test
    void placesSpacesBeforeAnotherSpaceOrAtTheEnd() {
        var service = new SpaceService(db);
        when(db.spaces(false)).thenReturn(List.of(new Space(1, "A", "a", null), new Space(2, "B", "b", null)));
        service.move(2, 1L);
        service.move(1, null);
        verify(db, times(2)).orderSpaces(List.of(2L, 1L));
        assertThrows(ResponseStatusException.class, () -> service.move(1, 3L));
    }
}
