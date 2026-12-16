CREATE TABLE wiki.dms_graph (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name varchar(240) NOT NULL CHECK (btrim(name) <> ''),
    definition jsonb NOT NULL CHECK (jsonb_typeof(definition) = 'object'),
    author varchar(80) NOT NULL REFERENCES wiki.dms_account(username),
    modified timestamptz NOT NULL DEFAULT clock_timestamp()
);
