package local.dms.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;

class PasswordTest extends SessionTestSupport {
    @Test
    void blocksPendingAccessUntilPasswordChange() throws Exception {
        var session = login("pending");
        mvc.perform(get("/api/session").session(session))
                .andExpect(jsonPath("$.mustChange").value(true));
        mvc.perform(get("/api/users").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/public/calendar").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/public/export/sources").session(session))
                .andExpect(status().isForbidden());
        String url = "/api/account/password";
        mvc.perform(post(url).session(session)).andExpect(status().isForbidden());
        mvc.perform(
                        post(url)
                                .session(session)
                                .with(csrf())
                                .contentType("application/json")
                                .content("{\"password\":\"pending\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(
                        post(url)
                                .session(session)
                                .with(csrf())
                                .contentType("application/json")
                                .content("{\"password\":\"synthetic-only\"}"))
                .andExpect(status().isNoContent());
        assertTrue(session.isInvalid());
    }

    @Test
    void requiresCurrentPasswordForActiveAccountsAndInvalidatesSession() throws Exception {
        String url = "/api/account/password";
        mvc.perform(post(url).with(csrf())).andExpect(status().isUnauthorized());
        for (String name : java.util.List.of("satu", "kla")) {
            var session = login(name);
            mvc.perform(post(url).session(session)).andExpect(status().isForbidden());
            for (String body : java.util.List.of(
                    "{\"password\":\"new-test\"}",
                    "{\"currentPassword\":\"test-only\",\"password\":\"test-only\"}")) {
                mvc.perform(post(url).session(session).with(csrf()).contentType("application/json").content(body))
                        .andExpect(status().isBadRequest());
            }
            mvc.perform(post(url).session(session).with(csrf()).contentType("application/json")
                            .content("{\"currentPassword\":\"incorrect\",\"password\":\"new-test\"}"))
                    .andExpect(status().is(422));
            assertFalse(session.isInvalid());
            mvc.perform(post(url).session(session).with(csrf()).contentType("application/json")
                            .content("{\"currentPassword\":\"test-only\",\"password\":\"new-test\"}"))
                    .andExpect(status().isNoContent());
            assertTrue(session.isInvalid());
        }
    }

    @Test
    void disabledAndRevokedAccountsCannotAccessData() throws Exception {
        mvc.perform(
                        post("/api/login")
                                .with(csrf())
                                .param("username", "disabled")
                                .param("password", "test-only"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/pages").session(login("stale"))).andExpect(status().isUnauthorized());
    }
}
