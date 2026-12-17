package local.dms.service;

import local.dms.domain.entity.CalendarEntry;
import local.dms.repository.CalendarRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@org.springframework.stereotype.Service
public record CalendarEventService(CalendarRepository db) {
    private static final Set<String> TAGS = Set.of("imple", "freeze", "event", "major", "support");

    static void require(boolean valid) {
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }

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

    private void changed(int count) {
        if (count != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
