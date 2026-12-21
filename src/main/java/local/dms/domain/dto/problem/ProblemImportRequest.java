package local.dms.domain.dto.problem;

import java.util.List;

public record ProblemImportRequest(List<ProblemImportCandidate> items, List<Decision> decisions) {
    public record Decision(int rowIndex, String action) {}
}
