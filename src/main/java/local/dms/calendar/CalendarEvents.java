package local.dms.calendar;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import local.dms.calendar.Schedule.Entry;

@RestController
@RequestMapping("/api/calendar/event")
record CalendarEvents(JdbcTemplate db) {
    private static final String FIELDS = "id, start_date, end_date, start_time, end_time, tag, description";
    private static final Set<String> TAGS = Set.of("imple", "freeze", "event", "major", "support");

    static void require(boolean valid) {
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }

    static void validate(Entry entry) {
        require(entry.start() != null && entry.end() != null && !entry.end().isBefore(entry.start()));
        require(entry.start().getYear() > 0 && entry.end().getYear() <= 9999);
        require(entry.tag() != null && TAGS.contains(entry.tag()));
        require(entry.description() != null && !entry.description().isBlank());
        for (String time : new String[]{entry.startTime(), entry.endTime()}) {
            require(time != null && (time.isEmpty() || time.matches("([01][0-9]|2[0-3]):[0-5][0-9]")));
        }
        require(!entry.tag().equals("imple") || !entry.startTime().isEmpty());
        require(entry.endTime().isEmpty() || (!entry.startTime().isEmpty() &&
                (!entry.start().equals(entry.end()) || entry.endTime().compareTo(entry.startTime()) >= 0)));
    }

    @GetMapping
    List<Entry> events() {
        return db.query("SELECT " + FIELDS + " FROM wiki.dms_calendar_event WHERE deleted_at IS NULL ORDER BY start_date, start_time, id",
                (r, i) -> new Entry(r.getLong(1), r.getObject(2, LocalDate.class), r.getObject(3, LocalDate.class),
                        r.getString(4), r.getString(5), r.getString(6), r.getString(7)));
    }

    @PostMapping
    long create(@RequestBody Entry entry) {
        validate(entry);
        return db.queryForObject("""
            INSERT INTO wiki.dms_calendar_event(start_date,end_date,start_time,end_time,tag,description)
            VALUES (?,?,?,?,?,?) RETURNING id
            """, Long.class, entry.start(), entry.end(), entry.startTime(), entry.endTime(), entry.tag(), entry.description().strip());
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable long id, @RequestBody Entry entry) {
        validate(entry);
        changed(db.update("""
            UPDATE wiki.dms_calendar_event SET start_date=?,end_date=?,start_time=?,end_time=?,tag=?,description=?
            WHERE id=? AND deleted_at IS NULL
            """, entry.start(), entry.end(), entry.startTime(), entry.endTime(), entry.tag(), entry.description().strip(), id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        changed(db.update("UPDATE wiki.dms_calendar_event SET deleted_at=clock_timestamp() WHERE id=? AND deleted_at IS NULL", id));
    }

    private void changed(int count) {
        if (count != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
