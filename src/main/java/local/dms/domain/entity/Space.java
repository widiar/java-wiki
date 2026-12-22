package local.dms.domain.entity;

import org.springframework.web.bind.annotation.*;

public record Space(long id, String name, String slug, String icon) {}
