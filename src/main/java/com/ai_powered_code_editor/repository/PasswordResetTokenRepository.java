package com.ai_powered_code_editor.repository;

import com.ai_powered_code_editor.entity.PasswordResetToken;
import java.time.Instant;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {
    // Internal use: pass only the securely computed token hash.
    Optional<PasswordResetToken> findByTokenHash(String tokenHash);
    boolean existsByUser_IdAndUsedAtIsNullAndExpiresAtAfter(UUID owner, Instant now);

    @Query("select t.user.id from PasswordResetToken t where t.tokenHash = :hash")
    Optional<UUID> findOwnerId(@Param("hash") String tokenHash);

    // Lock the user first with UserRepository.lockById, then lock this token.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select t from PasswordResetToken t
            where t.tokenHash = :hash and t.user.id = :owner
            """)
    Optional<PasswordResetToken> lockByTokenHashAndOwner(
            @Param("hash") String tokenHash, @Param("owner") UUID userId);

    // Invalidate unused tokens after successful password reset, within same transaction.
    @Modifying(flushAutomatically = true)
    @Query("""
           update PasswordResetToken t set t.usedAt = :now, t.updatedAt = :now, t.updatedBy = 'SYSTEM'
           where t.user.id = :owner and t.usedAt is null
           """)
    int invalidateUnusedTokens(@Param("owner") UUID userId, @Param("now") Instant now);
}
