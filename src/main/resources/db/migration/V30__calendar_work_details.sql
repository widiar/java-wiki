ALTER TABLE wiki.dms_calendar_event
    ADD COLUMN work_details jsonb NOT NULL DEFAULT '[]'
        CHECK (jsonb_typeof(work_details) = 'array');
