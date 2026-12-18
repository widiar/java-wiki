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

    @GetMapping("/trash")
    public List<Space> trash() {
        return service.trash();
    }

    @PostMapping("/{id}/restore")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void restore(@PathVariable long id) {
        service.restore(id);
    }

    @PutMapping("/{id}")
    public Space rename(@PathVariable long id, @RequestBody CreateSpace input) {
        return service.rename(id, input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        service.delete(id);
    }

    @PostMapping
    public Space create(@RequestBody CreateSpace input) {
        return service.create(input);
    }
}
