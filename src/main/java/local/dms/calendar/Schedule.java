package local.dms.calendar;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

final class Schedule {
    record Entry(Long id, LocalDate start, LocalDate end, String startTime, String endTime,
                 String tag, String description) {
        static Entry generated(LocalDate start, LocalDate end, String tag, String title) {
            return new Entry(null, start, end, "", "", tag, title);
        }
    }

    static List<Entry> freezes(LocalDate start, LocalDate end) {
        var result = new ArrayList<Entry>();
        for (var month = YearMonth.from(start); !month.atDay(1).isAfter(end); month = month.plusMonths(1)) {
            int m = month.getMonthValue();
            if (m != 1) {
                result.add(Entry.generated(month.atDay(m == 2 ? 2 : m - 1), month.atDay(m),
                        "freeze", "Freeze Tanggal Cantik"));
            }
            result.add(Entry.generated(month.atDay(m == 12 ? 19 : 24), month.plusMonths(1).atDay(2),
                    "freeze", "Freeze Akhir Bulan"));
        }
        return result;
    }

    static List<Entry> rotation(LocalDate start, LocalDate end, List<LocalDate> anchors,
                                Set<LocalDate> holidays, boolean countHolidays) {
        var result = new ArrayList<Entry>();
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
                    result.add(Entry.generated(day, day, "wfh", "WFH " + (i + 1)));
                }
            }
        }
        return result;
    }
}
