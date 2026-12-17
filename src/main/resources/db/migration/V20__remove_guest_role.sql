LOCK TABLE wiki.dms_account IN ACCESS EXCLUSIVE MODE;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM wiki.dms_account WHERE role = 'GUEST') THEN
        RAISE EXCEPTION 'V20 stopped: existing GUEST accounts require review before removing the role';
    END IF;
END;
$$;

ALTER TABLE wiki.dms_account
    ALTER COLUMN role DROP DEFAULT,
    DROP CONSTRAINT dms_account_role_check,
    ADD CONSTRAINT dms_account_role_check CHECK (role IN ('ADMIN','KLA'));
