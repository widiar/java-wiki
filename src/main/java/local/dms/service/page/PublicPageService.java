package local.dms.service.page;

import local.dms.domain.dto.page.PublicPage;
import local.dms.domain.dto.page.PublicPageItem;
import local.dms.repository.page.PageRepository;
import local.dms.util.page.PublicTree;
import local.dms.util.page.ReaderDocument;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Read-only page access for guests: only live PUBLIC pages, with sensitive content stripped. */
@org.springframework.stereotype.Service
public record PublicPageService(PageRepository db) {

    /** Sidebar tree of public pages (private pages hidden, their public children lifted up). */
    public java.util.List<PublicPageItem> tree() {
        return PublicTree.project(db.publicTree());
    }

    public long resolve(String space, String slug) {
        return PageService.resolve(db, space, slug, true);
    }

    /** A public page projected through ReaderDocument (blurred text and credentials removed). */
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
