package local.dms.domain.dto.export;

import java.security.*;
import java.sql.*;
import java.util.*;

import javax.crypto.spec.*;

public record ConnectionSettings(
        String name,
        String host,
        int port,
        String database,
        String schema,
        String username,
        boolean tls,
        List<String> tables) {}
