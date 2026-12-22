package local.dms.util.page;

import static org.junit.jupiter.api.Assertions.*;

import local.dms.domain.entity.PageTreeRow;

import org.junit.jupiter.api.Test;

import java.util.List;

class PublicTreeTest {
    @Test
    void promotedPagesKeepTheHiddenParentsPosition() {
        var rows = PublicTree.project(List.of(
                new PageTreeRow(1, 7, "Team", null, "Hidden", false, "hidden", "team", null, null),
                new PageTreeRow(2, 7, "Team", null, "After", true, "after", "team", null, null),
                new PageTreeRow(3, 7, "Team", 1L, "First", true, "first", "team", null, null)));
        assertEquals("First", rows.get(0).title());
        assertNull(rows.get(0).parent());
        assertEquals("After", rows.get(1).title());
    }

    @Test
    void promotesDescendantsWithoutExposingPrivatePagesOrEmptySpaces() {
        var rows =
                PublicTree.project(
                        List.of(
                                new PageTreeRow(1, 7, "Team", null, "Top", true, "top", "team", null, null),
                                new PageTreeRow(
                                        2, 7, "Team", 1L, "Hidden", false, "hidden", "team", null, null),
                                new PageTreeRow(
                                        3, 7, "Team", 2L, "Hidden", false, "hidden", "team", null, null),
                                new PageTreeRow(
                                        4, 7, "Team", 3L, "Visible", true, "visible", "team", null, null),
                                new PageTreeRow(
                                        5, 8, "Hidden", null, "Hidden", false, "hidden", "hidden", null, null),
                                new PageTreeRow(
                                        6, 9, "Other", null, "Hidden", false, "hidden", "other", null, null),
                                new PageTreeRow(
                                        7, 9, "Other", 6L, "Child", true, "child", "other", null, null)));
        assertEquals(3, rows.size());
        assertEquals(1L, rows.get(1).parent());
        assertNull(rows.get(2).parent());
        assertFalse(rows.toString().toLowerCase().contains("hidden"));
        assertEquals("visible", rows.get(1).slug());
        assertEquals("team", rows.get(1).spaceSlug());
    }
}
