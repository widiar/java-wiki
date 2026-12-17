package local.dms.domain.entity;

import java.time.LocalDate;
import java.util.*;

public record CalendarEntry(
        Long id,
        LocalDate start,
        LocalDate end,
        String startTime,
        String endTime,
        String tag,
        String description) {
    public static CalendarEntry generated(
            LocalDate start, LocalDate end, String tag, String title) {
        return new CalendarEntry(null, start, end, "", "", tag, title);
    }
}
