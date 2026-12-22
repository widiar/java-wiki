package local.dms.controller.calendar;

import local.dms.domain.dto.calendar.EventStatus;
import local.dms.domain.entity.CalendarEntry;
import local.dms.service.calendar.CalendarEventService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/calendar/event")
public record CalendarEventController(CalendarEventService service) {
    @GetMapping
    public List<CalendarEntry> events() {
        return service.events();
    }

    @PostMapping
    public long create(@RequestBody CalendarEntry entry) {
        return service.create(entry);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable long id, @RequestBody CalendarEntry entry) {
        service.update(id, entry);
    }

    @PutMapping("/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeStatus(@PathVariable long id, @RequestBody EventStatus status) {
        service.changeStatus(id, status);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        service.delete(id);
    }
}
