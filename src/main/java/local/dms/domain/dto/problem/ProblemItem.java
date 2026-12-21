package local.dms.domain.dto.problem;

import java.time.LocalDate;
import java.util.List;

public record ProblemItem(
        long id,
        LocalDate date,
        String title,
        String category,
        String explanation,
        List<String> explanationImages,
        String pic,
        List<ProblemStep> steps,
        String createdBy,
        String updatedAt) {}
