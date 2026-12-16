CREATE TABLE wiki.dms_page_graph (
    page_id bigint NOT NULL REFERENCES wiki.dms_page ON DELETE CASCADE,
    graph_id bigint NOT NULL REFERENCES wiki.dms_graph,
    PRIMARY KEY (page_id, graph_id)
);
CREATE INDEX dms_graph_usage ON wiki.dms_page_graph(graph_id, page_id);
