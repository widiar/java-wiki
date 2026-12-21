package local.dms.controller.problem;

import local.dms.domain.dto.problem.ProblemImportCandidate;
import local.dms.domain.dto.problem.ProblemImportPreview;
import local.dms.domain.dto.problem.ProblemImportRequest;
import local.dms.domain.dto.problem.ProblemImportResult;
import local.dms.domain.dto.problem.ProblemItem;
import local.dms.domain.dto.problem.SaveProblem;
import local.dms.service.image.ImageService;
import local.dms.service.problem.ProblemService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/problems")
public record ProblemController(ProblemService service, ImageService images) {
    private Map<String, ImageService.Upload> prepareDrafts(Map<String, MultipartFile> files)
            throws IOException {
        var drafts = new HashMap<String, ImageService.Upload>();
        if (files == null) return drafts;
        for (var entry : files.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith("draft-")) continue;
            if (key.startsWith("draft-svg-")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
            drafts.put(key, images.prepare(entry.getValue().getBytes()));
        }
        return drafts;
    }

    @GetMapping
    public List<ProblemItem> list() {
        return service.list();
    }

    @PostMapping
    public ProblemItem create(
            @RequestPart("problem") SaveProblem input,
            @RequestParam Map<String, MultipartFile> files,
            Principal user)
            throws IOException {
        return service.create(input, prepareDrafts(files), user);
    }

    @PutMapping("/{id}")
    public ProblemItem update(
            @PathVariable long id,
            @RequestPart("problem") SaveProblem input,
            @RequestParam Map<String, MultipartFile> files)
            throws IOException {
        return service.update(id, input, prepareDrafts(files));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        service.delete(id);
    }

    @PostMapping("/import/preview")
    public ProblemImportPreview previewImport(@RequestBody List<ProblemImportCandidate> items) {
        return service.previewImport(items);
    }

    @PostMapping("/import")
    public ProblemImportResult applyImport(
            @RequestBody ProblemImportRequest request, Principal user) {
        return service.applyImport(request, user);
    }
}
