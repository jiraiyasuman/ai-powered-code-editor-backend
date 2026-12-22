package com.ai_powered_code_editor.service.support;

import com.ai_powered_code_editor.cache.ServiceCache;
import com.ai_powered_code_editor.entity.PasswordResetToken;
import com.ai_powered_code_editor.entity.User;
import com.ai_powered_code_editor.repository.PasswordResetTokenRepository;
import com.ai_powered_code_editor.repository.UserRepository;
import com.ai_powered_code_editor.security.RecoveryTokenCipher;
import com.ai_powered_code_editor.security.RefreshSecrets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PasswordRecoveryStoreTest {
    private final UUID owner = UUID.randomUUID();
    private final UserRepository users = mock(UserRepository.class);
    private final PasswordResetTokenRepository resets = mock(PasswordResetTokenRepository.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final SessionRevoker revoker = mock(SessionRevoker.class);
    private final ServiceCache cache = mock(ServiceCache.class);
    private final RefreshSecrets secrets = new RefreshSecrets();
    private final String raw = secrets.generate();
    private final User user = new User();
    private final PasswordResetToken token = new PasswordResetToken();
    private final PasswordRecoveryStore store = new PasswordRecoveryStore(mock(JdbcTemplate.class),
            users, resets, secrets, new RecoveryTokenCipher(Base64.getEncoder().encodeToString(new byte[32])),
            passwords, revoker, cache, 15);

    @BeforeEach void setup() {
        user.setId(owner);
        user.setPasswordHash("old-hash");
        token.setExpiresAt(Instant.now().plusSeconds(600));
        when(resets.findOwnerId(secrets.hash(raw))).thenReturn(Optional.of(owner));
        when(users.lockById(owner)).thenReturn(Optional.of(user));
        when(resets.lockByTokenHashAndOwner(secrets.hash(raw), owner)).thenReturn(Optional.of(token));
        when(passwords.encode("new-password")).thenReturn("new-hash");
    }

    @Test void successfulResetConsumesTokenAndRevokesSessions() {
        store.consume(raw, "new-password");
        assertEquals("new-hash", user.getPasswordHash());
        assertNotNull(token.getUsedAt());
        verify(revoker).revokeAll(owner);
        verify(resets).invalidateUnusedTokens(eq(owner), any(Instant.class));
        verify(cache).changed(owner);
        assertThrows(BadCredentialsException.class, () -> store.consume(raw, "another-password"));
    }

    @Test void expiredTokenDoesNotChangePassword() {
        token.setExpiresAt(Instant.now().minusSeconds(1));
        assertThrows(BadCredentialsException.class, () -> store.consume(raw, "new-password"));
        assertEquals("old-hash", user.getPasswordHash());
        verifyNoInteractions(revoker, passwords, cache);
    }

    @Test void redisRevocationFailureDoesNotChangePassword() {
        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)).when(revoker).revokeAll(owner);
        assertThrows(ResponseStatusException.class, () -> store.consume(raw, "new-password"));
        assertNull(token.getUsedAt());
        assertEquals("old-hash", user.getPasswordHash());
        verifyNoInteractions(cache);
        verify(resets, never()).invalidateUnusedTokens(any(), any());
    }
}
