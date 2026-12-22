package local.dms.domain.dto.page;




public record PageItem(
        long id, long space, Long parent, String title, String slug, String spaceSlug, String icon) {}
