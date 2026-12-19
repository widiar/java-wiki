package local.dms.domain.dto.graph;

import tools.jackson.databind.JsonNode;

import java.time.Instant;

public record SaveGraph(
        String name, JsonNode definition, Instant modified, boolean confirmPublic) {}
