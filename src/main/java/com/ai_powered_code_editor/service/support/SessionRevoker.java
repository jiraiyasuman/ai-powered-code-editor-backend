package com.ai_powered_code_editor.service.support;

import com.ai_powered_code_editor.repository.RefreshTokenRepository;
import com.ai_powered_code_editor.security.TokenBlacklistService;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.time.Instant;
import java.util.UUID;

@Component
public class SessionRevoker {
    private final EntityManager em;
    private final RefreshTokenRepository tokens;
    private final TokenBlacklistService blacklist;
    public SessionRevoker(EntityManager em,RefreshTokenRepository tokens,TokenBlacklistService blacklist){
        this.em=em;this.tokens=tokens;this.blacklist=blacklist;
    }
    // Call with the user's PESSIMISTIC_WRITE lock already held, same as login/refresh/logout.
    public void revokeAll(UUID owner){
        if(!TransactionSynchronizationManager.isActualTransactionActive())throw new IllegalStateException("Transaction required");
        Instant now=Instant.now();
        var families=em.createQuery("""
            select t.familyId, max(t.expiresAt) from RefreshToken t
            where t.user.id=:owner and t.expiresAt>:cutoff group by t.familyId
            """,Object[].class).setParameter("owner",owner)
                .setParameter("cutoff",now.minusSeconds(60)).getResultList();
        // Redis first. Failure aborts password change/reset; earlier revocations are safe to retain.
        for(Object[] row:families) blacklist.revokeFamily((UUID)row[0],(Instant)row[1]);
        for(Object[] row:families) tokens.revokeFamily(owner,(UUID)row[0],now);
    }
}
