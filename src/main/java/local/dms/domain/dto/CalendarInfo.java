package local.dms.domain.dto;

import java.util.*;

public record CalendarInfo(CalendarSettings settings, List<Integer> holidayYears) {}
