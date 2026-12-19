package local.dms.domain.dto.calendar;

import java.util.*;

public record WfhGroups(List<String> a, List<String> b, List<String> c, List<String> d) {
    public WfhGroups {
        a = clean(a);
        b = clean(b);
        c = clean(c);
        d = clean(d);
    }

    private static List<String> clean(List<String> names) {
        if (names == null || names.stream().anyMatch(Objects::isNull))
            throw new IllegalArgumentException("Invalid group");
        return names.stream().map(String::strip).filter(n -> !n.isBlank()).distinct().toList();
    }
}
