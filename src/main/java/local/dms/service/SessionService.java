package local.dms.service;

import local.dms.domain.dto.PasswordChange;
import local.dms.repository.AccountRepository;
import local.dms.security.AccountPrincipal;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@org.springframework.stereotype.Service
public record SessionService(AccountRepository db, PasswordEncoder encoder) {

    public void change(AccountPrincipal user, PasswordChange input) {
        String password = input.password();
        if (password == null
                || password.isBlank()
                || password.strip().equalsIgnoreCase(user.getUsername())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (!user.mustChange) {
            String current = input.currentPassword();
            if (current == null || current.isBlank() || current.equals(password)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
            var account = db.credentials(user.getUsername());
            if (((Number) account.get("id")).longValue() != user.id
                    || ((Number) account.get("session_version")).longValue() != user.version) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
            if (!encoder.matches(current, (String) account.get("password_hash"))) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT);
            }
        }
        if (db.changePassword(encoder.encode(password), user.id, user.version, user.mustChange) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
