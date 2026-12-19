package local.dms.controller.graph;

import local.dms.domain.dto.graph.GraphPlayback;
import local.dms.service.graph.PublicGraphService;

import org.springframework.web.bind.annotation.*;

@RestController
public record PublicGraphController(PublicGraphService service) {
    @GetMapping("/api/public/graphs/{id}")
    public GraphPlayback read(@PathVariable long id) {
        return service.read(id);
    }
}
