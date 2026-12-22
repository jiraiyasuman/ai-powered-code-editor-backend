package com.ai_powered_code_editor.cache;

import com.ai_powered_code_editor.enums.CachePolicy;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

@Component
public class ServiceCache {
    private static final Logger log = LoggerFactory.getLogger(ServiceCache.class);
    private static final Duration LOCK_TTL = Duration.ofSeconds(30);
    private static final DefaultRedisScript<Long> STORE = new DefaultRedisScript<>("""
            if redis.call('get', KEYS[1]) == ARGV[1] then
                redis.call('psetex', KEYS[2], ARGV[2], ARGV[3])
                redis.call('del', KEYS[1])
                return 1
            end
            return 0
            """, Long.class);
    private static final DefaultRedisScript<Long> RELEASE = new DefaultRedisScript<>("""
            if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final OwnerRevision revisions;
    private final Executor executor;
    private final TransactionTemplate readTx;
    // Per-instance fallback bulkhead protects DB when Redis is down.
    private final Semaphore fallback = new Semaphore(8);
    private final Set<String> pendingRefresh = ConcurrentHashMap.newKeySet();

    public ServiceCache(StringRedisTemplate redis, ObjectMapper json, OwnerRevision revisions,
                        @Qualifier("serviceCacheExecutor") Executor executor,
                        PlatformTransactionManager transactionManager) {
        this.redis = redis; this.json = json; this.revisions = revisions; this.executor = executor;
        readTx = new TransactionTemplate(transactionManager);
        readTx.setReadOnly(true);
        readTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        readTx.setTimeout(15);
    }

    public String key(String kind, Object... parts) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(json.writeValueAsBytes(parts));
            return kind + ":" + HexFormat.of().formatHex(digest);
        } catch (Exception ex) { throw new IllegalStateException("Cannot encode cache key", ex); }
    }

    private record Hit<T>(T value, boolean fresh) {}
    private <T> Hit<T> fetch(String dataKey, TypeReference<T> type) {
        String raw = redis.opsForValue().get(dataKey);
        if (raw == null) return null;
        try {
            var tree = json.readTree(raw);
            T value = json.convertValue(tree.get("value"), type);
            return new Hit<>(value, System.currentTimeMillis() < tree.get("freshUntil").asLong());
        } catch (Exception ex) {
            log.warn("Unreadable cache entry; treating as miss");
            return null;
        }
    }

    private <T> T load(Supplier<T> loader) {
        return Objects.requireNonNull(readTx.execute(status -> loader.get()), "Null DTO not cacheable");
    }

    private <T> T fallback(Supplier<T> loader) {
        if (!fallback.tryAcquire()) throw busy();
        try { return load(loader); } finally { fallback.release(); }
    }

    private ResponseStatusException busy() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Data temporarily busy; retry shortly");
    }

    public <T> T read(UUID owner, String logicalKey, CachePolicy policy,
                      TypeReference<T> type, Supplier<T> loader) {
        Objects.requireNonNull(owner);
        // Never publish data read inside caller's uncommitted transaction.
        if (TransactionSynchronizationManager.isActualTransactionActive()) return loader.get();
        long version = revisions.current(owner);
        // Same Redis Cluster hash slot for lock and data keys.
        String prefix = "app:service:v1:{" + owner + "}:g" + version + ":" + logicalKey;
        String data = prefix + ":data", lock = prefix + ":lock";
        try {
            Hit<T> hit = fetch(data, type);
            if (hit != null) {
                log.debug("Service cache hit; fresh={}", hit.fresh());
                if (!hit.fresh() && pendingRefresh.add(data)) {
                    try { executor.execute(() -> {
                        try { refresh(owner, version, data, lock, policy, type, loader); }
                        finally { pendingRefresh.remove(data); }
                    }); } catch (RejectedExecutionException ex) { pendingRefresh.remove(data); }
                }
                return hit.value();
            }
            String ticket = UUID.randomUUID().toString();
            if (Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(lock, ticket, LOCK_TTL))) {
                return populate(owner, version, data, lock, ticket, policy, type, loader);
            }
            // Wait briefly for the winner; don't release a swarm of DB reads on a cold miss.
            for (int i = 0; i < 8; i++) {
                try { Thread.sleep(125); }
                catch (InterruptedException ex) { Thread.currentThread().interrupt(); throw busy(); }
                hit = fetch(data, type);
                if (hit != null) return hit.value();
            }
            throw busy();
        } catch (DataAccessException ex) {
            // Redis exception only: DB loader errors are handled separately by populate().
            log.warn("Service cache unavailable; bounded database fallback");
            return fallback(loader);
        }
    }

    private <T> void refresh(UUID owner, long version, String data, String lock,
                             CachePolicy policy, TypeReference<T> type, Supplier<T> loader) {
        try {
            if (revisions.current(owner) != version) return;
            String ticket = UUID.randomUUID().toString();
            if (Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(lock, ticket, LOCK_TTL)))
                populate(owner, version, data, lock, ticket, policy, type, loader);
        } catch (RuntimeException ex) { log.debug("Background cache refresh did not complete"); }
    }

    private <T> T populate(UUID owner, long version, String data, String lock, String ticket,
                           CachePolicy policy, TypeReference<T> type, Supplier<T> loader) {
        try {
            Hit<T> existing = fetch(data, type);
            if (existing != null && existing.fresh()) return existing.value();
            T result;
            // Wrap DB DataAccessException so read() doesn't misinterpret it as Redis failure.
            try { result = load(loader); }
            catch (DataAccessException ex) { throw new DatabaseLoadException(ex); }
            try {
                if (revisions.current(owner) == version) {
                    var envelope = json.createObjectNode();
                    envelope.put("freshUntil", System.currentTimeMillis() + policy.softSeconds() * 1000);
                    envelope.set("value", json.valueToTree(result));
                    String value = json.writeValueAsString(envelope);
                    // Bound per-entry memory; large responses are served without caching.
                    if (value.getBytes(StandardCharsets.UTF_8).length <= 1024 * 1024)
                        redis.execute(STORE, List.of(lock, data), ticket,
                                Long.toString(policy.hardSeconds() * 1000), value);
                }
            } catch (Exception ex) { log.warn("Cache publication skipped"); }
            return result;
        } finally {
            try { redis.execute(RELEASE, List.of(lock), ticket); }
            catch (DataAccessException ex) { log.debug("Cache lock will expire automatically"); }
        }
    }

    private static final class DatabaseLoadException extends RuntimeException {
        DatabaseLoadException(DataAccessException cause) { super("Database read failed", cause); }
    }

    private void submit(Runnable task) {
        try { executor.execute(task); }
        catch (RejectedExecutionException ex) { log.debug("Cache executor saturated; deferred refresh skipped"); }
    }

    public void changed(UUID owner) {
        revisions.changed(owner);
    }

    // Call after changed() from write transaction. Reload from committed DB, never captured entity.
    public <T> void warmAfterCommit(UUID owner, String key, CachePolicy policy,
                                   TypeReference<T> type, Supplier<T> loader) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {
                submit(() -> {
                    try { read(owner, key, policy, type, loader); }
                    catch (RuntimeException ex) { log.debug("Post-commit warm skipped"); }
                });
            }
        });
    }
}
