package local.dms.service.calendar;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.domain.dto.calendar.HolidayImport.Holiday;
import local.dms.domain.dto.calendar.HolidayImport;
import local.dms.repository.calendar.CalendarRepository;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.*;

class HolidayImportTest {
    final CalendarRepository db = mock(CalendarRepository.class);
    final JsonMapper json = new JsonMapper();
    final CalendarService service = new CalendarService(db, json, new CalendarEventService(db));
    final Holiday day = new Holiday(LocalDate.parse("2027-01-01"), "New Year");

    @Test
    void replacesOnlyImportedYearsAndUsesDatabaseForWfh() {
        service.importHolidays(new HolidayImport(1, 2027, 2027, List.of(day)));
        String data = json.writeValueAsString(List.of(day));
        verify(db).replaceHolidays(Map.of(2027, data));
        verifyNoMoreInteractions(db);
        when(db.settings()).thenReturn(List.of("""
                {"start":"2027-01-01","end":"2027-01-08","anchors":["2027-01-04","2027-01-05","2027-01-06","2027-01-07"],"countHolidays":false,"exclude":[]}
                """));
        assertEquals("unavailable", service.calendar().holidayStatus());
        when(db.holidays(2027, 2027)).thenReturn(List.of(data));
        var view = service.calendar();
        assertEquals("ready", view.holidayStatus());
        assertTrue(view.entries().stream().anyMatch(e -> e.description().equals("New Year")));
        assertTrue(view.entries().stream().anyMatch(e -> e.tag().equals("wfh")));
    }

    @Test
    void rejectsMissingYearsDuplicatesAndOutOfRangeDatesBeforeAnyWrite() {
        for (var input : List.of(new HolidayImport(1, 2026, 2027, List.of(day)),
                new HolidayImport(1, 2027, 2027, List.of(day, day)),
                new HolidayImport(1, 2026, 2026, List.of(day)))) {
            assertThrows(ResponseStatusException.class, () -> service.importHolidays(input));
        }
        verifyNoInteractions(db);
    }
}
