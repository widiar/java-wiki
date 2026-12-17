package local.dms.repository;

import local.dms.domain.dto.ConnectionConfig;
import local.dms.domain.dto.ConnectionSettings;
import local.dms.domain.dto.ExportSource;
import local.dms.domain.entity.StoredConnection;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.json.JsonMapper;

import java.util.*;

@Repository
public class ExportConnectionRepository {
    private final JdbcTemplate db;
    private final JsonMapper json;

    public ExportConnectionRepository(JdbcTemplate db, JsonMapper json) {
        this.db = db;
        this.json = json;
    }

    public List<ExportSource> sources() {
        return db.query(
                "SELECT id, settings->>'name' FROM wiki.dms_export_connection ORDER BY 2",
                (r, i) -> new ExportSource(r.getObject(1, UUID.class), r.getString(2)));
    }

    public List<ConnectionConfig> configurations() {
        return db.query(
                "SELECT id, settings::text FROM wiki.dms_export_connection ORDER BY"
                    + " settings->>'name'",
                (r, i) ->
                        new ConnectionConfig(
                                r.getObject(1, UUID.class),
                                json.readValue(r.getString(2), ConnectionSettings.class)));
    }

    public void insert(String data, byte[] password, UUID id) {
        db.update(
                "INSERT INTO wiki.dms_export_connection(settings,encrypted_password,id) VALUES"
                    + " (?::jsonb,?,?)",
                data,
                password,
                id);
    }

    public int update(String data, byte[] password, UUID id) {
        return db.update(
                "UPDATE wiki.dms_export_connection SET settings=?::jsonb, encrypted_password=?"
                    + " WHERE id=?",
                data,
                password,
                id);
    }

    public void delete(UUID id) {
        db.update("DELETE FROM wiki.dms_export_connection WHERE id=?", id);
    }

    public List<StoredConnection> find(UUID id) {
        return db.query(
                "SELECT settings::text, encrypted_password FROM wiki.dms_export_connection WHERE"
                    + " id=?",
                (r, i) ->
                        new StoredConnection(
                                json.readValue(r.getString(1), ConnectionSettings.class),
                                r.getBytes(2)),
                id);
    }
}
