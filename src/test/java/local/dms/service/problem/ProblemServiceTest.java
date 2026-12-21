package local.dms.service.problem;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.domain.dto.problem.ProblemImportCandidate;
import local.dms.domain.dto.problem.ProblemImportRequest;
import local.dms.domain.dto.problem.ProblemImportRequest.Decision;
import local.dms.domain.dto.problem.ProblemStep;
import local.dms.domain.dto.problem.SaveProblem;
import local.dms.domain.entity.Image;
import local.dms.repository.problem.ProblemRepository;
import local.dms.repository.problem.ProblemRepository.ProblemRow;
import local.dms.service.image.ImageService;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.security.Principal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

class ProblemServiceTest {
    final ProblemRepository db = mock(ProblemRepository.class);
    final ImageService images = mock(ImageService.class);
    final JsonMapper json = new JsonMapper();
    final ProblemService service = new ProblemService(db, images, json);
    final Principal admin = () -> "admin";

    @Test
    void resolvesDraftImagesAndLinksThemToProblem() {
        var img1 = new ImageService.Upload(new Image(UUID.randomUUID(), "image/png"), new byte[] {1});
        var img2 = new ImageService.Upload(new Image(UUID.randomUUID(), "image/png"), new byte[] {2});
        var drafts = Map.of("draft-1", img1, "draft-2", img2);
        var input =
                new SaveProblem(
                        LocalDate.parse("2026-12-18"),
                        "  EBS NPE  ",
                        " EBS ",
                        "Detail problem",
                        List.of("draft-1"),
                        " IGN ",
                        List.of(new ProblemStep("Cek Kibana", List.of("draft-2"))));

        when(db.insert(any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(42L);
        when(db.find(42L))
                .thenReturn(
                        Optional.of(
                                new ProblemRow(
                                        42L,
                                        input.date(),
                                        "EBS NPE",
                                        "EBS",
                                        "Detail problem",
                                        json.writeValueAsString(List.of(img1.image().id().toString())),
                                        "IGN",
                                        json.writeValueAsString(
                                                List.of(
                                                        new ProblemStep(
                                                                "Cek Kibana",
                                                                List.of(img2.image().id().toString())))),
                                        "admin",
                                        Instant.now())));

        var saved = service.create(input, drafts, admin);
        assertEquals(42L, saved.id());
        assertEquals("EBS NPE", saved.title());
        assertEquals(List.of(img1.image().id().toString()), saved.explanationImages());
        verify(images).store(img1);
        verify(images).store(img2);
        verify(db).clearImages(42L);
        verify(db).linkImage(42L, img1.image().id());
        verify(db).linkImage(42L, img2.image().id());
    }

    @Test
    void rejectsSvgDraftsAndEmptyTitle() {
        var noTitle =
                new SaveProblem(
                        LocalDate.parse("2026-12-18"),
                        "   ",
                        "EBS",
                        "desc",
                        List.of(),
                        "IGN",
                        List.of());
        assertThrows(ResponseStatusException.class, () -> service.create(noTitle, Map.of(), admin));

        var svgDraft =
                new SaveProblem(
                        LocalDate.parse("2026-12-18"),
                        "Valid",
                        "EBS",
                        "desc",
                        List.of("draft-svg-1"),
                        "IGN",
                        List.of());
        assertThrows(ResponseStatusException.class, () -> service.create(svgDraft, Map.of(), admin));
        verifyNoInteractions(db);
    }

    @Test
    void previewsConflictsCaseInsensitivelyAndFlagsInFileDuplicatesAndImages() {
        String imgId = UUID.randomUUID().toString();
        when(db.list())
                .thenReturn(
                        List.of(
                                new ProblemRow(
                                        7L,
                                        LocalDate.parse("2026-12-18"),
                                        "Error Backout EBS",
                                        "EBS",
                                        "Penjelasan lama",
                                        json.writeValueAsString(List.of(imgId)),
                                        "IGN",
                                        json.writeValueAsString(List.of(new ProblemStep("Step 1", List.of()))),
                                        "admin",
                                        Instant.now())));

        var c1 =
                new ProblemImportCandidate(
                        3,
                        LocalDate.parse("2026-12-18"),
                        "  error backout ebs ",
                        "EBS",
                        "Penjelasan baru",
                        "MAW",
                        List.of("A", "B"));
        var c2 =
                new ProblemImportCandidate(
                        5,
                        LocalDate.parse("2026-12-19"),
                        "Batch Timeout",
                        "Batch",
                        "desc",
                        "IVE",
                        List.of("Restart"));
        var dup =
                new ProblemImportCandidate(
                        6,
                        LocalDate.parse("2026-12-19"),
                        "batch timeout",
                        "Batch",
                        "desc2",
                        "IVE",
                        List.of("Retry"));

        var preview = service.previewImport(List.of(c1, c2, dup));
        assertEquals(1, preview.readyCount());
        assertEquals(1, preview.conflicts().size());
        assertEquals(1, preview.duplicatesInFile().size());
        assertTrue(preview.conflicts().getFirst().existingHasImages());
        assertEquals(2, preview.conflicts().getFirst().incomingStepCount());
        assertEquals(5, preview.duplicatesInFile().getFirst().firstRowIndex());
    }

    @Test
    void appliesImportRespectingSkipUpdateAndRejectsUnreviewedConflict() {
        var existingRow =
                new ProblemRow(
                        7L,
                        LocalDate.parse("2026-12-18"),
                        "Error Backout EBS",
                        "EBS",
                        "Lama",
                        "[]",
                        "IGN",
                        "[]",
                        "admin",
                        Instant.now());
        when(db.list()).thenReturn(List.of(existingRow));

        var conflict =
                new ProblemImportCandidate(
                        3,
                        LocalDate.parse("2026-12-18"),
                        "error backout ebs",
                        "EBS",
                        "Baru",
                        "MAW",
                        List.of("Step baru"));
        var fresh =
                new ProblemImportCandidate(
                        4,
                        LocalDate.parse("2026-12-19"),
                        "Fresh Problem",
                        "DB",
                        "desc",
                        "IVE",
                        List.of("Fix"));

        // Missing decision for conflicting row -> 409 Conflict
        var unreviewed = new ProblemImportRequest(List.of(conflict, fresh), List.of());
        var ex =
                assertThrows(
                        ResponseStatusException.class, () -> service.applyImport(unreviewed, admin));
        assertEquals(409, ex.getStatusCode().value());

        // Skip conflict
        var skippedRes =
                service.applyImport(
                        new ProblemImportRequest(
                                List.of(conflict, fresh), List.of(new Decision(3, "skip"))),
                        admin);
        assertEquals(1, skippedRes.inserted());
        assertEquals(0, skippedRes.updated());
        assertEquals(1, skippedRes.skipped());
        verify(db, never()).clearImages(7L);

        // Update conflict
        var updatedRes =
                service.applyImport(
                        new ProblemImportRequest(
                                List.of(conflict), List.of(new Decision(3, "update"))),
                        admin);
        assertEquals(0, updatedRes.inserted());
        assertEquals(1, updatedRes.updated());
        assertEquals(0, updatedRes.skipped());
        verify(db).clearImages(7L);
    }
}
