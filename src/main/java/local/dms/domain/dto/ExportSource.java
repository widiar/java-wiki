package local.dms.domain.dto;

import java.security.*;
import java.sql.*;
import java.util.*;

import javax.crypto.spec.*;

public record ExportSource(UUID id, String name) {}
