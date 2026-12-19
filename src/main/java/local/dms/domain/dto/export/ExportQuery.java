package local.dms.domain.dto.export;

import java.sql.*;
import java.util.*;

public record ExportQuery(
        UUID source, String table, List<String> fields, List<ExportFilter> filters) {}
