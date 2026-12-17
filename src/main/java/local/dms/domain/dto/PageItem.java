package local.dms.domain.dto;




public record PageItem(
        long id, long space, Long parent, String title, String slug, String spaceSlug) {}
