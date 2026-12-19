package local.dms.service.identity;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import local.dms.repository.identity.AccountRepository;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

class ProvisionTest {
    @Test
    void storesOnlySaltedHashesAndRejectsDuplicates() {
        var db = mock(JdbcTemplate.class);
        var hash = ArgumentCaptor.forClass(String.class);
        when(db.update(anyString(), anyString(), anyString(), hash.capture())).thenReturn(1, 1, 0);
        var accounts = new ProvisionService(new AccountRepository(db));
        assertTrue(accounts.create("satu", "test-only-password"));
        assertTrue(accounts.create("dua", "test-only-password"));
        assertFalse(accounts.create("satu", "new-test-password"));
        var encoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        assertTrue(encoder.matches("test-only-password", hash.getAllValues().getFirst()));
        assertNotEquals(hash.getAllValues().getFirst(), hash.getAllValues().get(1));
        assertThrows(
                IllegalArgumentException.class, () -> accounts.create("", "test-only-password"));
        assertThrows(IllegalArgumentException.class, () -> accounts.create("satu", ""));
    }
}
