package local.dms.security;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.List;
import java.util.Map;

/**
 * Signed-in account kept in the HTTP session.
 *
 * <p>Built from a {@code wiki.dms_account} row. An account that must still change its initial
 * password gets the single authority {@code ROLE_PENDING} instead of its real role, so it can only
 * reach the endpoints SecurityConfig opens to every authenticated user. {@link #version} is the
 * row's {@code session_version} at login time; see {@link SessionVersionFilter}.
 */
public final class AccountPrincipal extends User {
    public final long id;
    public final long version;
    public final String role;
    public final String name;
    public final boolean mustChange;

    public AccountPrincipal(String username, Map<String, Object> row) {
        super(
                username,
                (String) row.get("password_hash"),
                (boolean) row.get("enabled"),
                true,
                true,
                true,
                List.of(
                        new SimpleGrantedAuthority(
                                "ROLE_"
                                        + ((boolean) row.get("must_change")
                                                ? "PENDING"
                                                : row.get("role")))));
        id = ((Number) row.get("id")).longValue();
        version = ((Number) row.get("session_version")).longValue();
        role = (String) row.get("role");
        name = (String) row.get("display_name");
        mustChange = (boolean) row.get("must_change");
    }
}
