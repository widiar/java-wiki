package local.dms.controller.identity;

import jakarta.servlet.http.HttpSession;

import local.dms.domain.dto.identity.PasswordChange;
import local.dms.domain.dto.identity.SessionInfo;
import local.dms.security.AccountPrincipal;
import local.dms.service.identity.SessionService;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public record SessionController(SessionService service) {
    @GetMapping("/api/csrf")
    public Map<String, String> csrf(CsrfToken token) {

        return Map.of("token", token.getToken(), "header", token.getHeaderName());
    }

    @GetMapping("/api/session")
    public SessionInfo session(@AuthenticationPrincipal AccountPrincipal user) {

        return new SessionInfo(user.getUsername(), user.name, user.role, user.mustChange);
    }

    @PostMapping("/api/account/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(
            @AuthenticationPrincipal AccountPrincipal user,
            @RequestBody PasswordChange input,
            HttpSession session) {
        service.change(user, input);
        SecurityContextHolder.clearContext();
        session.invalidate();
    }
}
