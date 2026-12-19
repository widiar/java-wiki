package local.dms.controller.export;

import local.dms.domain.dto.export.ConnectionConfig;
import local.dms.domain.dto.export.ExportSource;
import local.dms.domain.dto.export.SaveConnection;
import local.dms.service.export.ExportConnectionService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.*;
import java.sql.*;
import java.util.*;

import javax.crypto.spec.*;

@RestController
public record ExportConnectionController(ExportConnectionService service) {
    @GetMapping("/api/public/export/sources")
    public List<ExportSource> sources() {
        return service.sources();
    }

    @GetMapping("/api/export/connections")
    public List<ConnectionConfig> configurations() {
        return service.configurations();
    }

    @PostMapping("/api/export/connections")
    public UUID save(@RequestBody SaveConnection request) {
        return service.save(request);
    }

    @DeleteMapping("/api/export/connections/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable UUID id) {
        service.remove(id);
    }
}
