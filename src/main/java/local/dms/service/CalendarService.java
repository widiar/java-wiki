package local.dms.service;

import static local.dms.service.CalendarEventService.require;

import local.dms.domain.dto.CalendarInfo;
import local.dms.domain.dto.CalendarSettings;
import local.dms.domain.dto.CalendarView;
import local.dms.domain.dto.WfhGroups;
import local.dms.domain.entity.CalendarEntry;
import local.dms.repository.CalendarRepository;
import local.dms.util.Schedule;

import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.*;

@org.springframework.stereotype.Service
public record CalendarService(
        CalendarRepository db,
        JsonMapper json,
        CalendarEventService events,
        GoogleHolidays google) {

    static void validate(CalendarSettings config) {
        require(
                config.start() != null
                        && config.end() != null
                        && !config.end().isBefore(config.start()));
        require(config.start().getYear() > 0 && config.end().getYear() < 9999);
        require(config.anchors() != null && config.anchors().size() == 4);
        for (var date : config.anchors()) {
            require(
                    date != null
                            && !date.isBefore(config.start())
                            && !date.isAfter(config.end())
                            && date.getDayOfWeek().getValue() <= 5);
        }
        require(config.exclude() != null && config.exclude().stream().noneMatch(Objects::isNull));
    }

    public CalendarInfo info() {
        return new CalendarInfo(config().orElse(null), google.enabled());
    }

    private Optional<CalendarSettings> config() {
        return db.settings().stream()
                .findFirst()
                .map(s -> json.readValue(s, CalendarSettings.class));
    }

    public void configure(CalendarSettings settings) {
        validate(settings);
        db.saveSettings(json.writeValueAsString(settings));
    }

    private WfhGroups groups() {
        return db.groups().stream()
                .findFirst()
                .map(s -> json.readValue(s, WfhGroups.class))
                .orElseGet(() -> new WfhGroups(List.of(), List.of(), List.of(), List.of()));
    }

    public void saveGroups(WfhGroups groups) {
        db.saveGroups(json.writeValueAsString(groups));
    }

    public CalendarView calendar() {
        var entries = new ArrayList<>(events.events());
        var settings = config();
        if (settings.isEmpty()) return new CalendarView(entries, "unset", groups());
        var c = settings.get();
        entries.addAll(Schedule.freezes(c.start(), c.end()));
        var holidays = google.holidays(c);
        if (!holidays.status().equals("unavailable")) {
            entries.addAll(wfh(c, holidays.entries()));
        }
        return new CalendarView(entries, holidays.status(), groups());
    }

    static List<CalendarEntry> wfh(CalendarSettings c, List<CalendarEntry> imported) {
        var result = new ArrayList<CalendarEntry>();
        var excluded = new HashSet<>(c.exclude());
        for (var e : imported) {
            if (excluded.contains(e.description())) continue;
            var first = e.start().isBefore(c.start()) ? c.start() : e.start();
            for (var d = first; !d.isAfter(e.end()) && !d.isAfter(c.end()); d = d.plusDays(1)) {
                if (!excluded.contains(d.toString()))
                    result.add(CalendarEntry.generated(d, d, "libur", e.description()));
            }
        }
        var days = new HashSet<LocalDate>();
        for (var holiday : result) days.add(holiday.start());
        result.addAll(Schedule.rotation(c.start(), c.end(), c.anchors(), days, c.countHolidays()));
        return result;
    }
}
