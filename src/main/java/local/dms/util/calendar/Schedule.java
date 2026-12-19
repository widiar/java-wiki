package local.dms.util.calendar;

import local.dms.domain.entity.CalendarEntry;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/** Pure date rules that generate calendar entries; no database access. */
public final class Schedule {

    /**
     * Change-freeze periods for every month that starts within {@code start..end}:
     *
     * <ul>
     *   <li>"Tanggal Cantik": the day before day == month up to that day (e.g. 2-3 March for 3/3).
     *       February is only the 2nd; January has none.
     *   <li>"Akhir Bulan": the 24th (19th in December) up to the 2nd of the next month.
     * </ul>
     */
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

    /**
     * WFH days for each group. Group {@code i} works from home on its anchor date and then on every
     * 4th working day after it. Weekends never count; holidays count only when {@code countHolidays}
     * is true. A WFH day that falls on a holiday or before {@code start} is not emitted.
     */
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
