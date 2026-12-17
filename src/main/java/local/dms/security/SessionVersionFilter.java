package local.dms.security;

import jakarta.servlet.*;
import jakarta.servlet.http.*;

import local.dms.repository.AccountRepository;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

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
