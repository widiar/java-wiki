package local.dms.service.calendar;

import static local.dms.service.calendar.CalendarEventService.require;

import local.dms.domain.dto.calendar.CalendarInfo;
import local.dms.domain.dto.calendar.CalendarSettings;
import local.dms.domain.dto.calendar.CalendarView;
import local.dms.domain.dto.calendar.HolidayImport.Holiday;
import local.dms.domain.dto.calendar.HolidayImport;
import local.dms.domain.dto.calendar.PicDirectory;
import local.dms.domain.dto.calendar.PiketEntry;
import local.dms.domain.dto.calendar.PiketImport;
import local.dms.domain.dto.calendar.PiketImportResult;
import local.dms.domain.dto.calendar.WfhGroups;
import local.dms.domain.entity.CalendarEntry;
import local.dms.repository.calendar.CalendarRepository;
import local.dms.util.calendar.Schedule;

import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.*;

/**
 * Builds the shared calendar view and manages its settings.
 *
 * <p>The view merges three sources: manual events (CalendarEventService), generated freeze
 * periods, and the WFH rotation computed from the settings and the imported public holidays.
 */
@org.springframework.stereotype.Service
public record CalendarService(
        CalendarRepository db,
        JsonMapper json,
        CalendarEventService events) {

    /**
     * Settings must cover a valid date range, give exactly four rotation anchors (one per WFH group)
     * that are weekdays inside the range, and list no null exclusions.
     */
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

    /** Current settings (or null) plus the years for which holidays have been imported. */
    public CalendarInfo info() {
        return new CalendarInfo(config().orElse(null), db.holidayYears());
    }

    /**
     * Replaces the stored holidays for every year in {@code startYear..endYear}.
     *
     * <p>The file must hold at least one holiday per year in that range and no duplicate entries; the
     * holidays are stored as one JSON array per year.
     */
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

    private static String normalizePic(String raw) {
        String value = raw == null ? "" : raw.strip().toUpperCase(Locale.ROOT);
        require(value.length() <= 32 && value.indexOf(0) < 0);
        return value;
    }

    public PiketImportResult importPiket(PiketImport input) {
        require(input != null && input.entries() != null && !input.entries().isEmpty());
        var seen = new HashSet<String>();
        var normalized = new ArrayList<PiketEntry>(input.entries().size());
        for (var entry : input.entries()) {
            require(
                    entry != null
                            && entry.start() != null
                            && entry.end() != null
                            && !entry.end().isBefore(entry.start()));
            require(
                    entry.start().getYear() >= 1000
                            && entry.start().getYear() <= 9998
                            && entry.end().getYear() >= 1000
                            && entry.end().getYear() <= 9998);
            require(entry.weekNo() == null || entry.weekNo() > 0);
            String pic1 = normalizePic(entry.pic1());
            String pic2 = normalizePic(entry.pic2());
            String pic3 = normalizePic(entry.pic3());
            require(!pic1.isEmpty() || !pic2.isEmpty() || !pic3.isEmpty());
            String key = entry.start() + ":" + entry.end();
            require(seen.add(key));
            normalized.add(new PiketEntry(entry.start(), entry.end(), entry.weekNo(), pic1, pic2, pic3));
        }
        var existing = new HashMap<String, PiketEntry>();
        for (var row : db.piket()) {
            existing.put(row.start() + ":" + row.end(), row);
        }
        int inserted = 0;
        int updated = 0;
        int unchanged = 0;
        var toUpsert = new ArrayList<PiketEntry>();
        for (var entry : normalized) {
            var current = existing.get(entry.start() + ":" + entry.end());
            if (current == null) {
                inserted++;
                toUpsert.add(entry);
            } else if (current.equals(entry)) {
                unchanged++;
            } else {
                updated++;
                toUpsert.add(entry);
            }
        }
        if (!toUpsert.isEmpty()) db.upsertPiket(toUpsert);
        return new PiketImportResult(inserted, updated, unchanged);
    }

    public void savePicNames(PicDirectory input) {
        require(input != null && input.names() != null);
        var normalized = new LinkedHashMap<String, String>();
        for (var entry : input.names().entrySet()) {
            require(entry.getKey() != null && entry.getValue() != null);
            String initial = entry.getKey().strip().toUpperCase(Locale.ROOT);
            String fullName = entry.getValue().strip();
            require(
                    !initial.isEmpty()
                            && initial.length() <= 32
                            && initial.indexOf(0) < 0
                            && !normalized.containsKey(initial));
            require(!fullName.isEmpty() && fullName.length() <= 160 && fullName.indexOf(0) < 0);
            normalized.put(initial, fullName);
        }
        db.replacePicNames(normalized);
    }

    /**
     * Everything the calendar page shows, with a status:
     *
     * <ul>
     *   <li>{@code unset}: no settings yet, only manual events.
     *   <li>{@code unavailable}: holidays are missing for a year in the range, so the WFH rotation
     *       cannot be computed; manual events and freezes only.
     *   <li>{@code ready}: manual events, freezes, holidays and WFH days.
     * </ul>
     */
    public CalendarView calendar() {
        var entries = new ArrayList<>(events.events());
        var piket = db.piket();
        var picNames = db.picNames();
        var settings = config();
        if (settings.isEmpty()) return new CalendarView(entries, "unset", groups(), piket, picNames);
        var c = settings.get();
        entries.addAll(Schedule.freezes(c.start(), c.end()));
        int first = c.start().getYear();
        int last = c.end().getYear();
        var years = db.holidays(first, last);
        if (years.size() != last - first + 1)
            return new CalendarView(entries, "unavailable", groups(), piket, picNames);
        var holidays = new ArrayList<CalendarEntry>();
        for (String data : years) {
            for (Holiday day : json.readValue(data, Holiday[].class)) {
                holidays.add(CalendarEntry.generated(day.date(), day.date(), "libur", day.name()));
            }
        }
        entries.addAll(wfh(c, holidays));
        return new CalendarView(entries, "ready", groups(), piket, picNames);
    }

    /**
     * Expands imported holidays into one "libur" entry per day (clipped to the settings range and
     * skipping excluded names or dates), then adds the WFH rotation around those days.
     */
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
