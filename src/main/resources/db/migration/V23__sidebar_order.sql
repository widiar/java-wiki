-- Preserve the original alphabetical order. New rows sort last in creation order.
ALTER TABLE wiki.dms_space ADD COLUMN sort_order bigint;
ALTER TABLE wiki.dms_page ADD COLUMN sort_order bigint;

UPDATE wiki.dms_space s SET sort_order = r.pos
FROM (SELECT id, row_number() OVER (ORDER BY name, id) pos FROM wiki.dms_space) r
WHERE s.id = r.id;

UPDATE wiki.dms_page p SET sort_order = r.pos
FROM (SELECT id, row_number() OVER (PARTITION BY space_id, parent_id ORDER BY title, id) pos
      FROM wiki.dms_page WHERE space_id IS NOT NULL) r
WHERE p.id = r.id;
