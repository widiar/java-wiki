package local.dms.service.identity;

import local.dms.repository.identity.AccountRepository;

import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

import java.nio.CharBuffer;
import java.util.Arrays;

/** Creates the first ADMIN account from the terminal ({@code --provision}, see DmsApplication). */
public record ProvisionService(AccountRepository db) {
    /** Asks for username and password, then wipes the password chars from memory. */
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

    /** Validates and stores the account; returns false when the username already exists. */
    boolean create(String username, CharSequence password) {
        if (username.isBlank()
                || username.length() > 80
                || password.chars().allMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("Nama pengguna atau kata sandi tidak valid.");
        }
        var encoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        return db.provision(username.strip(), encoder.encode(password)) == 1;
    }
}
