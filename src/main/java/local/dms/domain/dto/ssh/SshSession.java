package local.dms.domain.dto.ssh;

import java.util.UUID;

public record SshSession(UUID id, String name, String host, int port, String username, boolean savedPassword) {}
