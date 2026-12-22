package local.dms.domain.dto.calendar;

import java.time.LocalDate;

/**
 * New status of a support/implementation event: "" (scheduled), "done", "canceled", "resched" or
 * "tbd" (rescheduled, new date unknown). {@code start}/{@code end} are only used by "resched".
 */
public record EventStatus(String status, String note, LocalDate start, LocalDate end) {}
