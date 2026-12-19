package local.dms.controller.export;

import jakarta.servlet.http.HttpServletResponse;

import local.dms.domain.dto.export.ExportQuery;
import local.dms.service.export.ExportService;

import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.sql.*;
import java.util.*;

@RestController
@RequestMapping("/api/public/export")
public record ExportController(ExportService service) {
    @PostMapping("/{action:columns|preview|csv|xlsx}")
    public Object execute(
            @PathVariable String action,
            @RequestBody ExportQuery query,
            HttpServletResponse response)
            throws IOException {
        return service.execute(action, query, response);
    }
}
