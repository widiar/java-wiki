package local.dms.domain.dto.problem;

import java.time.LocalDate;
import java.util.List;

public record SaveProblem(
        LocalDate date,
        String title,
        String category,
        String explanation,
        List<String> explanationImages,
        String pic,
        List<ProblemStep> steps) {}
