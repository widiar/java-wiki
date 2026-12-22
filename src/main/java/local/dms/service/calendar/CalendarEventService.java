package local.dms.service.calendar;

import local.dms.domain.dto.calendar.EventStatus;
import local.dms.domain.dto.calendar.WorkDetail;
import local.dms.domain.entity.CalendarEntry;
import local.dms.repository.calendar.CalendarRepository;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** CRUD for calendar events that people enter by hand (deployments, freezes, support, ...). */
@org.springframework.stereotype.Service
public record CalendarEventService(CalendarRepository db) {
    private static final Set<String> TAGS = Set.of("imple", "freeze", "event", "major", "support");
    private static final Set<String> WORK_DETAIL_TAGS = Set.of("support", "imple");
    private static final Set<String> STATUSES = Set.of("", "done", "canceled", "resched", "tbd");
    private static final String TIME_REGEX = "([01][0-9]|2[0-3]):[0-5][0-9]";

    /** Throws 400 when {@code valid} is false; shared by the calendar validators. */
    static void require(boolean valid) {
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }

    /**
     * Checks an event before it is stored: a date range in years 1..9999, a known tag, and a
     * non-blank description. "support" and "imple" require 1..100 work details with valid {@code
     * HH:mm} start/end times and descriptions; other tags use optional top-level start/end times.
     */
    static void validate(CalendarEntry entry) {
        require(
                entry != null
                        && entry.start() != null
                        && entry.end() != null
                        && !entry.end().isBefore(entry.start()));
        require(entry.start().getYear() > 0 && entry.end().getYear() <= 9999);
        require(entry.tag() != null && TAGS.contains(entry.tag()));
        require(
                entry.description() != null
                        && !entry.description().isBlank()
                        && entry.description().indexOf(0) < 0);
        if (WORK_DETAIL_TAGS.contains(entry.tag())) {
            require(
                    entry.workDetails() != null
                            && !entry.workDetails().isEmpty()
                            && entry.workDetails().size() <= 100);
            boolean singleDay = entry.start().equals(entry.end());
            for (WorkDetail item : entry.workDetails()) {
                require(item != null);
                require(item.startTime() != null && item.startTime().matches(TIME_REGEX));
                require(item.endTime() != null && item.endTime().matches(TIME_REGEX));
                require(!singleDay || item.endTime().compareTo(item.startTime()) >= 0);
                require(
                        item.description() != null
                                && !item.description().isBlank()
                                && item.description().length() <= 5000
                                && item.description().indexOf(0) < 0);
            }
            return;
        }
        for (String time : new String[] {entry.startTime(), entry.endTime()}) {
            require(time != null && (time.isEmpty() || time.matches(TIME_REGEX)));
        }
        require(
                entry.endTime().isEmpty()
                        || (!entry.startTime().isEmpty()
                                && (!entry.start().equals(entry.end())
                                        || entry.endTime().compareTo(entry.startTime()) >= 0)));
    }

    private static CalendarEntry normalize(CalendarEntry entry) {
        validate(entry);
        if (WORK_DETAIL_TAGS.contains(entry.tag())) {
            var details =
                    entry.workDetails().stream()
                            .map(
                                    item ->
                                            new WorkDetail(
                                                    item.startTime(),
                                                    item.endTime(),
                                                    item.description().strip()))
                            .toList();
            return new CalendarEntry(
                    entry.id(),
                    entry.start(),
                    entry.end(),
                    "",
                    "",
                    entry.tag(),
                    entry.description().strip(),
                    details);
        }
        return new CalendarEntry(
                entry.id(),
                entry.start(),
                entry.end(),
                entry.startTime(),
                entry.endTime(),
                entry.tag(),
                entry.description().strip(),
                List.of());
    }

    public List<CalendarEntry> events() {
        return db.events();
    }

    public long create(CalendarEntry entry) {
        return db.insertEvent(normalize(entry));
    }

    public void update(long id, CalendarEntry entry) {
        changed(db.updateEvent(id, normalize(entry), WORK_DETAIL_TAGS.contains(entry.tag())));
    }

    /**
     * Sets the status of a "support" or "imple" event. "resched" moves the event to the new dates
     * and remembers the date it came from; every other status keeps the dates.
     */
    public void changeStatus(long id, EventStatus input) {
        require(input != null && input.status() != null && STATUSES.contains(input.status()));
        String note = input.note() == null ? "" : input.note().strip();
        require(note.length() <= 1000 && note.indexOf(0) < 0);
        var event =
                db.events().stream()
                        .filter(e -> e.id() == id)
                        .findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        require(WORK_DETAIL_TAGS.contains(event.tag()));
        LocalDate start = event.start();
        LocalDate end = event.end();
        LocalDate from = input.status().isEmpty() ? null : event.rescheduledFrom();
        if (input.status().equals("resched")) {
            start = input.start();
            end = input.end();
            require(start != null && end != null && !end.isBefore(start));
            require(start.getYear() > 0 && end.getYear() <= 9999);
            // Work that runs past midnight does not fit in one day.
            require(
                    !start.equals(end)
                            || event.workDetails().stream()
                                    .allMatch(w -> w.endTime().compareTo(w.startTime()) >= 0));
            if (!start.equals(event.start()) || !end.equals(event.end())) from = event.start();
        }
        changed(db.updateEventStatus(id, start, end, input.status(), note, from));
    }

    public void delete(long id) {
        changed(db.deleteEvent(id));
    }

    /** Maps "no row touched" to 404. */
    private void changed(int count) {
        if (count != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
