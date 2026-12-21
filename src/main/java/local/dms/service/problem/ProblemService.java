package local.dms.service.problem;

import local.dms.domain.dto.problem.ProblemImportCandidate;
import local.dms.domain.dto.problem.ProblemImportPreview;
import local.dms.domain.dto.problem.ProblemImportPreview.Conflict;
import local.dms.domain.dto.problem.ProblemImportPreview.DuplicateInFile;
import local.dms.domain.dto.problem.ProblemImportRequest;
import local.dms.domain.dto.problem.ProblemImportResult;
import local.dms.domain.dto.problem.ProblemItem;
import local.dms.domain.dto.problem.ProblemStep;
import local.dms.domain.dto.problem.SaveProblem;
import local.dms.repository.problem.ProblemRepository;
import local.dms.repository.problem.ProblemRepository.ProblemRow;
import local.dms.service.image.ImageService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.security.Principal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class ProblemService {
    private static final String UUID_REGEX = "[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}";
    private final ProblemRepository db;
    private final ImageService images;
    private final JsonMapper json;

    public ProblemService(ProblemRepository db, ImageService images, JsonMapper json) {
        this.db = db;
        this.images = images;
        this.json = json;
    }

    static void require(boolean condition) {
        if (!condition) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }

    static String conflictKey(LocalDate date, String title) {
        return date + "\0" + title.strip().toLowerCase(Locale.ROOT);
    }

    private static void validDate(LocalDate date) {
        require(date != null && date.getYear() >= 1000 && date.getYear() <= 9998);
    }

    private static String cleanText(String value, int maxLength, boolean strip) {
        String text = value == null ? "" : (strip ? value.strip() : value);
        require(text.length() <= maxLength && text.indexOf(0) < 0);
        return text;
    }

    private ProblemItem toItem(ProblemRow row) {
        var explanationImages =
                List.of(json.readValue(row.explanationImagesJson(), String[].class));
        var steps = List.of(json.readValue(row.stepsJson(), ProblemStep[].class));
        return new ProblemItem(
                row.id(),
                row.date(),
                row.title(),
                row.category(),
                row.explanation(),
                explanationImages,
                row.pic(),
                steps,
                row.createdBy(),
                row.updatedAt().toString());
    }

    public List<ProblemItem> list() {
        return db.list().stream().map(this::toItem).toList();
    }

    private List<String> resolveImages(
            List<String> keys, Map<String, ImageService.Upload> drafts, Map<String, UUID> refs) {
        if (keys == null || keys.isEmpty()) return List.of();
        require(keys.size() <= 10);
        var resolved = new ArrayList<String>(keys.size());
        for (String raw : keys) {
            require(raw != null && !raw.isBlank() && !raw.startsWith("draft-svg-"));
            UUID id =
                    refs.computeIfAbsent(
                            raw,
                            key -> {
                                if (key.startsWith("draft-")) {
                                    var upload = drafts.get(key);
                                    require(upload != null);
                                    images.store(upload);
                                    return upload.image().id();
                                }
                                require(key.matches(UUID_REGEX));
                                UUID stored = UUID.fromString(key);
                                require(!db.lockImage(stored).isEmpty());
                                return stored;
                            });
            resolved.add(id.toString());
        }
        return resolved;
    }

    private record ValidatedSave(
            LocalDate date,
            String title,
            String category,
            String explanation,
            String explanationImagesJson,
            String pic,
            String stepsJson,
            Map<String, UUID> refs) {}

    private ValidatedSave prepareSave(SaveProblem input, Map<String, ImageService.Upload> drafts) {
        require(input != null);
        validDate(input.date());
        String title = cleanText(input.title(), 500, true);
        require(!title.isEmpty());
        String category = cleanText(input.category(), 120, true);
        String explanation = cleanText(input.explanation(), 50_000, false);
        String pic = cleanText(input.pic(), 120, true);
        var refs = new HashMap<String, UUID>();
        var explanationImages = resolveImages(input.explanationImages(), drafts, refs);
        var inputSteps = input.steps() == null ? List.<ProblemStep>of() : input.steps();
        require(inputSteps.size() <= 100);
        var resolvedSteps = new ArrayList<ProblemStep>(inputSteps.size());
        for (var step : inputSteps) {
            require(step != null && step.text() != null);
            String stepText = cleanText(step.text(), 20_000, false);
            var stepImages = resolveImages(step.images(), drafts, refs);
            require(!stepText.isBlank() || !stepImages.isEmpty());
            resolvedSteps.add(new ProblemStep(stepText, stepImages));
        }
        return new ValidatedSave(
                input.date(),
                title,
                category,
                explanation,
                json.writeValueAsString(explanationImages),
                pic,
                json.writeValueAsString(resolvedSteps),
                refs);
    }

    private void syncImageLinks(long problemId, Map<String, UUID> refs) {
        db.clearImages(problemId);
        for (UUID imageId : new HashSet<>(refs.values())) {
            db.linkImage(problemId, imageId);
        }
    }

    @Transactional
    public ProblemItem create(
            SaveProblem input, Map<String, ImageService.Upload> drafts, Principal user) {
        var prepared = prepareSave(input, drafts);
        String author = user == null ? "" : user.getName();
        long id =
                db.insert(
                        prepared.date(),
                        prepared.title(),
                        prepared.category(),
                        prepared.explanation(),
                        prepared.explanationImagesJson(),
                        prepared.pic(),
                        prepared.stepsJson(),
                        author);
        syncImageLinks(id, prepared.refs());
        return db.find(id).map(this::toItem).orElseThrow();
    }

    @Transactional
    public ProblemItem update(long id, SaveProblem input, Map<String, ImageService.Upload> drafts) {
        if (db.find(id).isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var prepared = prepareSave(input, drafts);
        if (db.update(
                        id,
                        prepared.date(),
                        prepared.title(),
                        prepared.category(),
                        prepared.explanation(),
                        prepared.explanationImagesJson(),
                        prepared.pic(),
                        prepared.stepsJson())
                != 1) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        syncImageLinks(id, prepared.refs());
        return db.find(id).map(this::toItem).orElseThrow();
    }

    @Transactional
    public void delete(long id) {
        if (db.delete(id) != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private record CleanCandidate(
            int rowIndex,
            LocalDate date,
            String title,
            String category,
            String explanation,
            String pic,
            List<ProblemStep> steps) {}

    private List<CleanCandidate> validateCandidates(List<ProblemImportCandidate> items) {
        require(items != null && !items.isEmpty());
        var rowIndexes = new HashSet<Integer>();
        var result = new ArrayList<CleanCandidate>(items.size());
        for (var item : items) {
            require(item != null && item.rowIndex() > 0 && rowIndexes.add(item.rowIndex()));
            validDate(item.date());
            String title = cleanText(item.title(), 500, true);
            require(!title.isEmpty());
            String category = cleanText(item.category(), 120, true);
            String explanation = cleanText(item.explanation(), 50_000, false);
            String pic = cleanText(item.pic(), 120, true);
            require(item.steps() != null && item.steps().size() <= 100);
            var steps = new ArrayList<ProblemStep>(item.steps().size());
            for (String raw : item.steps()) {
                require(raw != null);
                String text = cleanText(raw, 20_000, false);
                if (!text.isBlank()) steps.add(new ProblemStep(text, List.of()));
            }
            result.add(
                    new CleanCandidate(
                            item.rowIndex(), item.date(), title, category, explanation, pic, steps));
        }
        return result;
    }

    private Map<String, ProblemItem> existingByKey() {
        var map = new HashMap<String, ProblemItem>();
        for (var row : db.list()) {
            var item = toItem(row);
            map.putIfAbsent(conflictKey(item.date(), item.title()), item);
        }
        return map;
    }

    public ProblemImportPreview previewImport(List<ProblemImportCandidate> items) {
        var cleaned = validateCandidates(items);
        var existing = existingByKey();
        var seenInFile = new HashMap<String, Integer>();
        var duplicates = new ArrayList<DuplicateInFile>();
        var conflicts = new ArrayList<Conflict>();
        int ready = 0;

        for (var item : cleaned) {
            String key = conflictKey(item.date(), item.title());
            Integer firstRow = seenInFile.putIfAbsent(key, item.rowIndex());
            if (firstRow != null) {
                duplicates.add(
                        new DuplicateInFile(item.rowIndex(), firstRow, item.date(), item.title()));
                continue;
            }
            var match = existing.get(key);
            if (match != null) {
                boolean hasImages =
                        !match.explanationImages().isEmpty()
                                || match.steps().stream().anyMatch(s -> !s.images().isEmpty());
                conflicts.add(
                        new Conflict(
                                item.rowIndex(),
                                match.id(),
                                item.date(),
                                item.title(),
                                match.category(),
                                item.category(),
                                match.pic(),
                                item.pic(),
                                match.steps().size(),
                                item.steps().size(),
                                hasImages,
                                match.explanation(),
                                item.explanation()));
            } else {
                ready++;
            }
        }
        return new ProblemImportPreview(ready, conflicts, duplicates);
    }

    @Transactional
    public ProblemImportResult applyImport(ProblemImportRequest request, Principal user) {
        require(request != null);
        var cleaned = validateCandidates(request.items());
        var decisionMap = new HashMap<Integer, String>();
        if (request.decisions() != null) {
            for (var decision : request.decisions()) {
                require(decision != null && decision.action() != null);
                require("skip".equals(decision.action()) || "update".equals(decision.action()));
                require(decisionMap.putIfAbsent(decision.rowIndex(), decision.action()) == null);
            }
        }
        var seen = new HashSet<String>();
        for (var item : cleaned) {
            require(seen.add(conflictKey(item.date(), item.title())));
        }
        var existing = existingByKey();
        String author = user == null ? "" : user.getName();
        int inserted = 0;
        int updated = 0;
        int skipped = 0;
        String emptyImages = "[]";
        for (var item : cleaned) {
            String key = conflictKey(item.date(), item.title());
            var match = existing.get(key);
            if (match != null) {
                String action = decisionMap.get(item.rowIndex());
                if (action == null) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT);
                }
                if ("skip".equals(action)) {
                    skipped++;
                } else {
                    db.update(
                            match.id(),
                            item.date(),
                            item.title(),
                            item.category(),
                            item.explanation(),
                            emptyImages,
                            item.pic(),
                            json.writeValueAsString(item.steps()));
                    db.clearImages(match.id());
                    updated++;
                }
            } else {
                db.insert(
                        item.date(),
                        item.title(),
                        item.category(),
                        item.explanation(),
                        emptyImages,
                        item.pic(),
                        json.writeValueAsString(item.steps()),
                        author);
                inserted++;
            }
        }
        return new ProblemImportResult(inserted, updated, skipped);
    }
}
