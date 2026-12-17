package local.dms.domain.dto;

import tools.jackson.databind.JsonNode;

import java.time.Instant;

public record GraphDetails(long id, String name, JsonNode definition, Instant modified) {}
