package local.dms.service;

import local.dms.domain.dto.PublicPage;
import local.dms.domain.dto.PublicPageItem;
import local.dms.repository.PageRepository;
import local.dms.util.PublicTree;
import local.dms.util.ReaderDocument;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@org.springframework.stereotype.Service
public record PublicPageService(PageRepository db) {

    public java.util.List<PublicPageItem> tree() {
        return PublicTree.project(db.publicTree());
    }

    public long resolve(String space, String slug) {
        return PageService.resolve(db, space, slug, true);
    }

    public PublicPage page(long id) {
        return db.publicPage(id).stream()
                .map(
                        page ->
                                new PublicPage(
                                        page.id(),
                                        page.title(),
                                        ReaderDocument.project(page.content())))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
