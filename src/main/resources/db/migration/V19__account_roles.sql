ALTER TABLE wiki.dms_account
    ADD COLUMN display_name varchar(160),
    ADD COLUMN role varchar(10) NOT NULL DEFAULT 'GUEST' CHECK (role IN ('ADMIN','KLA','GUEST')),
    ADD COLUMN enabled boolean NOT NULL DEFAULT true,
    ADD COLUMN must_change boolean NOT NULL DEFAULT false,
    ADD COLUMN session_version bigint NOT NULL DEFAULT 0;

UPDATE wiki.dms_account SET display_name=username, role='ADMIN';
ALTER TABLE wiki.dms_account ALTER COLUMN display_name SET NOT NULL;

ALTER TABLE wiki.dms_page DROP CONSTRAINT dms_page_author_fkey,
    ADD CONSTRAINT dms_page_author_fkey FOREIGN KEY (author) REFERENCES wiki.dms_account(username) ON UPDATE CASCADE;
ALTER TABLE wiki.dms_graph DROP CONSTRAINT dms_graph_author_fkey,
    ADD CONSTRAINT dms_graph_author_fkey FOREIGN KEY (author) REFERENCES wiki.dms_account(username) ON UPDATE CASCADE;
