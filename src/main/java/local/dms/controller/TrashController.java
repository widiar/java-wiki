package local.dms.controller;

import local.dms.domain.dto.PurgeConfirmation;
import local.dms.domain.dto.TrashedPage;
import local.dms.service.TrashService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public record TrashController(TrashService service) {
    @GetMapping("/api/trash")
    public List<TrashedPage> trash() {
        return service.trash();
    }

    @DeleteMapping("/api/pages/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable long id) {
        service.remove(id);
    }

    @DeleteMapping("/api/trash/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void purge(@PathVariable long id, @RequestBody PurgeConfirmation confirmation) {
        service.purge(id, confirmation);
    }

    @PostMapping("/api/trash/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restore(@PathVariable long id) {
        service.restore(id);
    }
}
