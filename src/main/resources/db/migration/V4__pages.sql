CREATE TABLE public.dms_page (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    space_id bigint NOT NULL REFERENCES public.dms_space,
    parent_id bigint REFERENCES public.dms_page ON DELETE SET NULL,
    title varchar(240) NOT NULL,
    content jsonb NOT NULL DEFAULT '{"type":"doc","content":[{"type":"paragraph"}]}',
    author varchar(80) NOT NULL REFERENCES public.dms_account(username),
    modified timestamptz NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX dms_tree ON public.dms_page(space_id, parent_id);
