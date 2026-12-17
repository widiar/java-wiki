package local.dms.identity;

import java.io.IOException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

final class SessionVersionFilter extends OncePerRequestFilter {
    private final JdbcTemplate db;
    SessionVersionFilter(JdbcTemplate db) { this.db = db; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AccountPrincipal account &&
                !Boolean.TRUE.equals(db.queryForObject("""
                    SELECT EXISTS(SELECT 1 FROM wiki.dms_account
                    WHERE id=? AND enabled AND session_version=? AND role=? AND must_change=?)
                    """, Boolean.class,account.id,account.version,account.role,account.mustChange))) {
            SecurityContextHolder.clearContext();
            var session = request.getSession(false);
            if (session != null) session.invalidate();
        }
        chain.doFilter(request,response);
    }
}
