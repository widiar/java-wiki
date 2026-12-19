package local.dms.domain.dto;

// savePassword false clears the stored password; true with a blank password keeps the stored one.
public record SaveSshSession(
        String name, String host, int port, String username, boolean savePassword, String password) {}
