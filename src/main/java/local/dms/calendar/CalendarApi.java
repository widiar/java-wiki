package local.dms.calendar;

import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.json.JsonMapper;
import local.dms.calendar.Schedule.Entry;
import static local.dms.calendar.CalendarEvents.require;

@RestController
record CalendarApi(JdbcTemplate db, JsonMapper json, CalendarEvents events, GoogleHolidays google) {
    record Settings(LocalDate start, LocalDate end, List<LocalDate> anchors,
                    boolean countHolidays, List<String> exclude) {}

    static void validate(Settings config) {
        require(config.start() != null && config.end() != null && !config.end().isBefore(config.start()));
        require(config.start().getYear() > 0 && config.end().getYear() < 9999);
        require(config.anchors() != null && config.anchors().size() == 4);
        for (var date : config.anchors()) {
            require(date != null && !date.isBefore(config.start()) && !date.isAfter(config.end())
                    && date.getDayOfWeek().getValue() <= 5);
        }
        require(config.exclude() != null && config.exclude().stream().noneMatch(Objects::isNull));
    }

    record Info(Settings settings, boolean googleEnabled) {}

    @GetMapping("/api/calendar/config")
    Info info() { return new Info(config().orElse(null), google.enabled()); }

    private Optional<Settings> config() {
        return db.queryForList("SELECT settings::text FROM wiki.dms_calendar_config", String.class)
                .stream().findFirst().map(s -> json.readValue(s, Settings.class));
    }

    @PostMapping("/api/calendar/config")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void configure(@RequestBody Settings settings) {
        validate(settings);
        db.update("""
                INSERT INTO wiki.dms_calendar_config(settings) VALUES (?::jsonb)
                ON CONFLICT (singleton) DO UPDATE SET settings=EXCLUDED.settings
                """, json.writeValueAsString(settings));
    }

    record Groups(List<String> a, List<String> b, List<String> c, List<String> d) {
        Groups {
            a = clean(a);
            b = clean(b);
            c = clean(c);
            d = clean(d);
        }

        private static List<String> clean(List<String> names) {
            require(names != null && names.stream().noneMatch(Objects::isNull));
            return names.stream().map(String::strip).filter(n -> !n.isBlank()).distinct().toList();
        }
    }

    private Groups groups() {
        return db.queryForList("SELECT members::text FROM wiki.dms_calendar_groups", String.class)
                .stream().findFirst().map(s -> json.readValue(s, Groups.class))
                .orElseGet(() -> new Groups(List.of(), List.of(), List.of(), List.of()));
    }

    @PostMapping("/api/calendar/groups")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void saveGroups(@RequestBody Groups groups) {
        db.update("""
                INSERT INTO wiki.dms_calendar_groups(members) VALUES (?::jsonb)
                ON CONFLICT (singleton) DO UPDATE SET members=EXCLUDED.members
                """, json.writeValueAsString(groups));
    }

    record View(List<Entry> entries, String holidayStatus, Groups groups) {}

    @GetMapping("/api/public/calendar")
    View calendar() {
        var entries = new ArrayList<>(events.events());
        var settings = config();
        if (settings.isEmpty()) return new View(entries, "unset", groups());
        var c = settings.get();
        entries.addAll(Schedule.freezes(c.start(), c.end()));
        var holidays = google.holidays(c);
        if (!holidays.status().equals("unavailable")) {
            entries.addAll(wfh(c, holidays.entries()));
        }
        return new View(entries, holidays.status(), groups());
    }

    static List<Entry> wfh(Settings c, List<Entry> imported) {
        var result = new ArrayList<Entry>();
        var excluded = new HashSet<>(c.exclude());
        for (var e : imported) {
            if (excluded.contains(e.description())) continue;
            var first = e.start().isBefore(c.start()) ? c.start() : e.start();
            for (var d = first; !d.isAfter(e.end()) && !d.isAfter(c.end()); d = d.plusDays(1)) {
                if (!excluded.contains(d.toString())) result.add(Entry.generated(d, d, "libur", e.description()));
            }
        }
        var days = new HashSet<LocalDate>();
        for (var holiday : result) days.add(holiday.start());
        result.addAll(Schedule.rotation(c.start(), c.end(), c.anchors(), days, c.countHolidays()));
        return result;
    }
}
