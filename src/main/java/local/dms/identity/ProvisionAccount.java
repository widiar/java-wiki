package local.dms.identity;

import java.nio.CharBuffer;
import java.util.Arrays;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

public record ProvisionAccount(JdbcTemplate db) {
    public void prompt() {
        var terminal = System.console();
        if (terminal == null) {
            throw new IllegalStateException("Gunakan terminal interaktif.");
        }
        String username = terminal.readLine("Nama pengguna: ");
        char[] password = terminal.readPassword("Kata sandi: ");
        if (username == null || password == null) {
            return;
        }
        try {
            boolean created = create(username, CharBuffer.wrap(password));
            terminal.printf("%s%n", created ? "Akun dibuat." : "Nama pengguna sudah dipakai.");
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    boolean create(String username, CharSequence password) {
        if (username.isBlank() || username.length() > 80 || password.chars().allMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("Nama pengguna atau kata sandi tidak valid.");
        }
        var encoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        return db.update("""
                INSERT INTO wiki.dms_account (username, display_name, role, password_hash)
                VALUES (?, ?, 'ADMIN', ?) ON CONFLICT (username) DO NOTHING
                """, username.strip(), username.strip(), encoder.encode(password)) == 1;
    }
}
