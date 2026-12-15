CREATE TABLE public.dms_image_cleanup (
    image_id uuid PRIMARY KEY,
    queued_at timestamptz NOT NULL DEFAULT clock_timestamp()
);

-- Check the final reference set, including trashed pages, once the transaction is ready to commit.
CREATE FUNCTION public.dms_release_image() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    PERFORM id FROM public.dms_image WHERE id = OLD.image_id FOR UPDATE;
    DELETE FROM public.dms_image i WHERE i.id = OLD.image_id
      AND NOT EXISTS (SELECT FROM public.dms_page_image r WHERE r.image_id = i.id);
    IF FOUND THEN
        INSERT INTO public.dms_image_cleanup(image_id) VALUES (OLD.image_id);
    END IF;
    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER dms_release_image_after_unlink
AFTER DELETE ON public.dms_page_image DEFERRABLE INITIALLY DEFERRED
FOR EACH ROW EXECUTE FUNCTION public.dms_release_image();
