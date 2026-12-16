-- The shared Home uses the same document, graph and image lifecycle as a page.
-- Generated page IDs start at 1. Only Home lives outside the space tree.
ALTER TABLE wiki.dms_page
    ALTER COLUMN space_id DROP NOT NULL,
    ALTER COLUMN author DROP NOT NULL,
    ADD CONSTRAINT dms_home_identity CHECK (
        (id = 0 AND space_id IS NULL AND parent_id IS NULL AND deleted_at IS NULL AND slug = 'home' AND visibility = 'PUBLIC')
        OR (id <> 0 AND space_id IS NOT NULL AND author IS NOT NULL)
    );

INSERT INTO wiki.dms_page (id, title, slug, visibility, content)
OVERRIDING SYSTEM VALUE
VALUES (0, 'Home', 'home', 'PUBLIC',
    '{"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Explore the pages in the sidebar."}]}]}');
