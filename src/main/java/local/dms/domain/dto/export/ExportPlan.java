package local.dms.domain.dto.export;

import java.sql.*;
import java.util.*;

public record ExportPlan(String sql, List<String> values) {}
