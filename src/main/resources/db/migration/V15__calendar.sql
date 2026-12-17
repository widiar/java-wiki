CREATE TABLE wiki.dms_calendar_event (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    start_date date NOT NULL,
    end_date date NOT NULL CHECK (end_date >= start_date),
    start_time varchar(5) NOT NULL DEFAULT '',
    end_time varchar(5) NOT NULL DEFAULT '',
    tag text NOT NULL CHECK (tag IN ('libur','imple','freeze','event','major')),
    description text NOT NULL CHECK (btrim(description) <> ''),
    deleted_at timestamptz
);
CREATE INDEX dms_calendar_dates ON wiki.dms_calendar_event (start_date, end_date) WHERE deleted_at IS NULL;

CREATE TABLE wiki.dms_calendar_config (
    singleton boolean PRIMARY KEY DEFAULT true CHECK (singleton),
    settings jsonb NOT NULL,
    holidays jsonb NOT NULL DEFAULT '[]'
);
