package local.dms.domain.dto;

import java.sql.*;
import java.util.*;

public record ExportPlan(String sql, List<String> values) {}
