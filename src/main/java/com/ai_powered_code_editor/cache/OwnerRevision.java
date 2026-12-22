package com.ai_powered_code_editor.cache;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.UUID;

@Component
public class OwnerRevision {
    private final JdbcTemplate jdbc;
    public OwnerRevision(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public long current(UUID owner) {
        return jdbc.queryForObject("""
                select coalesce((select revision from cache_owner_revision where owner_id = ?), 0)
                """, Long.class, owner);
    }

    // Same PostgreSQL transaction as domain writes, not a Redis best-effort eviction.
    public void changed(UUID owner) {
        if (!TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("Revision must be bumped in the domain transaction");
        jdbc.update("""
                insert into cache_owner_revision(owner_id, revision) values (?, 1)
                on conflict (owner_id) do update set revision = cache_owner_revision.revision + 1
                """, owner);
    }
}
