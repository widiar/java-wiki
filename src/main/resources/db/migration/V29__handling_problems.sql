CREATE TABLE wiki.dms_problem (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    problem_date date NOT NULL,
    title text NOT NULL CHECK (btrim(title) <> '' AND length(title) <= 500),
    category text NOT NULL DEFAULT '' CHECK (length(category) <= 120),
    explanation text NOT NULL DEFAULT '',
    explanation_images jsonb NOT NULL DEFAULT '[]' CHECK (jsonb_typeof(explanation_images) = 'array'),
    pic text NOT NULL DEFAULT '' CHECK (length(pic) <= 120),
    steps jsonb NOT NULL DEFAULT '[]' CHECK (jsonb_typeof(steps) = 'array'),
    created_by text NOT NULL DEFAULT '',
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    updated_at timestamptz NOT NULL DEFAULT clock_timestamp()
);

CREATE INDEX dms_problem_date_idx ON wiki.dms_problem (problem_date DESC, id DESC);
CREATE INDEX dms_problem_key_idx ON wiki.dms_problem (problem_date, lower(btrim(title)));

CREATE TABLE wiki.dms_problem_image (
    problem_id bigint NOT NULL REFERENCES wiki.dms_problem ON DELETE CASCADE,
    image_id uuid NOT NULL REFERENCES wiki.dms_image,
    PRIMARY KEY (problem_id, image_id)
);
CREATE INDEX dms_problem_asset ON wiki.dms_problem_image (image_id);

-- Extend V9 trigger function so an image stays alive while linked by either pages or problems.
CREATE OR REPLACE FUNCTION wiki.dms_release_image() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    PERFORM id FROM wiki.dms_image WHERE id = OLD.image_id FOR UPDATE;
    DELETE FROM wiki.dms_image i WHERE i.id = OLD.image_id
      AND NOT EXISTS (SELECT FROM wiki.dms_page_image r WHERE r.image_id = i.id)
      AND NOT EXISTS (SELECT FROM wiki.dms_problem_image p WHERE p.image_id = i.id);
    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER dms_release_problem_image_after_unlink
AFTER DELETE ON wiki.dms_problem_image DEFERRABLE INITIALLY DEFERRED
FOR EACH ROW EXECUTE FUNCTION wiki.dms_release_image();
