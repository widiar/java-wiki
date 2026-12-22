package local.dms.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;

class GuestAccessTest extends SessionTestSupport {
    @Test
    void permitsOnlyPublicReadRoutes() throws Exception {
        // This filter-only fixture has no public controller, so permitted requests reach MVC's 404.
        mvc.perform(get("/api/public/pages/1")).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/calendar")).andExpect(status().isNotFound());
        mvc.perform(post("/api/public/calendar").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/calendar/event/1").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/calendar/event/1/status").with(csrf()))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/calendar/event/1").with(csrf()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/pages/1")).andExpect(status().isUnauthorized());
        for (var path : new String[] {"event", "config", "wfh", "freeze"}) {
            mvc.perform(get("/api/calendar/" + path)).andExpect(status().isUnauthorized());
        }
        mvc.perform(get("/api/trash")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/images/abc")).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/graphs/7")).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/graphs")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/public/pages/1").with(csrf())).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyAdminsAndKlaCanExport() throws Exception {
        var kla = login("kla");
        var admin = login();
        mvc.perform(get("/api/public/export/sources")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/public/export/sources").session(kla))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/public/calendar").session(kla)).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/resolve")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/spaces/trash/1").session(kla).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(get("/api/spaces/trash").session(kla)).andExpect(status().isForbidden());
        mvc.perform(post("/api/spaces/1/restore").session(kla).with(csrf()))
                .andExpect(status().isForbidden());
        for (String restricted :
                new String[] {
                    "/api/users",
                    "/api/pages",
                    "/api/calendar/config",
                    "/api/export/connections",
                    "/api/graphs",
                    "/api/problems"
                }) {
            mvc.perform(get(restricted).session(kla)).andExpect(status().isForbidden());
            mvc.perform(post(restricted).session(kla).with(csrf()))
                    .andExpect(status().isForbidden());
            mvc.perform(get(restricted).session(admin)).andExpect(status().isNotFound());
        }
        for (String action : new String[] {"columns", "preview", "csv", "xlsx"}) {
            String path = "/api/public/export/" + action;
            mvc.perform(post(path)).andExpect(status().isForbidden());
            mvc.perform(post(path).with(csrf())).andExpect(status().isUnauthorized());
            mvc.perform(post(path).session(kla).with(csrf())).andExpect(status().isNotFound());
            mvc.perform(post(path).session(admin).with(csrf())).andExpect(status().isNotFound());
        }
        String path = "/api/export/connections";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(post(path).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(delete(path + "/1").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post(path).session(login())).andExpect(status().isForbidden());
    }

    @Test
    void writeRoutesRequireBothMembershipAndCsrf() throws Exception {
        var session = login();
        for (var path :
                new String[] {
                    "/api/pages",
                    "/api/spaces",
                    "/api/trash/1/restore",
                    "/api/graphs",
                    "/api/calendar/groups",
                    "/api/calendar/holidays",
                    "/api/calendar/config",
                    "/api/calendar/event",
                    "/api/calendar/piket/import",
                    "/api/calendar/piket/pics",
                    "/api/problems",
                    "/api/problems/import/preview",
                    "/api/problems/import"
                }) {
            mvc.perform(post(path).with(csrf())).andExpect(status().isUnauthorized());
            mvc.perform(post(path).session(session)).andExpect(status().isForbidden());
        }
        mvc.perform(put("/api/spaces/1").with(csrf())).andExpect(status().isUnauthorized());
        for (var path : new String[] {"/api/spaces/1/icon", "/api/pages/1/icon"}) {
            mvc.perform(put(path).with(csrf())).andExpect(status().isUnauthorized());
            mvc.perform(put(path).session(login("kla")).with(csrf())).andExpect(status().isForbidden());
        }
        mvc.perform(delete("/api/spaces/1").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/spaces/1").session(session)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/spaces/1").session(session)).andExpect(status().isForbidden());
        mvc.perform(put("/api/pages/0").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/pages/0").session(session)).andExpect(status().isForbidden());
        mvc.perform(put("/api/pages/1").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/trash/1").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/graphs")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/problems")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/problems/1").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/problems/1").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/problems/import/preview").session(login("kla")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/problems/import").session(login("kla")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/calendar/piket/import").session(login("kla")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/calendar/piket/pics").session(login("kla")).with(csrf()))
                .andExpect(status().isForbidden());
    }
}
