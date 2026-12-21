CREATE TABLE wiki.dms_calendar_piket (
    start_date date NOT NULL,
    end_date date NOT NULL CHECK (end_date >= start_date),
    week_no integer CHECK (week_no IS NULL OR week_no > 0),
    pic1 text NOT NULL DEFAULT '' CHECK (length(pic1) <= 32),
    pic2 text NOT NULL DEFAULT '' CHECK (length(pic2) <= 32),
    pic3 text NOT NULL DEFAULT '' CHECK (length(pic3) <= 32),
    PRIMARY KEY (start_date, end_date),
    CHECK (btrim(pic1) <> '' OR btrim(pic2) <> '' OR btrim(pic3) <> '')
);

CREATE TABLE wiki.dms_calendar_pic (
    initial text PRIMARY KEY CHECK (initial = upper(btrim(initial)) AND initial <> '' AND length(initial) <= 32),
    full_name text NOT NULL CHECK (btrim(full_name) <> '' AND length(full_name) <= 160)
);
