-- Emoji shown in the sidebar; NULL shows the default folder or file icon.
ALTER TABLE wiki.dms_space ADD COLUMN icon varchar(32);
ALTER TABLE wiki.dms_page ADD COLUMN icon varchar(32);
