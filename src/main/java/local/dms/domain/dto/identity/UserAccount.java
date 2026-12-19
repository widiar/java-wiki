package local.dms.domain.dto.identity;



public record UserAccount(
        long id,
        String name,
        String username,
        String role,
        boolean enabled,
        boolean mustChange,
        long version) {}
