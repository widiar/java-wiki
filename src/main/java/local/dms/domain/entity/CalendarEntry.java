package local.dms.domain.entity;

import local.dms.domain.dto.calendar.WorkDetail;

import java.time.LocalDate;
import java.util.*;

public record CalendarEntry(
        Long id,
        LocalDate start,
        LocalDate end,
        String startTime,
        String endTime,
        String tag,
        String description,
        List<WorkDetail> workDetails) {
    public CalendarEntry {
        workDetails = workDetails == null ? List.of() : List.copyOf(workDetails);
    }

    public CalendarEntry(
            Long id,
            LocalDate start,
            LocalDate end,
            String startTime,
            String endTime,
            String tag,
            String description) {
        this(id, start, end, startTime, endTime, tag, description, List.of());
    }

    public static CalendarEntry generated(
            LocalDate start, LocalDate end, String tag, String title) {
        return new CalendarEntry(null, start, end, "", "", tag, title, List.of());
    }
}
