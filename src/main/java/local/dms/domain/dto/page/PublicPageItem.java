package local.dms.domain.dto.page;

import java.util.*;

public record PublicPageItem(
        long id,
        long space,
        String spaceName,
        Long parent,
        String title,
        String slug,
        String spaceSlug,
        String icon,
        String spaceIcon) {}
