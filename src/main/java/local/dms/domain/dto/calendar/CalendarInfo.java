package local.dms.domain.dto.calendar;

import java.util.*;

public record CalendarInfo(CalendarSettings settings, List<Integer> holidayYears) {}
