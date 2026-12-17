package local.dms.util;

import local.dms.domain.entity.CalendarEntry;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

public final class Schedule {

    public static List<CalendarEntry> freezes(LocalDate start, LocalDate end) {
        var result = new ArrayList<CalendarEntry>();
        for (var month = YearMonth.from(start);
                !month.atDay(1).isAfter(end);
                month = month.plusMonths(1)) {
            int m = month.getMonthValue();
            if (m != 1) {
                result.add(
                        CalendarEntry.generated(
                                month.atDay(m == 2 ? 2 : m - 1),
                                month.atDay(m),
                                "freeze",
                                "Freeze Tanggal Cantik"));
            }
            result.add(
                    CalendarEntry.generated(
                            month.atDay(m == 12 ? 19 : 24),
                            month.plusMonths(1).atDay(2),
                            "freeze",
                            "Freeze Akhir Bulan"));
        }
        return result;
    }

    public static List<CalendarEntry> rotation(
            LocalDate start,
            LocalDate end,
            List<LocalDate> anchors,
            Set<LocalDate> holidays,
            boolean countHolidays) {
        var result = new ArrayList<CalendarEntry>();
        for (int i = 0; i < anchors.size(); i++) {
            var anchor = anchors.get(i);
            int counter = 0;
            for (var day = anchor; !day.isAfter(end); day = day.plusDays(1)) {
                boolean holiday = holidays.contains(day);
                if (!day.equals(anchor)) {
                    if (day.getDayOfWeek().getValue() > 5 || (holiday && !countHolidays)) continue;
                    if (++counter < 4) continue;
                    counter = 0;
                }
                if (!holiday && !day.isBefore(start) && day.getDayOfWeek().getValue() <= 5) {
                    result.add(CalendarEntry.generated(day, day, "wfh", "WFH " + (i + 1)));
                }
            }
        }
        return result;
    }
}
