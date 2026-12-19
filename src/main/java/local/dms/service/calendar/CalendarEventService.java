package local.dms.service.calendar;

import local.dms.domain.entity.CalendarEntry;
import local.dms.repository.calendar.CalendarRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

/** CRUD for calendar events that people enter by hand (deployments, freezes, support, ...). */
@org.springframework.stereotype.Service
public record CalendarEventService(CalendarRepository db) {
    private static final Set<String> TAGS = Set.of("imple", "freeze", "event", "major", "support");

    /** Throws 400 when {@code valid} is false; shared by the calendar validators. */
    static void require(boolean valid) {
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }

    /**
     * Checks an event before it is stored: a date range in years 1..9999, a known tag, a description,
     * and times that are empty or {@code HH:mm}. An "imple" event needs a start time; an end time
     * needs a start time and, on a single-day event, must not be before it.
     */
    static void validate(CalendarEntry entry) {
        require(
                entry.start() != null
                        && entry.end() != null
                        && !entry.end().isBefore(entry.start()));
        require(entry.start().getYear() > 0 && entry.end().getYear() <= 9999);
        require(entry.tag() != null && TAGS.contains(entry.tag()));
        require(entry.description() != null && !entry.description().isBlank());
        for (String time : new String[] {entry.startTime(), entry.endTime()}) {
            require(
                    time != null
                            && (time.isEmpty() || time.matches("([01][0-9]|2[0-3]):[0-5][0-9]")));
        }
        require(!entry.tag().equals("imple") || !entry.startTime().isEmpty());
        require(
                entry.endTime().isEmpty()
                        || (!entry.startTime().isEmpty()
                                && (!entry.start().equals(entry.end())
                                        || entry.endTime().compareTo(entry.startTime()) >= 0)));
    }

    public List<CalendarEntry> events() {
        return db.events();
    }

    public long create(CalendarEntry entry) {
        validate(entry);
        return db.insertEvent(entry);
    }

    public void update(long id, CalendarEntry entry) {
        validate(entry);
        changed(db.updateEvent(id, entry));
    }

    public void delete(long id) {
        changed(db.deleteEvent(id));
    }

    /** Maps "no row touched" to 404. */
    private void changed(int count) {
        if (count != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
