package local.dms.identity;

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

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringJUnitWebConfig(SessionTestSupport.Web.class)
abstract class SessionTestSupport {
    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfig.class, SessionApi.class})
    static class Web {
        @Bean
        JdbcTemplate db() {
            var jdbc = mock(JdbcTemplate.class);
            String hash = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode("test-only");
            when(jdbc.queryForObject(anyString(), eq(String.class), eq("satu"))).thenReturn(hash);
            return jdbc;
        }
    }

    MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext web) {
        mvc = MockMvcBuilders.webAppContextSetup(web).apply(springSecurity()).build();
    }

    MockHttpSession login() throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/login").with(csrf())
                        .param("username", "satu").param("password", "test-only"))
                .andExpect(status().isNoContent()).andReturn().getRequest().getSession(false);
    }

}

class LoginTest extends SessionTestSupport {
    @Test
    void sessionIdentifiesOnlyAuthenticatedUser() throws Exception {
        mvc.perform(get("/api/csrf")).andExpect(status().isOk()).andExpect(jsonPath("$.token").isString());
        mvc.perform(get("/api/session")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/login").with(csrf()).param("username", "satu").param("password", "wrong"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/session").session(login()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("satu"));
    }
}
