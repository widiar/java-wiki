LOCK TABLE wiki.dms_image, wiki.dms_page_image IN ACCESS EXCLUSIVE MODE;
DO $$
BEGIN
    IF EXISTS (SELECT FROM wiki.dms_image) OR EXISTS (SELECT FROM wiki.dms_page_image) THEN
        RAISE EXCEPTION 'Legacy image metadata found. Stop and reconcile image files before migrating.';
    END IF;
END $$;

ALTER TABLE wiki.dms_image
    ADD COLUMN data bytea NOT NULL,
    ADD COLUMN size_bytes integer GENERATED ALWAYS AS (octet_length(data)) STORED,
    ADD CONSTRAINT valid_image_size CHECK (octet_length(data) BETWEEN 1 AND 5242880);
