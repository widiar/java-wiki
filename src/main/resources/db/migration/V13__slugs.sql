-- URL slugs: unique per space for pages, globally for spaces. Old page slugs redirect via history.
ALTER TABLE wiki.dms_space ADD COLUMN slug varchar(80);
ALTER TABLE wiki.dms_page ADD COLUMN slug varchar(80);

-- Backfill: same rule as local.dms.wiki.Slugs. Duplicates get the row id as suffix so they never collide.
UPDATE wiki.dms_space s SET slug = CASE WHEN x.n = 1 THEN x.base ELSE x.base || '-' || s.id END
FROM (
    SELECT id, base, row_number() OVER (PARTITION BY base ORDER BY id) AS n FROM (
        SELECT id, COALESCE(NULLIF(trim(BOTH '-' FROM left(trim(BOTH '-' FROM
            regexp_replace(lower(name), '[^a-z0-9]+', '-', 'g')), 72)), ''), 'space') AS base
        FROM wiki.dms_space) a
) x WHERE s.id = x.id;

UPDATE wiki.dms_page p SET slug = CASE WHEN x.n = 1 THEN x.base ELSE x.base || '-' || p.id END
FROM (
    SELECT id, base, row_number() OVER (PARTITION BY space_id, base ORDER BY id) AS n FROM (
        SELECT id, space_id, COALESCE(NULLIF(trim(BOTH '-' FROM left(trim(BOTH '-' FROM
            regexp_replace(lower(title), '[^a-z0-9]+', '-', 'g')), 72)), ''), 'page') AS base
        FROM wiki.dms_page) a
) x WHERE p.id = x.id;

ALTER TABLE wiki.dms_space ALTER COLUMN slug SET NOT NULL, ADD CONSTRAINT dms_space_slug UNIQUE (slug);
-- Includes Trash so Restore never collides.
ALTER TABLE wiki.dms_page ALTER COLUMN slug SET NOT NULL, ADD CONSTRAINT dms_page_slug UNIQUE (space_id, slug);

CREATE TABLE wiki.dms_page_slug_history (
    space_id bigint NOT NULL REFERENCES wiki.dms_space,
    slug varchar(80) NOT NULL,
    page_id bigint NOT NULL REFERENCES wiki.dms_page ON DELETE CASCADE,
    PRIMARY KEY (space_id, slug)
);
