package local.dms.service;

import static local.dms.service.CalendarEventService.require;

import local.dms.domain.dto.CalendarInfo;
import local.dms.domain.dto.HolidayImport;
import local.dms.domain.dto.HolidayImport.Holiday;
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
        CalendarEventService events) {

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
        return new CalendarInfo(config().orElse(null), db.holidayYears());
    }

    public void importHolidays(HolidayImport input) {
        require(input.version() == 1 && input.startYear() >= 1000 && input.endYear() < 9999
                && input.startYear() <= input.endYear() && input.holidays() != null);
        var years = new TreeMap<Integer, Set<Holiday>>();
        for (var holiday : input.holidays()) {
            require(holiday != null && holiday.date() != null && holiday.name() != null
                    && !holiday.name().isBlank() && holiday.name().indexOf(0) < 0);
            int year = holiday.date().getYear();
            require(year >= input.startYear() && year <= input.endYear());
            require(years.computeIfAbsent(year, ignored -> new LinkedHashSet<>()).add(holiday));
        }
        require(years.size() == input.endYear() - input.startYear() + 1);
        var rows = new TreeMap<Integer, String>();
        years.forEach((year, items) -> rows.put(year, json.writeValueAsString(items)));
        db.replaceHolidays(rows);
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
        int first = c.start().getYear();
        int last = c.end().getYear();
        var years = db.holidays(first, last);
        if (years.size() != last - first + 1) return new CalendarView(entries, "unavailable", groups());
        var holidays = new ArrayList<CalendarEntry>();
        for (String data : years) {
            for (Holiday day : json.readValue(data, Holiday[].class)) {
                holidays.add(CalendarEntry.generated(day.date(), day.date(), "libur", day.name()));
            }
        }
        entries.addAll(wfh(c, holidays));
        return new CalendarView(entries, "ready", groups());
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
