package local.dms.domain.entity;

import local.dms.domain.dto.export.ConnectionSettings;

public record StoredConnection(ConnectionSettings settings, byte[] password) {}
