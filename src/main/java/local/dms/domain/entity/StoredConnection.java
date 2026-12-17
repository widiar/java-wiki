package local.dms.domain.entity;

import local.dms.domain.dto.ConnectionSettings;

public record StoredConnection(ConnectionSettings settings, byte[] password) {}
