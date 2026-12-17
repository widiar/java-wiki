package local.dms.identity;

import org.junit.jupiter.api.Test;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GuestAccessTest extends SessionTestSupport {
    @Test
    void permitsOnlyPublicReadRoutes() throws Exception {
        // This filter-only fixture has no public controller, so permitted requests reach MVC's 404.
        mvc.perform(get("/api/public/pages/1")).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/calendar")).andExpect(status().isNotFound());
        mvc.perform(post("/api/public/calendar").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/calendar/event/1").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/calendar/event/1").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/pages/1")).andExpect(status().isUnauthorized());
        for (var path : new String[]{"event","config","wfh","freeze"}) {
            mvc.perform(get("/api/calendar/" + path)).andExpect(status().isUnauthorized());
        }
        mvc.perform(get("/api/trash")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/images/abc")).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/graphs/7")).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/graphs")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/public/pages/1").with(csrf())).andExpect(status().isUnauthorized());
    }
    @Test
    void writeRoutesRequireBothMembershipAndCsrf() throws Exception {
        var session = login();
        for (var path : new String[]{"/api/pages", "/api/spaces", "/api/trash/1/restore", "/api/graphs", "/api/calendar/groups", "/api/calendar/config", "/api/calendar/event"}) {
            mvc.perform(post(path).with(csrf())).andExpect(status().isUnauthorized());
            mvc.perform(post(path).session(session)).andExpect(status().isForbidden());
        }
        mvc.perform(put("/api/pages/0").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/pages/0").session(session)).andExpect(status().isForbidden());
        mvc.perform(put("/api/pages/1").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/trash/1").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/graphs")).andExpect(status().isUnauthorized());
    }
}
