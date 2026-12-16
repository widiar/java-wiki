CREATE TABLE wiki.dms_page (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    space_id bigint NOT NULL REFERENCES wiki.dms_space,
    parent_id bigint REFERENCES wiki.dms_page ON DELETE SET NULL,
    title varchar(240) NOT NULL,
    content jsonb NOT NULL DEFAULT '{"type":"doc","content":[{"type":"paragraph"}]}',
    author varchar(80) NOT NULL REFERENCES wiki.dms_account(username),
    modified timestamptz NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX dms_tree ON wiki.dms_page(space_id, parent_id);
