package local.dms.controller;

import local.dms.domain.dto.GraphPlayback;
import local.dms.service.PublicGraphService;

import org.springframework.web.bind.annotation.*;

@RestController
public record PublicGraphController(PublicGraphService service) {
    @GetMapping("/api/public/graphs/{id}")
    public GraphPlayback read(@PathVariable long id) {
        return service.read(id);
    }
}
