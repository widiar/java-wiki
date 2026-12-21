-- Keep image ids and page links intact. Older PNG-only previews need no conversion.
ALTER TABLE wiki.dms_image DROP CONSTRAINT dms_image_media_type_check,
    ADD CONSTRAINT dms_image_media_type_check
        CHECK (media_type IN ('image/png', 'image/jpeg', 'image/webp', 'image/svg+xml'));

UPDATE wiki.dms_image
SET data = diagram_svg, media_type = 'image/svg+xml', diagram_svg = NULL
WHERE diagram_svg IS NOT NULL;

ALTER TABLE wiki.dms_image DROP COLUMN diagram_svg;
