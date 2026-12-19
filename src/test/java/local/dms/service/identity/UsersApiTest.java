package local.dms.service.identity;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.domain.dto.identity.EditUser;
import local.dms.domain.dto.identity.UserAccount;
import local.dms.repository.identity.AccountRepository;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

class UsersApiTest {
    private final JdbcTemplate db = mock(JdbcTemplate.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final UsersService api = spy(new UsersService(new AccountRepository(db), encoder));
    private final UserAccount owner = new UserAccount(1, "Owner", "owner", "ADMIN", true, false, 0);

    @Test
    void initialPasswordIsHashedAndMustChange() {
        when(encoder.encode("reader")).thenReturn("encoded");
        when(db.update(
                        contains("must_change"),
                        eq("Reader"),
                        eq("reader"),
                        eq("KLA"),
                        eq(true),
                        eq("encoded")))
                .thenReturn(1);
        api.create(new EditUser("Reader", " reader ", "KLA", true, false, 0));
        verify(encoder).encode("reader");
        assertThrows(
                IllegalArgumentException.class,
                () -> new EditUser("Reader", "reader", "OTHER", true, false, 0));
        assertThrows(
                IllegalArgumentException.class,
                () -> new EditUser("Reader", "reader", "GUEST", true, false, 0));
    }

    @Test
    void cannotDisableDemoteOrResetLastReadyAdmin() {
        var pending = new UserAccount(2, "Pending", "pending", "ADMIN", true, true, 0);
        var disabled = new UserAccount(3, "Disabled", "disabled", "ADMIN", false, false, 0);
        doReturn(List.of(owner, pending, disabled)).when(api).list();
        for (var change :
                List.of(
                        new EditUser("Owner", "owner", "KLA", true, false, 0),
                        new EditUser("Owner", "owner", "ADMIN", false, false, 0),
                        new EditUser("Owner", "owner", "ADMIN", true, true, 0))) {
            assertEquals(
                    422,
                    assertThrows(ResponseStatusException.class, () -> api.update(1, change))
                            .getStatusCode()
                            .value());
        }
        verifyNoInteractions(encoder);
    }

    @Test
    void resetUsesUpdatedUsernameAndRejectsStaleEdits() {
        doReturn(List.of(owner, new UserAccount(2, "User", "old", "ADMIN", true, false, 2)))
                .when(api)
                .list();
        assertEquals(
                409,
                assertThrows(
                                ResponseStatusException.class,
                                () ->
                                        api.update(
                                                2,
                                                new EditUser("User", "new", "KLA", true, true, 1)))
                        .getStatusCode()
                        .value());
        when(encoder.encode("new")).thenReturn("encoded");
        api.update(2, new EditUser("User", "new", "KLA", true, true, 2));
        verify(db)
                .update(
                        contains("session_version=session_version+1"),
                        eq("User"),
                        eq("new"),
                        eq("KLA"),
                        eq(true),
                        eq(true),
                        eq("encoded"),
                        eq(2L));
    }
}
