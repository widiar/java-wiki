package local.dms.service.calendar;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.domain.dto.calendar.PicDirectory;
import local.dms.domain.dto.calendar.PiketEntry;
import local.dms.domain.dto.calendar.PiketImport;
import local.dms.repository.calendar.CalendarRepository;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class PiketServiceTest {
    final CalendarRepository db = mock(CalendarRepository.class);
    final JsonMapper json = new JsonMapper();
    final CalendarService service = new CalendarService(db, json, new CalendarEventService(db));

    @Test
    void performsPartialUpsertAndCountsInsertedUpdatedUnchanged() {
        var existingSame =
                new PiketEntry(
                        LocalDate.parse("2026-12-14"),
                        LocalDate.parse("2026-12-20"),
                        50,
                        "FFZ",
                        "GRS",
                        "RDY");
        var existingOld =
                new PiketEntry(
                        LocalDate.parse("2026-12-21"),
                        LocalDate.parse("2026-12-27"),
                        51,
                        "IGN",
                        "IVE",
                        "RDY");
        var untouched =
                new PiketEntry(
                        LocalDate.parse("2026-11-30"),
                        LocalDate.parse("2026-12-06"),
                        48,
                        "MAW",
                        "IGN",
                        "RDY");
        when(db.piket()).thenReturn(List.of(untouched, existingSame, existingOld));

        var updated =
                new PiketEntry(
                        LocalDate.parse("2026-12-21"),
                        LocalDate.parse("2026-12-27"),
                        51,
                        "grs",
                        "ive",
                        "rdy");
        var inserted =
                new PiketEntry(
                        LocalDate.parse("2026-12-28"),
                        LocalDate.parse("2027-01-03"),
                        52,
                        "maw",
                        "ign",
                        "rdy");

        var result = service.importPiket(new PiketImport(List.of(existingSame, updated, inserted)));
        assertEquals(1, result.inserted());
        assertEquals(1, result.updated());
        assertEquals(1, result.unchanged());
        verify(db)
                .upsertPiket(
                        List.of(
                                new PiketEntry(
                                        updated.start(), updated.end(), 51, "GRS", "IVE", "RDY"),
                                new PiketEntry(
                                        inserted.start(),
                                        inserted.end(),
                                        52,
                                        "MAW",
                                        "IGN",
                                        "RDY")));
    }

    @Test
    void rejectsInvalidRangesEmptyPicsAndDuplicatesBeforeWrite() {
        var valid =
                new PiketEntry(
                        LocalDate.parse("2026-12-21"),
                        LocalDate.parse("2026-12-27"),
                        51,
                        "IGN",
                        "",
                        "");
        var badRange =
                new PiketEntry(
                        LocalDate.parse("2026-12-27"),
                        LocalDate.parse("2026-12-21"),
                        51,
                        "IGN",
                        "",
                        "");
        var emptyPics =
                new PiketEntry(
                        LocalDate.parse("2026-12-21"),
                        LocalDate.parse("2026-12-27"),
                        51,
                        " ",
                        "",
                        null);
        for (var entries : List.of(List.<PiketEntry>of(), List.of(badRange), List.of(emptyPics), List.of(valid, valid))) {
            assertThrows(ResponseStatusException.class, () -> service.importPiket(new PiketImport(entries)));
        }
        verify(db, never()).upsertPiket(any());
    }

    @Test
    void normalizesPicDirectoryAndRejectsDuplicateNormalizedKeys() {
        var input = new LinkedHashMap<String, String>();
        input.put(" ign ", " Ignatius Pratama ");
        input.put("ive", "Iverson Santoso");
        service.savePicNames(new PicDirectory(input));
        verify(db).replacePicNames(Map.of("IGN", "Ignatius Pratama", "IVE", "Iverson Santoso"));

        var dup = new LinkedHashMap<String, String>();
        dup.put("ign", "One");
        dup.put("IGN", "Two");
        assertThrows(ResponseStatusException.class, () -> service.savePicNames(new PicDirectory(dup)));
    }

    @Test
    void returnsPiketAndPicNamesEvenWhenCalendarSettingsUnset() {
        var piket =
                List.of(
                        new PiketEntry(
                                LocalDate.parse("2026-12-21"),
                                LocalDate.parse("2026-12-27"),
                                51,
                                "IGN",
                                "IVE",
                                "RDY"));
        var names = Map.of("IGN", "Ignatius Pratama");
        when(db.piket()).thenReturn(piket);
        when(db.picNames()).thenReturn(names);
        when(db.settings()).thenReturn(List.of());

        var view = service.calendar();
        assertEquals("unset", view.holidayStatus());
        assertEquals(piket, view.piket());
        assertEquals(names, view.picNames());
    }
}
