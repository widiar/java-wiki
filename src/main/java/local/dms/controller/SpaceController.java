package local.dms.controller;

import local.dms.domain.dto.CreateSpace;
import local.dms.domain.entity.Space;
import local.dms.service.SpaceService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/spaces")
public record SpaceController(SpaceService service) {
    @GetMapping
    public List<Space> list() {
        return service.list();
    }

    @PostMapping
    public Space create(@RequestBody CreateSpace input) {
        return service.create(input);
    }
}
