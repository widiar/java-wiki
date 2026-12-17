package local.dms.domain.dto;

import java.sql.*;
import java.util.*;

public record ExportQuery(
        UUID source, String table, List<String> fields, List<ExportFilter> filters) {}
