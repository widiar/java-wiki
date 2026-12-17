CREATE TABLE wiki.dms_calendar_groups (
    singleton boolean PRIMARY KEY DEFAULT true CHECK (singleton),
    members jsonb NOT NULL CHECK (jsonb_typeof(members) = 'object')
);
