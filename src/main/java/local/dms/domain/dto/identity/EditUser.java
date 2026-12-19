package local.dms.domain.dto.identity;

import java.util.Set;

public record EditUser(
        String name, String username, String role, boolean enabled, boolean reset, long version) {
    public EditUser {
        if (name == null
                || name.isBlank()
                || name.length() > 160
                || username == null
                || username.isBlank()
                || username.length() > 80
                || role == null
                || !Set.of("ADMIN", "KLA").contains(role))
            throw new IllegalArgumentException("Invalid account");
        name = name.strip();
        username = username.strip();
    }
}
