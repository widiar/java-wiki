package local.dms.wiki;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PublicTreeTest {
    @Test
    void promotesDescendantsWithoutExposingPrivatePagesOrEmptySpaces() {
        var rows = PublicTree.project(List.of(
                new PublicTree.Row(1, 7, "Team", null, "Top", true),
                new PublicTree.Row(2, 7, "Team", 1L, "Hidden", false),
                new PublicTree.Row(3, 7, "Team", 2L, "Hidden", false),
                new PublicTree.Row(4, 7, "Team", 3L, "Visible", true),
                new PublicTree.Row(5, 8, "Hidden", null, "Hidden", false),
                new PublicTree.Row(6, 9, "Other", null, "Hidden", false),
                new PublicTree.Row(7, 9, "Other", 6L, "Child", true)));
        assertEquals(3, rows.size());
        assertEquals(1L, rows.get(1).parent());
        assertNull(rows.get(2).parent());
        assertFalse(rows.toString().contains("Hidden"));
    }
}
