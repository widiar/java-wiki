package local.dms.controller;

import local.dms.domain.dto.CreatePage;
import local.dms.domain.dto.MovePage;
import local.dms.domain.dto.PageDetails;
import local.dms.domain.dto.PageItem;
import local.dms.domain.dto.SavePage;
import local.dms.service.PageService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pages")
public record PageController(PageService service) {
    @PostMapping
    public long create(@RequestBody CreatePage input, Principal user) {
        return service.create(input, user);
    }

    @PostMapping("/{id}/move")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void move(@PathVariable long id, @RequestBody MovePage target) {
        service.move(id, target);
    }

    @GetMapping
    public List<PageItem> list() {
        return service.list();
    }

    @GetMapping("/resolve")
    public long resolve(@RequestParam String space, @RequestParam String slug) {
        return service.resolve(space, slug);
    }

    @GetMapping("/{id}")
    public PageDetails get(@PathVariable long id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    public PageDetails save(
            @PathVariable long id,
            @RequestPart("page") SavePage input,
            @RequestParam Map<String, MultipartFile> files,
            Principal user) {
        return service.save(id, input, files, user);
    }
}
