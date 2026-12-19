package local.dms.domain.dto.export;

import java.security.*;
import java.sql.*;
import java.util.*;

import javax.crypto.spec.*;

public record SaveConnection(UUID id, ConnectionSettings settings, String password) {}
