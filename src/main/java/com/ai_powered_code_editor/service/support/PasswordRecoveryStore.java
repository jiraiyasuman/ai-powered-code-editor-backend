package com.ai_powered_code_editor.service.support;

import com.ai_powered_code_editor.cache.ServiceCache;
import com.ai_powered_code_editor.entity.PasswordResetToken;
import com.ai_powered_code_editor.entity.User;
import com.ai_powered_code_editor.repository.PasswordResetTokenRepository;
import com.ai_powered_code_editor.repository.UserRepository;
import com.ai_powered_code_editor.security.RefreshSecrets;
import com.ai_powered_code_editor.security.RecoveryTokenCipher;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordRecoveryStore {
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final PasswordResetTokenRepository resets;
    private final RefreshSecrets secrets;
    private final RecoveryTokenCipher cipher;
    private final PasswordEncoder passwords;
    private final SessionRevoker revoker;
    private final ServiceCache cache;
    private final long ttlMinutes;

    public PasswordRecoveryStore(JdbcTemplate jdbc, UserRepository users,
            PasswordResetTokenRepository resets, RefreshSecrets secrets, RecoveryTokenCipher cipher,
            PasswordEncoder passwords, SessionRevoker revoker, ServiceCache cache,
            @Value("${app.password-reset.ttl-minutes:15}") long ttlMinutes) {
        if (ttlMinutes < 5 || ttlMinutes > 30) throw new IllegalArgumentException("Reset TTL must be 5–30 minutes");
        this.jdbc = jdbc; this.users = users; this.resets = resets; this.secrets = secrets;
        this.cipher = cipher; this.passwords = passwords; this.revoker = revoker;
        this.cache = cache; this.ttlMinutes = ttlMinutes;
    }

    // Same path for existing, disabled and unknown accounts. No SMTP or user lookup on HTTP thread.
    @Transactional
    public void enqueue(String email) {
        jdbc.update("""
                INSERT INTO password_recovery_requests(email, requested_at) VALUES (?, CURRENT_TIMESTAMP)
                ON CONFLICT (email) DO NOTHING
                """, email);
    }

    // Multiple app instances may process requests without claiming the same row.
    @Transactional
    public boolean prepareNext() {
        var requests = jdbc.query("""
                SELECT email, requested_at FROM password_recovery_requests
                ORDER BY requested_at LIMIT 1 FOR UPDATE SKIP LOCKED
                """, (rs, n) -> new RequestRow(rs.getString(1), rs.getTimestamp(2).toInstant()));
        if (requests.isEmpty()) return false;
        RequestRow request = requests.get(0);
        jdbc.update("DELETE FROM password_recovery_requests WHERE email = ?", request.email());
        if (request.requestedAt().isBefore(Instant.now().minusSeconds(600))) return true;
        Optional<User> account = users.lockByEmail(request.email()).filter(User::isEnabled);
        if (account.isEmpty()) return true;

        User user = account.get();
        Instant now = Instant.now();
        // Do not invalidate a valid link just because somebody requests another one.
        if (resets.existsByUser_IdAndUsedAtIsNullAndExpiresAtAfter(user.getId(), now)) return true;

        String raw = secrets.generate();
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash(secrets.hash(raw));
        token.setExpiresAt(now.plusSeconds(ttlMinutes * 60));
        resets.saveAndFlush(token);
        jdbc.update("""
                INSERT INTO password_recovery_mail(token_id, recipient, encrypted_token, available_at)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP)
                """, token.getId(), user.getEmail(), cipher.encrypt(token.getId(), raw));
        return true;
    }

    @Transactional
    public void consume(String raw, String newPassword) {
        String hash;
        try {
            hash = secrets.hash(raw);
        } catch (BadCredentialsException e) {
            throw invalid();
        }
        UUID owner = resets.findOwnerId(hash).orElseThrow(this::invalid);
        // Same lock acquisition order as JWT login, logout, refresh and change password.
        User user = users.lockById(owner).filter(User::isEnabled).orElseThrow(this::invalid);
        PasswordResetToken token = resets.lockByTokenHashAndOwner(hash, owner).orElseThrow(this::invalid);
        Instant now = Instant.now();
        if (token.getUsedAt() != null || !token.getExpiresAt().isAfter(now)) throw invalid();
        String encoded = passwords.encode(newPassword);
        revoker.revokeAll(owner); // Redis family blacklist first; failure aborts SQL transaction.
        token.setUsedAt(Instant.now());
        user.setPasswordHash(encoded);
        resets.invalidateUnusedTokens(owner, Instant.now());
        cache.changed(owner); // Existing transaction-aware owner cache invalidation.
    }

    // A short transaction leases one eligible delivery. Do not hold a DB transaction across SMTP.
    @Transactional
    public Optional<MailClaim> claimNext() {
        UUID claimId = UUID.randomUUID();
        var rows = jdbc.query("""
                SELECT m.token_id, m.recipient, m.encrypted_token, t.expires_at, m.attempts
                FROM password_recovery_mail m
                JOIN password_reset_tokens t ON t.id = m.token_id
                JOIN users u ON u.id = t.user_id
                WHERE m.available_at <= CURRENT_TIMESTAMP
                  AND (m.lease_until IS NULL OR m.lease_until <= CURRENT_TIMESTAMP)
                  AND m.attempts < 3 AND t.used_at IS NULL
                  AND t.expires_at > CURRENT_TIMESTAMP AND u.enabled = true AND u.email = m.recipient
                ORDER BY m.available_at LIMIT 1 FOR UPDATE OF m SKIP LOCKED
                """, (rs, n) -> new MailClaim(rs.getObject(1, UUID.class), claimId, rs.getString(2),
                        rs.getString(3), rs.getTimestamp(4).toInstant(), rs.getInt(5) + 1));
        if (rows.isEmpty()) return Optional.empty();
        MailClaim claim = rows.get(0);
        jdbc.update("""
                UPDATE password_recovery_mail SET claim_id = ?, attempts = ?,
                lease_until = CURRENT_TIMESTAMP + INTERVAL '2 minutes' WHERE token_id = ?
                """, claim.claimId(), claim.attempts(), claim.tokenId());
        return Optional.of(claim);
    }

    @Transactional
    public void markSent(MailClaim claim) {
        jdbc.update("DELETE FROM password_recovery_mail WHERE token_id = ? AND claim_id = ?",
                claim.tokenId(), claim.claimId());
    }

    @Transactional
    public void markFailed(MailClaim claim) {
        if (claim.attempts() >= 3 || !claim.expiresAt().isAfter(Instant.now())) {
            markSent(claim); // Already inside transaction; remove permanently failed mail.
        } else {
            long delay = claim.attempts() == 1 ? 10 : 30;
            jdbc.update("""
                    UPDATE password_recovery_mail SET claim_id = NULL, lease_until = NULL, available_at = ?
                    WHERE token_id = ? AND claim_id = ?
                    """, Timestamp.from(Instant.now().plusSeconds(delay)), claim.tokenId(), claim.claimId());
        }
    }

    @Transactional
    public void cleanup() {
        jdbc.update("""
                DELETE FROM password_recovery_mail m USING password_reset_tokens t, users u
                WHERE m.token_id = t.id AND t.user_id = u.id
                  AND (t.used_at IS NOT NULL OR t.expires_at <= CURRENT_TIMESTAMP
                    OR u.enabled = false OR u.email <> m.recipient
                    OR (m.attempts >= 3 AND m.lease_until <= CURRENT_TIMESTAMP))
                """);
    }

    private BadCredentialsException invalid() {
        return new BadCredentialsException("Invalid or expired reset token");
    }

    private record RequestRow(String email, Instant requestedAt) {
        @Override public String toString() { return "RequestRow[redacted]"; }
    }
    public record MailClaim(UUID tokenId, UUID claimId, String recipient, String encryptedToken,
                            Instant expiresAt, int attempts) {
        @Override public String toString() { return "MailClaim[redacted]"; }
    }
}
