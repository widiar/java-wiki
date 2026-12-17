package local.dms.calendar;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class ScheduleTest {
    @Test void cleansNamesAndKeepsGroupsSeparate() {
        var json = new tools.jackson.databind.json.JsonMapper();
        var groups = new CalendarApi.Groups(List.of(" A ","","A"), List.of("B"), List.of(), List.of());
        assertEquals(List.of("A"), groups.a());
        assertEquals(List.of("B"), groups.b());
        assertEquals(groups, json.readValue(json.writeValueAsString(groups), CalendarApi.Groups.class));
        assertThrows(ResponseStatusException.class, () -> new CalendarApi.Groups(null,List.of(),List.of(),List.of()));
    }

    @Test void googleEndIsExclusiveAndCancellationsAreIgnored() {
        var page = new tools.jackson.databind.json.JsonMapper().readTree("""
                {"items":[{"summary":"Day off","start":{"date":"2026-12-08"},"end":{"date":"2026-12-09"}},
                          {"status":"cancelled"}]}
                """);
        var entries = GoogleHolidays.parse(page);
        assertEquals(1, entries.size());
        assertEquals(entries.getFirst().start(), entries.getFirst().end());
    }

    @Test void fourGroupConfigurationAndExclusions() {
        var date = LocalDate.of(2026,12,7);
        var anchors = List.of(date, date.plusDays(1), date.plusDays(2), date.plusDays(3));
        var config = new CalendarApi.Settings(date, date.plusDays(4), anchors, false, List.of("Observed"));
        CalendarApi.validate(config);
        var result = CalendarApi.wfh(config, List.of(
            Schedule.Entry.generated(date.plusDays(4),date.plusDays(4),"libur","Observed")));
        assertEquals(5, result.size());
        assertEquals(4, result.stream().map(Schedule.Entry::description).distinct().count());
        assertThrows(ResponseStatusException.class, () -> CalendarApi.validate(
            new CalendarApi.Settings(date,date.plusDays(4),List.of(date),false,List.of())));
    }

    @Test void rejectsReversedDatesAndInvalidImplementationTimes() {
        var date = LocalDate.of(2026, 6, 10);
        CalendarEvents.validate(new Schedule.Entry(null, date, date, "", "", "event", "Meeting"));
        CalendarEvents.validate(new Schedule.Entry(null, date, date, "", "", "support", "Support"));
        assertThrows(ResponseStatusException.class, () -> CalendarEvents.validate(
                new Schedule.Entry(null, date, date, "", "", "unknown", "Test")));
        for (String time : List.of("", "24:00", "12:99", "13:00")) {
            assertThrows(ResponseStatusException.class, () -> CalendarEvents.validate(
                new Schedule.Entry(null, date, date, time, "12:00", "imple", "Release")));
        }
        assertThrows(ResponseStatusException.class, () -> CalendarEvents.validate(
                new Schedule.Entry(null, date, date.minusDays(1), "", "", "event", "Demo")));
    }
    @Test void countsWeekdaysAndOptionallyCountsButNeverDisplaysAHoliday() {
        var monday = LocalDate.of(2026, 12, 7);
        var friday = monday.plusDays(4);
        var starts = List.of(monday);
        var holidays = Set.of(friday);
        var skipped = Schedule.rotation(monday, monday.plusDays(10), starts, holidays, false);
        assertEquals(List.of(monday, monday.plusDays(7)), skipped.stream().map(Schedule.Entry::start).toList());
        var counted = Schedule.rotation(monday, monday.plusDays(10), starts, holidays, true);
        assertEquals(List.of(monday, monday.plusDays(10)), counted.stream().map(Schedule.Entry::start).toList());
    }

    @Test void handlesDecemberRolloverAndFebruarySpecialCase() {
        var result = Schedule.freezes(LocalDate.of(2026,12,1), LocalDate.of(2027,2,28));
        assertEquals(5, result.size());
        assertEquals("Freeze Tanggal Cantik", result.get(0).description());
        assertEquals("Freeze Akhir Bulan", result.get(1).description());
        assertEquals(LocalDate.of(2026,12,19), result.get(1).start());
        assertEquals(LocalDate.of(2027,1,2), result.get(1).end());
        assertEquals(LocalDate.of(2027,2,2), result.get(3).start());
        assertEquals(result.get(3).start(), result.get(3).end());
    }
}
