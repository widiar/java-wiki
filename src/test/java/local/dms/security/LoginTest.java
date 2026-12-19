package local.dms.security;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import local.dms.config.SecurityConfig;
import local.dms.controller.identity.SessionController;
import local.dms.repository.identity.AccountRepository;
import local.dms.service.identity.SessionService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@SpringJUnitWebConfig(SessionTestSupport.Web.class)
abstract class SessionTestSupport {
    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @Import({
        SecurityConfig.class,
        SessionController.class,
        SessionService.class,
        AccountRepository.class
    })
    static class Web implements WebMvcConfigurer {
        @Override
        public void addResourceHandlers(ResourceHandlerRegistry resources) {
            resources
                    .addResourceHandler("/drawio/**")
                    .addResourceLocations("classpath:/static/drawio/");
        }

        @Bean
        JdbcTemplate db() {
            var jdbc = mock(JdbcTemplate.class);
            String hash =
                    Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode("test-only");
            for (String name : java.util.List.of("satu", "kla", "pending", "disabled", "stale")) {
                when(jdbc.queryForMap(anyString(), eq(name)))
                        .thenReturn(
                                java.util.Map.of(
                                        "id",
                                        name.equals("stale") ? 9L : 1L,
                                        "display_name",
                                        name,
                                        "password_hash",
                                        hash,
                                        "role",
                                        name.equals("kla") ? "KLA" : "ADMIN",
                                        "session_version",
                                        0L,
                                        "enabled",
                                        !name.equals("disabled"),
                                        "must_change",
                                        name.equals("pending")));
            }
            when(jdbc.queryForObject(
                            anyString(),
                            eq(Boolean.class),
                            eq(1L),
                            eq(0L),
                            anyString(),
                            anyBoolean()))
                    .thenReturn(true);
            when(jdbc.update(contains("SET password_hash"), anyString(), eq(1L), eq(0L), anyBoolean()))
                    .thenReturn(1);
            return jdbc;
        }
    }

    MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext web) {
        mvc = MockMvcBuilders.webAppContextSetup(web).apply(springSecurity()).build();
    }

    MockHttpSession login() throws Exception {
        return login("satu");
    }

    MockHttpSession login(String username) throws Exception {
        return (MockHttpSession)
                mvc.perform(
                                post("/api/login")
                                        .with(csrf())
                                        .param("username", username)
                                        .param("password", "test-only"))
                        .andExpect(status().isNoContent())
                        .andReturn()
                        .getRequest()
                        .getSession(false);
    }
}

class LoginTest extends SessionTestSupport {
    @Test
    void signedInDiagramCanBeFramedOnlyByItsOwnOrigin() throws Exception {
        var session = login();
        mvc.perform(get("/drawio/index.html").session(session))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Frame-Options", "SAMEORIGIN"));
        mvc.perform(get("/api/session").session(session))
                .andExpect(header().string("X-Frame-Options", "DENY"));
        mvc.perform(get("/drawio/index.html")).andExpect(status().isUnauthorized());
    }

    @Test
    void sessionIdentifiesOnlyAuthenticatedUser() throws Exception {
        mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString());
        mvc.perform(get("/api/session")).andExpect(status().isUnauthorized());
        mvc.perform(
                        post("/api/login")
                                .with(csrf())
                                .param("username", "satu")
                                .param("password", "wrong"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/session").session(login()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("satu"));
    }
}
