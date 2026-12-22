package local.dms.service.calendar;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import local.dms.domain.dto.calendar.EventStatus;
import local.dms.domain.dto.calendar.WorkDetail;
import local.dms.domain.entity.CalendarEntry;
import local.dms.repository.calendar.CalendarRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

class EventStatusTest {
    final CalendarRepository db = mock(CalendarRepository.class);
    final CalendarEventService service = new CalendarEventService(db);
    final LocalDate day = LocalDate.of(2026, 12, 22);
    final LocalDate next = day.plusDays(7);

    @BeforeEach
    void events() {
        var overnight = List.of(new WorkDetail("23:00", "02:00", "Deploy"));
        when(db.events())
                .thenReturn(
                        List.of(
                                new CalendarEntry(
                                        1L, day, day.plusDays(1), "", "", "imple", "Release", overnight),
                                new CalendarEntry(2L, day, day, "", "", "event", "Meeting")));
        when(db.updateEventStatus(anyLong(), any(), any(), any(), any(), any())).thenReturn(1);
    }

    @Test
    void reschedMovesTheEventWhileOtherStatusesKeepItsDates() {
        service.changeStatus(1, new EventStatus("resched", " Vendor ", next, next.plusDays(1)));
        verify(db).updateEventStatus(1, next, next.plusDays(1), "resched", "Vendor", day);
        service.changeStatus(1, new EventStatus("tbd", null, next, next));
        verify(db).updateEventStatus(1, day, day.plusDays(1), "tbd", "", null);
    }

    @Test
    void rejectsUnknownStatusOtherTagsMissingEventsAndDatesThatDoNotFit() {
        rejects(1, new EventStatus("paused", "", null, null), 400);
        rejects(1, new EventStatus("resched", "", null, null), 400);
        rejects(1, new EventStatus("resched", "", next, day), 400);
        rejects(1, new EventStatus("resched", "", next, next), 400);
        rejects(2, new EventStatus("done", "", null, null), 400);
        rejects(3, new EventStatus("done", "", null, null), 404);
        verify(db, never()).updateEventStatus(anyLong(), any(), any(), any(), any(), any());
    }

    private void rejects(long id, EventStatus status, int code) {
        var error =
                assertThrows(
                        ResponseStatusException.class, () -> service.changeStatus(id, status));
        assertEquals(code, error.getStatusCode().value());
    }
}
