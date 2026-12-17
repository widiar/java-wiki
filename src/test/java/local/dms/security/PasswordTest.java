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
