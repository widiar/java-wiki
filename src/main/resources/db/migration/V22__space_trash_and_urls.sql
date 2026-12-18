ALTER TABLE wiki.dms_space ADD COLUMN deleted_at timestamptz;
ALTER TABLE wiki.dms_page ADD COLUMN trashed_with_space boolean NOT NULL DEFAULT false,
    ADD CONSTRAINT dms_space_trash_page CHECK (NOT trashed_with_space OR deleted_at IS NOT NULL);

CREATE TABLE wiki.dms_space_slug_history (
    slug varchar(80) PRIMARY KEY,
    space_id bigint NOT NULL REFERENCES wiki.dms_space
);
