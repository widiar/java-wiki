package local.dms.repository.calendar;

import local.dms.domain.dto.calendar.PiketEntry;
import local.dms.domain.dto.calendar.WorkDetail;
import local.dms.domain.entity.CalendarEntry;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.*;

/**
 * SQL access for the calendar: imported holidays (one JSON array per year), the single-row
 * settings and WFH group tables, and manual events (soft-deleted via {@code deleted_at}).
 */
@Repository
public class CalendarRepository {
    private final JdbcTemplate db;
    private final JsonMapper json;

    public CalendarRepository(JdbcTemplate db, JsonMapper json) {
        this.db = db;
        this.json = json;
    }

    private static final String FIELDS =
            "id, start_date, end_date, start_time, end_time, tag, description, work_details::text,"
                    + " status, status_note, rescheduled_from";

    public List<Integer> holidayYears() {
        return db.queryForList(
                "SELECT holiday_year FROM wiki.dms_calendar_holidays ORDER BY holiday_year",
                Integer.class);
    }

    public List<String> holidays(int start, int end) {
        return db.queryForList(
                "SELECT entries::text FROM wiki.dms_calendar_holidays WHERE holiday_year BETWEEN ? AND ? ORDER BY holiday_year",
                String.class, start, end);
    }

    /** Upserts each year's holiday list in one transaction, so an import is all-or-nothing. */
    @org.springframework.transaction.annotation.Transactional
    public void replaceHolidays(Map<Integer, String> years) {
        years.forEach((year, entries) -> db.update(
                """
                INSERT INTO wiki.dms_calendar_holidays(holiday_year, entries) VALUES (?, ?::jsonb)
                ON CONFLICT (holiday_year) DO UPDATE SET entries = EXCLUDED.entries
                """, year, entries));
    }

    public List<String> settings() {
        return db.queryForList("SELECT settings::text FROM wiki.dms_calendar_config", String.class);
    }

    /** The config table holds a single row (unique {@code singleton} column), so this is an upsert. */
    public void saveSettings(String data) {
        db.update(
                """
                INSERT INTO wiki.dms_calendar_config(settings) VALUES (?::jsonb)
                ON CONFLICT (singleton) DO UPDATE SET settings=EXCLUDED.settings
                """,
                data);
    }

    public List<String> groups() {
        return db.queryForList("SELECT members::text FROM wiki.dms_calendar_groups", String.class);
    }

    public void saveGroups(String data) {
        db.update(
                """
                INSERT INTO wiki.dms_calendar_groups(members) VALUES (?::jsonb)
                ON CONFLICT (singleton) DO UPDATE SET members=EXCLUDED.members
                """,
                data);
    }

    public List<CalendarEntry> events() {
        return db.query(
                "SELECT "
                        + FIELDS
                        + " FROM wiki.dms_calendar_event WHERE deleted_at IS NULL ORDER BY"
                        + " start_date, start_time, id",
                (r, i) ->
                        new CalendarEntry(
                                r.getLong(1),
                                r.getObject(2, LocalDate.class),
                                r.getObject(3, LocalDate.class),
                                r.getString(4),
                                r.getString(5),
                                r.getString(6),
                                r.getString(7),
                                List.of(json.readValue(r.getString(8), WorkDetail[].class)),
                                r.getString(9),
                                r.getString(10),
                                r.getObject(11, LocalDate.class)));
    }

    public long insertEvent(CalendarEntry entry) {
        return db.queryForObject(
                """
                INSERT INTO wiki.dms_calendar_event(start_date,end_date,start_time,end_time,tag,description,work_details)
                VALUES (?,?,?,?,?,?,?::jsonb) RETURNING id
                """,
                Long.class,
                entry.start(),
                entry.end(),
                entry.startTime(),
                entry.endTime(),
                entry.tag(),
                entry.description().strip(),
                json.writeValueAsString(entry.workDetails()));
    }

    /** Leaves the status alone, unless the new tag is one that has no status. */
    public int updateEvent(long id, CalendarEntry entry, boolean keepStatus) {
        return db.update(
                """
                UPDATE wiki.dms_calendar_event SET start_date=?,end_date=?,start_time=?,end_time=?,tag=?,description=?,work_details=?::jsonb,
                    status=CASE WHEN ? THEN status ELSE '' END,
                    status_note=CASE WHEN ? THEN status_note ELSE '' END,
                    rescheduled_from=CASE WHEN ? THEN rescheduled_from END
                WHERE id=? AND deleted_at IS NULL
                """,
                entry.start(),
                entry.end(),
                entry.startTime(),
                entry.endTime(),
                entry.tag(),
                entry.description().strip(),
                json.writeValueAsString(entry.workDetails()),
                keepStatus,
                keepStatus,
                keepStatus,
                id);
    }

    public int updateEventStatus(
            long id,
            LocalDate start,
            LocalDate end,
            String status,
            String note,
            LocalDate rescheduledFrom) {
        return db.update(
                """
                UPDATE wiki.dms_calendar_event SET start_date=?,end_date=?,status=?,status_note=?,rescheduled_from=?
                WHERE id=? AND deleted_at IS NULL
                """,
                start,
                end,
                status,
                note,
                rescheduledFrom,
                id);
    }

    public int deleteEvent(long id) {
        return db.update(
                "UPDATE wiki.dms_calendar_event SET deleted_at=clock_timestamp() WHERE id=? AND"
                    + " deleted_at IS NULL",
                id);
    }

    public List<PiketEntry> piket() {
        return db.query(
                """
                SELECT start_date, end_date, week_no, pic1, pic2, pic3
                FROM wiki.dms_calendar_piket ORDER BY start_date, end_date
                """,
                (r, i) ->
                        new PiketEntry(
                                r.getObject(1, LocalDate.class),
                                r.getObject(2, LocalDate.class),
                                r.getObject(3, Integer.class),
                                r.getString(4),
                                r.getString(5),
                                r.getString(6)));
    }

    /** Partial upsert: updates/inserts only the given date ranges; other rows stay untouched. */
    @org.springframework.transaction.annotation.Transactional
    public void upsertPiket(List<PiketEntry> entries) {
        for (var entry : entries) {
            db.update(
                    """
                    INSERT INTO wiki.dms_calendar_piket(start_date, end_date, week_no, pic1, pic2, pic3)
                    VALUES (?, ?, ?, ?, ?, ?)
                    ON CONFLICT (start_date, end_date) DO UPDATE SET
                        week_no = EXCLUDED.week_no,
                        pic1 = EXCLUDED.pic1,
                        pic2 = EXCLUDED.pic2,
                        pic3 = EXCLUDED.pic3
                    """,
                    entry.start(),
                    entry.end(),
                    entry.weekNo(),
                    entry.pic1(),
                    entry.pic2(),
                    entry.pic3());
        }
    }

    public Map<String, String> picNames() {
        var result = new LinkedHashMap<String, String>();
        db.query(
                "SELECT initial, full_name FROM wiki.dms_calendar_pic ORDER BY initial",
                r -> {
                    result.put(r.getString(1), r.getString(2));
                });
        return result;
    }

    @org.springframework.transaction.annotation.Transactional
    public void replacePicNames(Map<String, String> names) {
        db.update("DELETE FROM wiki.dms_calendar_pic");
        names.forEach(
                (initial, fullName) ->
                        db.update(
                                "INSERT INTO wiki.dms_calendar_pic(initial, full_name) VALUES (?, ?)",
                                initial,
                                fullName));
    }
}
