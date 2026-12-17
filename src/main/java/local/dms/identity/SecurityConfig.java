package local.dms.identity;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@ConditionalOnWebApplication
class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        return Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    UserDetailsService accounts(JdbcTemplate db) {
        return name -> {
            try {
                String hash = db.queryForObject("SELECT password_hash FROM wiki.dms_account WHERE username = ?",
                        String.class, name);
                return User.withUsername(name).password(hash).roles("MEMBER").build();
            } catch (EmptyResultDataAccessException missing) {
                throw new UsernameNotFoundException("Akun tidak ditemukan");
            }
        };
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/index.html", "/assets/**", "/api/health", "/api/csrf").permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/public/export/sources").permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/public/export/columns",
                                "/api/public/export/preview", "/api/public/export/csv", "/api/public/export/xlsx").permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/public/calendar", "/api/public/graphs/{id}", "/api/images/{id}", "/api/public/pages", "/api/public/pages/{id}").permitAll()
                        .anyRequest().authenticated())
                .headers(headers -> headers
                        .frameOptions(frame -> frame.disable())
                        .addHeaderWriter((request, response) -> {
                            boolean diagram = request.getRequestURI().equals(request.getContextPath() + "/drawio/index.html");
                            response.setHeader("X-Frame-Options", diagram ? "SAMEORIGIN" : "DENY");
                        }))
                .requestCache(cache -> cache.disable())
                .exceptionHandling(errors -> errors.authenticationEntryPoint((req, res, ex) -> res.setStatus(401)))
                .formLogin(form -> form.loginProcessingUrl("/api/login")
                        .successHandler((req, res, user) -> res.setStatus(204))
                        .failureHandler((req, res, ex) -> res.setStatus(401)))
                .logout(logout -> logout.logoutUrl("/api/logout")
                        .logoutSuccessHandler((req, res, auth) -> res.setStatus(204)))
                .build();
    }
}
