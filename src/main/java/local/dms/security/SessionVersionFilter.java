package local.dms.security;

import jakarta.servlet.*;
import jakarta.servlet.http.*;

import local.dms.repository.identity.AccountRepository;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Ends sessions whose account changed after login.
 *
 * <p>Any edit to an account (password, role, enabled flag, reset) bumps its {@code
 * session_version}. On each request this filter checks that the principal still matches the row;
 * if not, it clears the security context and invalidates the session, so the request continues as
 * a guest and protected endpoints answer 401.
 */
public final class SessionVersionFilter extends OncePerRequestFilter {
    private final AccountRepository db;

    public SessionVersionFilter(AccountRepository db) {
        this.db = db;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null
                && auth.getPrincipal() instanceof AccountPrincipal account
                && !db.active(account.id, account.version, account.role, account.mustChange)) {
            SecurityContextHolder.clearContext();
            var session = request.getSession(false);
            if (session != null) session.invalidate();
        }
        chain.doFilter(request, response);
    }
}
