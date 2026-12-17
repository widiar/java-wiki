ALTER TABLE wiki.dms_calendar_event
    DROP CONSTRAINT dms_calendar_event_tag_check,
    ADD CONSTRAINT dms_calendar_event_tag_check
        CHECK (tag IN ('libur','imple','freeze','event','major','support'));
