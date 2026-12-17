package local.dms.service;

import local.dms.domain.dto.EditUser;
import local.dms.domain.dto.UserAccount;
import local.dms.repository.AccountRepository;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@org.springframework.stereotype.Service
public class UsersService {
    private final AccountRepository db;
    private final PasswordEncoder encoder;

    public UsersService(AccountRepository db, PasswordEncoder encoder) {
        this.db = db;
        this.encoder = encoder;
    }

    public List<UserAccount> list() {
        return db.list();
    }

    public void create(EditUser e) {
        int added = db.create(e, encoder.encode(e.username()));
        if (added == 0) throw new ResponseStatusException(HttpStatus.CONFLICT);
    }

    @org.springframework.transaction.annotation.Transactional
    public void update(long id, EditUser e) {
        // Serialize changes to the set of usable administrators.
        db.lockAccounts();
        var users = list();
        var old =
                users.stream()
                        .filter(u -> u.id() == id)
                        .findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (old.version() != e.version()) throw new ResponseStatusException(HttpStatus.CONFLICT);
        boolean pending = old.mustChange() || e.reset();
        if (old.enabled()
                && old.role().equals("ADMIN")
                && !old.mustChange()
                && (!e.enabled() || !e.role().equals("ADMIN") || pending)
                && users.stream()
                        .noneMatch(
                                u ->
                                        u.id() != id
                                                && u.enabled()
                                                && u.role().equals("ADMIN")
                                                && !u.mustChange())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT);
        }
        boolean reset = e.reset() || old.mustChange() && !old.username().equals(e.username());
        try {
            db.update(id, e, pending, reset ? encoder.encode(e.username()) : null);
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
