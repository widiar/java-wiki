package local.dms.domain.dto;

import java.time.LocalDate;
import java.util.*;

public record CalendarSettings(
        LocalDate start,
        LocalDate end,
        List<LocalDate> anchors,
        boolean countHolidays,
        List<String> exclude) {}
