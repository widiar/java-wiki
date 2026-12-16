ALTER TABLE wiki.dms_page ADD COLUMN visibility text NOT NULL DEFAULT 'PRIVATE'
    CHECK (visibility IN ('PRIVATE', 'PUBLIC'));
CREATE INDEX dms_public_pages ON wiki.dms_page(space_id, id)
    WHERE visibility = 'PUBLIC' AND deleted_at IS NULL;
