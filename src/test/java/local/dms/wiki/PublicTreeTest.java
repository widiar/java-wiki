package local.dms.wiki;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PublicTreeTest {
    @Test
    void promotesDescendantsWithoutExposingPrivatePagesOrEmptySpaces() {
        var rows = PublicTree.project(List.of(
                new PublicTree.Row(1, 7, "Team", null, "Top", true, "top", "team"),
                new PublicTree.Row(2, 7, "Team", 1L, "Hidden", false, "hidden", "team"),
                new PublicTree.Row(3, 7, "Team", 2L, "Hidden", false, "hidden", "team"),
                new PublicTree.Row(4, 7, "Team", 3L, "Visible", true, "visible", "team"),
                new PublicTree.Row(5, 8, "Hidden", null, "Hidden", false, "hidden", "hidden"),
                new PublicTree.Row(6, 9, "Other", null, "Hidden", false, "hidden", "other"),
                new PublicTree.Row(7, 9, "Other", 6L, "Child", true, "child", "other")));
        assertEquals(3, rows.size());
        assertEquals(1L, rows.get(1).parent());
        assertNull(rows.get(2).parent());
        assertFalse(rows.toString().toLowerCase().contains("hidden"));
        assertEquals("visible", rows.get(1).slug());
        assertEquals("team", rows.get(1).spaceSlug());
    }
}
