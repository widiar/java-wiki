package local.dms.domain.dto;

import java.time.LocalDate;
import java.util.List;

public record HolidayImport(int version, int startYear, int endYear, List<Holiday> holidays) {
    public record Holiday(LocalDate date, String name) {}
}
