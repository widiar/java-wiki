package local.dms.domain.dto.problem;

import java.time.LocalDate;
import java.util.List;

public record ProblemImportPreview(
        int readyCount, List<Conflict> conflicts, List<DuplicateInFile> duplicatesInFile) {
    public record Conflict(
            int rowIndex,
            long existingId,
            LocalDate date,
            String title,
            String existingCategory,
            String incomingCategory,
            String existingPic,
            String incomingPic,
            int existingStepCount,
            int incomingStepCount,
            boolean existingHasImages,
            String existingExplanation,
            String incomingExplanation) {}

    public record DuplicateInFile(int rowIndex, int firstRowIndex, LocalDate date, String title) {}
}
