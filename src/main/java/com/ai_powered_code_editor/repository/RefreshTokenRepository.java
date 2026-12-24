package com.ai_powered_code_editor.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import com.ai_powered_code_editor.entity.RefreshToken;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Query("select r.user.id from RefreshToken r where r.tokenHash = :hash")
    Optional<UUID> findOwnerId(@Param("hash") String hash);

    // Earliest family record anchors the original login, not the latest rotation.
    @Query("select min(r.createdAt) from RefreshToken r where r.user.id = :owner and r.familyId = :family")
    Optional<Instant> findFamilyCreatedAt(@Param("owner") UUID owner, @Param("family") UUID family);

    @Modifying
    @Query("update RefreshToken r set r.revokedAt = :now, r.updatedAt = :now, r.updatedBy = 'SYSTEM' where r.user.id = :owner and r.familyId = :family and r.revokedAt is null")
    int revokeFamily(@Param("owner") UUID owner, @Param("family") UUID family, @Param("now") Instant now);
}
