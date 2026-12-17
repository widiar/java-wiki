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
        if (!user.mustChange
                || password == null
                || password.isBlank()
                || password.strip().equalsIgnoreCase(user.getUsername())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (db.changePassword(encoder.encode(password), user.id, user.version) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
