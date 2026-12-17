package local.dms.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class LogoutTest extends SessionTestSupport {
    @Test
    void csrfProtectedLogoutInvalidatesSession() throws Exception {
        mvc.perform(post("/api/login")).andExpect(status().isForbidden());
        var session = login();
        mvc.perform(post("/api/logout").session(session)).andExpect(status().isForbidden());
        assertFalse(session.isInvalid());
        mvc.perform(post("/api/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent());
        assertTrue(session.isInvalid());
        mvc.perform(get("/api/session")).andExpect(status().isUnauthorized());
    }
}
