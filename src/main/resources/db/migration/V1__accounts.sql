CREATE TABLE public.dms_account (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username varchar(80) NOT NULL UNIQUE CHECK (btrim(username) <> ''),
    password_hash text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT current_timestamp
);
