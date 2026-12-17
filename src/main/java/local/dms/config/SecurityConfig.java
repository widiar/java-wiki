package local.dms.config;

import local.dms.repository.AccountRepository;
import local.dms.security.AccountPrincipal;
import local.dms.security.SessionVersionFilter;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

@Configuration
@ConditionalOnWebApplication
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        return Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    UserDetailsService accounts(AccountRepository db) {
        return name -> {
            try {
                return new AccountPrincipal(name, db.credentials(name));
            } catch (EmptyResultDataAccessException missing) {
                throw new UsernameNotFoundException("Akun tidak ditemukan");
            }
        };
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, AccountRepository db) throws Exception {
        return http.addFilterBefore(new SessionVersionFilter(db), AuthorizationFilter.class)
                .authorizeHttpRequests(
                        auth ->
                                auth.requestMatchers(
                                                "/",
                                                "/index.html",
                                                "/assets/**",
                                                "/api/health",
                                                "/api/csrf")
                                        .permitAll()
                                        .requestMatchers(
                                                org.springframework.http.HttpMethod.GET,
                                                "/api/public/export/sources")
                                        .hasAnyRole("ADMIN", "KLA")
                                        .requestMatchers(
                                                org.springframework.http.HttpMethod.POST,
                                                "/api/public/export/columns",
                                                "/api/public/export/preview",
                                                "/api/public/export/csv",
                                                "/api/public/export/xlsx")
                                        .hasAnyRole("ADMIN", "KLA")
                                        .requestMatchers(
                                                org.springframework.http.HttpMethod.GET,
                                                "/api/public/calendar",
                                                "/api/public/resolve",
                                                "/api/public/graphs/{id}",
                                                "/api/images/{id}",
                                                "/api/public/pages",
                                                "/api/public/pages/{id}")
                                        .hasAnyRole("ANONYMOUS", "KLA", "ADMIN")
                                        .requestMatchers("/api/session", "/api/account/password")
                                        .authenticated()
                                        .anyRequest()
                                        .hasRole("ADMIN"))
                .headers(
                        headers ->
                                headers.frameOptions(frame -> frame.disable())
                                        .addHeaderWriter(
                                                (request, response) -> {
                                                    boolean diagram =
                                                            request.getRequestURI()
                                                                    .equals(
                                                                            request.getContextPath()
                                                                                    + "/drawio/index.html");
                                                    response.setHeader(
                                                            "X-Frame-Options",
                                                            diagram ? "SAMEORIGIN" : "DENY");
                                                }))
                .requestCache(cache -> cache.disable())
                .exceptionHandling(
                        errors ->
                                errors.authenticationEntryPoint(
                                        (req, res, ex) -> res.setStatus(401)))
                .formLogin(
                        form ->
                                form.loginProcessingUrl("/api/login")
                                        .successHandler((req, res, user) -> res.setStatus(204))
                                        .failureHandler((req, res, ex) -> res.setStatus(401)))
                .logout(
                        logout ->
                                logout.logoutUrl("/api/logout")
                                        .logoutSuccessHandler(
                                                (req, res, auth) -> res.setStatus(204)))
                .build();
    }
}
