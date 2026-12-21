package local.dms.domain.dto.calendar;
import local.dms.domain.entity.CalendarEntry;

import java.util.*;

public record CalendarView(
        List<CalendarEntry> entries,
        String holidayStatus,
        WfhGroups groups,
        List<PiketEntry> piket,
        Map<String, String> picNames) {}
