package local.dms.service;

import local.dms.domain.dto.CreatePage;
import local.dms.domain.dto.MovePage;
import local.dms.domain.dto.PageDetails;
import local.dms.domain.dto.PageItem;
import local.dms.domain.dto.SavePage;
import local.dms.repository.PageRepository;
import local.dms.util.DocumentValidator;
import local.dms.util.Infrastructure;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@org.springframework.stereotype.Service
public class PageService {
    private final PageRepository db;

    private final ImageService images;
    private static final JsonMapper JSON = new JsonMapper();

    @org.springframework.beans.factory.annotation.Value("${DMS_INFRA_KEY:${DMS_EXPORT_KEY:}}")
    private String infrastructureKey = "";

    public PageService(PageRepository db, ImageService images) {
        this.images = images;
        this.db = db;
    }

    static String title(String value) {
        if (value == null || value.isBlank() || value.length() > 240) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return value.strip();
    }

    @Transactional
    public long create(CreatePage input, Principal user) {
        PageTree.lockSpace(db, input.space());
        PageTree.checkParent(db, input.space(), input.parent());
        String title = title(input.title());
        String slug = Slugs.forPage(db, input.space(), title, null);
        db.clearRedirect(input.space(), slug);
        return db.create(input, title, slug, user.getName());
    }

    @Transactional
    public void move(long id, MovePage target) {
        long source = PageTree.lockPageSpace(db, id, target.space());
        long space = target.space() == null ? source : target.space();
        PageTree.checkParent(db, space, target.parent());
        if (target.parent() != null && db.isAncestor(id, target.parent())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        var order = PageTree.insertBefore(db.siblings(space, target.parent()), id, target.before());
        if (source != space) {
            // Include deleted descendants so restoring them cannot create a cross-space parent.
            for (var page : db.branch(source, id)) {
                String slug = Slugs.forPage(db, space, page.title(), page.id());
                db.redirect(source, page.slug(), page.id());
                db.clearRedirect(space, slug);
                db.transfer(page.id(), space, slug);
            }
        }
        if (db.reparent(id, space, target.parent()) != 1) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        db.orderPages(order);
    }

    public List<PageItem> list() {
        return db.list();
    }

    /** The active page for a space and page slug, following slugs from earlier titles. */
    static long resolve(PageRepository db, String space, String slug, boolean publicOnly) {
        return db.resolve(space, slug, publicOnly).stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public long resolve(String space, String slug) {
        return resolve(db, space, slug, false);
    }

    public PageDetails get(long id) {
        var page = db.find(id).stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!page.content().contains("infrastructure")) return page;
        var doc = JSON.readTree(page.content());
        Infrastructure.transform(doc, id, infrastructureKey, false);
        return new PageDetails(id, page.title(), doc.toString(), page.author(), page.modified(), page.visibility());
    }

    @Transactional
    public PageDetails save(
            long id, SavePage input, Map<String, MultipartFile> files, Principal user) {
        if (id == 0 && !"PUBLIC".equals(input.visibility())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        DocumentValidator.validate(input.content());
        if (input.modified() == null
                || !("PUBLIC".equals(input.visibility()) || "PRIVATE".equals(input.visibility()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        String title = title(input.title());
        String slug = id == 0 ? "home" : rename(id, title);
        Map<String, UUID> refs = new HashMap<>();
        resolveImages(input.content(), files, refs);
        Infrastructure.transform(input.content(), id, infrastructureKey, true);
        if (db.save(id, input, title, slug, user.getName()) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        GraphReferences.replace(db, id, input.content());
        db.clearImages(id);
        for (UUID asset : new java.util.HashSet<>(refs.values())) {
            db.linkImage(id, asset);
        }
        return get(id);
    }

    /** The page slug for a title; a changed slug keeps the old one as a redirect. */
    private String rename(long id, String title) {
        long space = PageTree.lockPageSpace(db, id);
        var current =
                db.currentSlug(id).stream()
                        .findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String old = (String) current.get("slug");
        if (title.equals(current.get("title"))) return old;
        String slug = Slugs.forPage(db, space, title, id);
        if (slug.equals(old)) return slug;
        db.clearRedirect(space, slug);
        db.redirect(space, old, id);
        return slug;
    }

    private void resolveImages(
            JsonNode node, Map<String, MultipartFile> files, Map<String, UUID> refs) {
        if (java.util.Set.of("image", "diagram").contains(node.path("type").asString(""))) {
            DocumentValidator.require(node.path("attrs").isObject());
            resolveImage((ObjectNode) node.get("attrs"), files, refs);
            if ("diagram".equals(node.path("type").asString(""))) {
                for (JsonNode page : node.path("attrs").path("pages")) {
                    resolveImage((ObjectNode) page, files, refs);
                }
            }
        }
        for (JsonNode child : node.path("content")) resolveImages(child, files, refs);
    }

    private void resolveImage(
            ObjectNode attrs, Map<String, MultipartFile> files, Map<String, UUID> refs) {
        String key = attrs.path("id").asString("");
        UUID image =
                refs.computeIfAbsent(
                        key,
                        value -> {
                            if (value.startsWith("draft-")) {
                                MultipartFile file = files.get(value);
                                DocumentValidator.require(file != null);
                                try {
                                    return images.save(file.getBytes()).id();
                                } catch (IOException failure) {
                                    throw new UncheckedIOException(failure);
                                }
                            }
                            DocumentValidator.require(
                                    value.matches("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}"));
                            UUID stored = UUID.fromString(value);
                            DocumentValidator.require(!db.lockImage(stored).isEmpty());
                            return stored;
                        });
        attrs.put("id", image.toString());
    }
}
