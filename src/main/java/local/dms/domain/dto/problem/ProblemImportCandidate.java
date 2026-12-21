package local.dms.domain.dto.problem;

import java.time.LocalDate;
import java.util.List;

public record ProblemImportCandidate(
        int rowIndex,
        LocalDate date,
        String title,
        String category,
        String explanation,
        String pic,
        List<String> steps) {}
