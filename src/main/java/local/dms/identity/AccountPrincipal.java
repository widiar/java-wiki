package local.dms.identity;

import java.util.Map;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

final class AccountPrincipal extends User {
    final long id;
    final long version;
    final String role;
    final String name;
    final boolean mustChange;

    AccountPrincipal(String username, Map<String,Object> row) {
        super(username, (String) row.get("password_hash"), (boolean) row.get("enabled"), true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_" +
                        ((boolean) row.get("must_change") ? "PENDING" : row.get("role")))));
        id = ((Number) row.get("id")).longValue();
        version = ((Number) row.get("session_version")).longValue();
        role = (String) row.get("role");
        name = (String) row.get("display_name");
        mustChange = (boolean) row.get("must_change");
    }
}
