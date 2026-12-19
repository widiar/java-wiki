CREATE TABLE wiki.dms_ssh_session (
    id uuid PRIMARY KEY,
    owner varchar(80) NOT NULL REFERENCES wiki.dms_account(username) ON UPDATE CASCADE ON DELETE CASCADE,
    name varchar(120) NOT NULL CHECK (btrim(name) <> ''),
    host varchar(253) NOT NULL,
    port integer NOT NULL CHECK (port BETWEEN 1 AND 65535),
    username varchar(128) NOT NULL,
    encrypted_password bytea NOT NULL
);
CREATE INDEX dms_ssh_session_owner ON wiki.dms_ssh_session(owner);

-- Trust on first use: shared by all admins so every connection checks the same fingerprint.
CREATE TABLE wiki.dms_ssh_host_key (
    host varchar(253) NOT NULL,
    port integer NOT NULL,
    public_key text NOT NULL,
    PRIMARY KEY (host, port)
);
