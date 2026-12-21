package local.dms.domain.dto.calendar;

import java.time.LocalDate;

public record PiketEntry(
        LocalDate start, LocalDate end, Integer weekNo, String pic1, String pic2, String pic3) {}
