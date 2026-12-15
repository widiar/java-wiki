CREATE TABLE public.dms_page_image (
    page_id bigint NOT NULL REFERENCES public.dms_page ON DELETE CASCADE,
    image_id uuid NOT NULL REFERENCES public.dms_image,
    PRIMARY KEY (page_id, image_id)
);
CREATE INDEX dms_page_asset ON public.dms_page_image(image_id);
