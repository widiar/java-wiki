CREATE TABLE public.dms_image (
    id uuid PRIMARY KEY,
    media_type text NOT NULL CHECK (media_type IN ('image/png', 'image/jpeg', 'image/webp')),
    created_at timestamptz NOT NULL DEFAULT current_timestamp
);
