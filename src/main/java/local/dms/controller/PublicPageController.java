package local.dms.controller;

import local.dms.domain.dto.PublicPage;
import local.dms.domain.dto.PublicPageItem;
import local.dms.service.PublicPageService;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/public")
public record PublicPageController(PublicPageService service) {
    @GetMapping("/pages")
    public java.util.List<PublicPageItem> tree() {
        return service.tree();
    }

    @GetMapping("/resolve")
    public long resolve(@RequestParam String space, @RequestParam String slug) {
        return service.resolve(space, slug);
    }

    @GetMapping("/pages/{id}")
    public PublicPage page(@PathVariable long id) {
        return service.page(id);
    }
}
