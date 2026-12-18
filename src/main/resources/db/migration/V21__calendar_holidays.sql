CREATE TABLE wiki.dms_calendar_holidays (
    holiday_year integer PRIMARY KEY CHECK (holiday_year BETWEEN 1000 AND 9998),
    entries jsonb NOT NULL CHECK (jsonb_typeof(entries) = 'array' AND jsonb_array_length(entries) > 0)
);
