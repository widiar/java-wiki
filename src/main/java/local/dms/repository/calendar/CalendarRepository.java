package local.dms.repository.calendar;

import local.dms.domain.entity.CalendarEntry;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.*;

/**
 * SQL access for the calendar: imported holidays (one JSON array per year), the single-row
 * settings and WFH group tables, and manual events (soft-deleted via {@code deleted_at}).
 */
@Repository
public class CalendarRepository {
    private final JdbcTemplate db;

    public CalendarRepository(JdbcTemplate db) {
        this.db = db;
    }

    private static final String FIELDS =
            "id, start_date, end_date, start_time, end_time, tag, description";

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
                                r.getString(7)));
    }

    public long insertEvent(CalendarEntry entry) {
        return db.queryForObject(
                """
                INSERT INTO wiki.dms_calendar_event(start_date,end_date,start_time,end_time,tag,description)
                VALUES (?,?,?,?,?,?) RETURNING id
                """,
                Long.class,
                entry.start(),
                entry.end(),
                entry.startTime(),
                entry.endTime(),
                entry.tag(),
                entry.description().strip());
    }

    public int updateEvent(long id, CalendarEntry entry) {
        return db.update(
                """
                UPDATE wiki.dms_calendar_event SET start_date=?,end_date=?,start_time=?,end_time=?,tag=?,description=?
                WHERE id=? AND deleted_at IS NULL
                """,
                entry.start(),
                entry.end(),
                entry.startTime(),
                entry.endTime(),
                entry.tag(),
                entry.description().strip(),
                id);
    }

    public int deleteEvent(long id) {
        return db.update(
                "UPDATE wiki.dms_calendar_event SET deleted_at=clock_timestamp() WHERE id=? AND"
                    + " deleted_at IS NULL",
                id);
    }
}
