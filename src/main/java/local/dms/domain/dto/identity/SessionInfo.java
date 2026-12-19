package local.dms.domain.dto.identity;



public record SessionInfo(String username, String name, String role, boolean mustChange) {}
