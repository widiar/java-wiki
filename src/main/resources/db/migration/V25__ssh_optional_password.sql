-- Sessions without a saved password ask for it on every connect.
ALTER TABLE wiki.dms_ssh_session ALTER COLUMN encrypted_password DROP NOT NULL;
