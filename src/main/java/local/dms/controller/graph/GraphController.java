package local.dms.controller.graph;

import local.dms.domain.dto.graph.GraphDetails;
import local.dms.domain.dto.graph.GraphItem;
import local.dms.domain.dto.graph.SaveGraph;
import local.dms.service.graph.GraphService;

import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/graphs")
public record GraphController(GraphService service) {
    @PostMapping
    public GraphDetails create(@RequestBody SaveGraph input, Principal member) {
        return service.create(input, member);
    }

    @GetMapping
    public java.util.List<GraphItem> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public GraphDetails get(@PathVariable long id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    public GraphDetails update(
            @PathVariable long id, @RequestBody SaveGraph input, Principal member) {
        return service.update(id, input, member);
    }
}
