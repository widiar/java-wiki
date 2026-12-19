package local.dms.domain.dto.export;

import java.sql.*;
import java.util.*;

public record ExportFilter(String field, String operator, String value, FilterJoin join) {
    public ExportFilter(String field, String operator, String value) {
        this(field, operator, value, null);
    }
}
