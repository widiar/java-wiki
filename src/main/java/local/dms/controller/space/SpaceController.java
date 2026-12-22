package local.dms.controller.space;

import local.dms.domain.dto.page.SidebarIcon;
import local.dms.domain.dto.space.CreateSpace;
import local.dms.domain.entity.Space;
import local.dms.service.space.SpaceService;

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

    public record Position(Long before) {}

    @PostMapping("/{id}/move")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void move(@PathVariable long id, @RequestBody Position target) {
        service.move(id, target.before());
    }

    @PutMapping("/{id}")
    public Space rename(@PathVariable long id, @RequestBody CreateSpace input) {
        return service.rename(id, input);
    }

    @PutMapping("/{id}/icon")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void icon(@PathVariable long id, @RequestBody SidebarIcon input) {
        service.icon(id, input);
    }

    @DeleteMapping("/{id}")
    public SpaceService.Deletion delete(@PathVariable long id) {
        return service.delete(id);
    }

    @DeleteMapping("/trash/{id}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void purge(@PathVariable long id, @RequestBody CreateSpace confirmation) {
        service.purge(id, confirmation.name());
    }

    @PostMapping
    public Space create(@RequestBody CreateSpace input) {
        return service.create(input);
    }
}
