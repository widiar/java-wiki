-- A vector preview shares the PNG's page permissions and cleanup lifecycle.
ALTER TABLE wiki.dms_image ADD COLUMN diagram_svg bytea
    CHECK (diagram_svg IS NULL OR (media_type = 'image/png' AND octet_length(diagram_svg) BETWEEN 1 AND 5242880));
