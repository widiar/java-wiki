package local.dms.controller.calendar;

import local.dms.domain.dto.calendar.CalendarInfo;
import local.dms.domain.dto.calendar.CalendarSettings;
import local.dms.domain.dto.calendar.CalendarView;
import local.dms.domain.dto.calendar.HolidayImport;
import local.dms.domain.dto.calendar.WfhGroups;
import local.dms.service.calendar.CalendarService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
public record CalendarController(CalendarService service) {
    @GetMapping("/api/calendar/config")
    public CalendarInfo info() {
        return service.info();
    }

    @PostMapping("/api/calendar/config")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void configure(@RequestBody CalendarSettings settings) {
        service.configure(settings);
    }

    @PostMapping("/api/calendar/holidays")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void importHolidays(@RequestBody HolidayImport input) {
        service.importHolidays(input);
    }

    @PostMapping("/api/calendar/groups")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveGroups(@RequestBody WfhGroups groups) {
        service.saveGroups(groups);
    }

    @GetMapping("/api/public/calendar")
    public CalendarView calendar() {
        return service.calendar();
    }
}
