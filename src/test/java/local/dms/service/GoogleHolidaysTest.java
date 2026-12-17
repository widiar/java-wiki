package local.dms.service;

import static org.junit.jupiter.api.Assertions.*;

import local.dms.domain.dto.CalendarSettings;
import local.dms.domain.entity.CalendarEntry;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

class GoogleHolidaysTest {
    private final LocalDate start = LocalDate.of(2026, 12, 7);
    private final List<LocalDate> anchors =
            List.of(start, start.plusDays(1), start.plusDays(2), start.plusDays(3));
    private final CalendarSettings period =
            new CalendarSettings(start, start.plusDays(7), anchors, false, List.of());
    private final CalendarEntry holiday =
            CalendarEntry.generated(start, start.plusDays(1), "libur", "Holiday");

    @Test
    void refreshFailureReusesOnlyMatchingDatesAndBacksOff() {
        var source =
                new GoogleHolidays("synthetic", new JsonMapper()) {
                    Instant time = Instant.EPOCH;
                    int calls;

                    @Override
                    Instant now() {
                        return time;
                    }

                    @Override
                    List<CalendarEntry> fetch(CalendarSettings config) {
                        if (++calls > 1) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
                        return List.of(holiday);
                    }
                };
        assertEquals("ready", source.holidays(period).status());
        assertEquals(List.of(holiday), source.holidays(period).entries());
        assertEquals(1, source.calls);
        source.time = source.time.plusSeconds(3601);
        assertEquals("stale", source.holidays(period).status());
        assertEquals(List.of(holiday), source.holidays(period).entries());
        assertEquals(2, source.calls);
        var extended = new CalendarSettings(start, start.plusDays(15), anchors, false, List.of());
        assertEquals("unavailable", source.holidays(extended).status());
        assertTrue(source.holidays(extended).entries().isEmpty());
        assertEquals(3, source.calls);
    }

    @Test
    void missingKeyDoesNotReportAnEmptyHolidayCalendarAsValid() {
        var source = new GoogleHolidays("", new JsonMapper());
        assertEquals("unavailable", source.holidays(period).status());
    }

    @Test
    void excludingOneDateOfAMultiDayHolidayRestoresOnlyThatDay() {
        var config =
                new CalendarSettings(
                        start, period.end(), anchors, false, List.of(start.toString()));
        var entries = CalendarService.wfh(config, List.of(holiday));
        assertTrue(
                entries.stream().anyMatch(e -> e.tag().equals("wfh") && e.start().equals(start)));
        assertFalse(
                entries.stream()
                        .anyMatch(
                                e -> e.tag().equals("wfh") && e.start().equals(start.plusDays(1))));
        assertEquals(
                List.of(start.plusDays(1)),
                entries.stream()
                        .filter(e -> e.tag().equals("libur"))
                        .map(CalendarEntry::start)
                        .toList());
    }
}
