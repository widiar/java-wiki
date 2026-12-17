package local.dms.identity;

import java.util.Map;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
record SessionApi(JdbcTemplate db, PasswordEncoder encoder) {
    @GetMapping("/api/csrf")
    Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken(), "header", token.getHeaderName());
    }

    record Session(String username, String name, String role, boolean mustChange) {}
    @GetMapping("/api/session")
    Session session(@AuthenticationPrincipal AccountPrincipal user) {
        return new Session(user.getUsername(),user.name,user.role,user.mustChange);
    }

    record Change(String password) {}
    @PostMapping("/api/account/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void change(@AuthenticationPrincipal AccountPrincipal user, @RequestBody Change input, HttpSession session) {
        String password = input.password();
        if (!user.mustChange || password == null || password.isBlank() || password.strip().equalsIgnoreCase(user.getUsername())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (db.update("""
                UPDATE wiki.dms_account SET password_hash=?, must_change=false, session_version=session_version+1
                WHERE id=? AND session_version=? AND must_change AND enabled
                """,encoder.encode(password),user.id,user.version) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        SecurityContextHolder.clearContext();
        session.invalidate();
    }
}
