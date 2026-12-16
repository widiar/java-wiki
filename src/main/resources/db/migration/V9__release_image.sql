-- The V7 deferred trigger runs against the final set of references, including Trash.
CREATE OR REPLACE FUNCTION wiki.dms_release_image() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    PERFORM id FROM wiki.dms_image WHERE id = OLD.image_id FOR UPDATE;
    DELETE FROM wiki.dms_image i WHERE i.id = OLD.image_id
      AND NOT EXISTS (SELECT FROM wiki.dms_page_image r WHERE r.image_id = i.id);
    RETURN NULL;
END;
$$;
