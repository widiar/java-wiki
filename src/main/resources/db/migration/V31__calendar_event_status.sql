ALTER TABLE wiki.dms_calendar_event
    ADD COLUMN status text NOT NULL DEFAULT ''
        CHECK (status IN ('', 'done', 'canceled', 'resched', 'tbd')),
    ADD COLUMN status_note text NOT NULL DEFAULT '',
    ADD COLUMN rescheduled_from date;
