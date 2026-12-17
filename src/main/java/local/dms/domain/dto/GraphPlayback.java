package local.dms.domain.dto;


import tools.jackson.databind.JsonNode;

public record GraphPlayback(long id, String name, JsonNode definition) {}
