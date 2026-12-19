package local.dms.service.identity;

import local.dms.domain.dto.identity.EditUser;
import local.dms.domain.dto.identity.UserAccount;
import local.dms.repository.identity.AccountRepository;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Admin-side account management (list, create, edit). */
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

    /** New accounts start with the username as password and must change it at first login. */
    public void create(EditUser e) {
        int added = db.create(e, encoder.encode(e.username()));
        if (added == 0) throw new ResponseStatusException(HttpStatus.CONFLICT);
    }

    /**
     * Edits an account with optimistic locking on {@code version}.
     *
     * <p>Refuses (422) any edit that would leave no enabled, non-pending ADMIN. A reset, or a rename
     * of an account that is still pending, sets the password back to the new username.
     */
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
