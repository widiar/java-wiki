package local.dms.domain.entity;

import java.util.*;

public record PageTreeRow(
        long id,
        long space,
        String spaceName,
        Long parent,
        String title,
        boolean visible,
        String slug,
        String spaceSlug,
        String icon,
        String spaceIcon) {}
