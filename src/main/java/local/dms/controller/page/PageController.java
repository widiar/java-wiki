package local.dms.controller.page;

import local.dms.domain.dto.page.CreatePage;
import local.dms.domain.dto.page.MovePage;
import local.dms.domain.dto.page.PageDetails;
import local.dms.domain.dto.page.PageItem;
import local.dms.domain.dto.page.SavePage;
import local.dms.domain.dto.page.SidebarIcon;
import local.dms.service.image.ImageService;
import local.dms.service.page.PageService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pages")
public record PageController(PageService service, ImageService images) {
    @PostMapping
    public long create(@RequestBody CreatePage input, Principal user) {
        return service.create(input, user);
    }

    @PostMapping("/{id}/move")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void move(@PathVariable long id, @RequestBody MovePage target) {
        service.move(id, target);
    }

    @PutMapping("/{id}/icon")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void icon(@PathVariable long id, @RequestBody SidebarIcon input) {
        service.icon(id, input);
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
            Principal user)
            throws IOException {
        // Decode uploads here, outside PageService.save's transaction: decoding is slow and the
        // transaction holds the space lock and a pool connection.
        var drafts = new HashMap<String, ImageService.Upload>();
        for (var entry : files.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith("draft-")) continue;
            byte[] bytes = entry.getValue().getBytes();
            drafts.put(key, key.startsWith("draft-svg-") ? images.prepareDiagramSvg(bytes) : images.prepare(bytes));
        }
        return service.save(id, input, drafts, user);
    }
}
