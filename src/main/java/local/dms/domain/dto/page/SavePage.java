package local.dms.domain.dto.page;


import tools.jackson.databind.JsonNode;

import java.time.Instant;

public record SavePage(String title, JsonNode content, Instant modified, String visibility) {}
