CREATE TABLE wiki.dms_export_connection (
    id uuid PRIMARY KEY,
    settings jsonb NOT NULL,
    encrypted_password bytea NOT NULL
);
