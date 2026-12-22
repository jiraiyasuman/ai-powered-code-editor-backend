package com.ai_powered_code_editor.security;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class TokenBlacklistService {
    private static final Logger log = LoggerFactory.getLogger(TokenBlacklistService.class);
    public static final Duration CLOCK_SKEW = Duration.ofSeconds(60);
    private final StringRedisTemplate redis;

    public TokenBlacklistService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    private String tokenKey(UUID jti) { return "auth:revoked:jti:" + jti; }
    private String familyKey(UUID sid) { return "auth:revoked:sid:" + sid; }

    public void blacklistToken(UUID jti, Instant expiresAt) {
        putUntil(tokenKey(jti), expiresAt.plus(CLOCK_SKEW));
    }

    public void revokeFamily(UUID sid, Instant expiresAt) {
        putUntil(familyKey(sid), expiresAt.plus(CLOCK_SKEW));
    }

    public boolean isRevoked(UUID jti, UUID sid) {
        // Check the family last; works with both standalone and clustered Redis.
        try {
            Boolean token = redis.hasKey(tokenKey(jti));
            Boolean family = redis.hasKey(familyKey(sid));
            if (token == null || family == null) throw unavailable();
            return token || family;
        } catch (DataAccessException e) {
            log.error("Redis unavailable while validating access token");
            throw unavailable();
        }
    }

    public boolean isFamilyRevoked(UUID sid) {
        try {
            Boolean exists = redis.hasKey(familyKey(sid));
            if (exists == null) throw unavailable();
            return exists;
        } catch (DataAccessException e) {
            log.error("Redis unavailable while validating refresh session");
            throw unavailable();
        }
    }

    private void putUntil(String key, Instant deadline) {
        Duration ttl = Duration.between(Instant.now(), deadline);
        if (ttl.isNegative() || ttl.isZero()) return;
        try {
            redis.opsForValue().set(key, "1", ttl);
        } catch (DataAccessException e) {
            log.error("Unable to persist token revocation");
            throw unavailable();
        }
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Authentication service temporarily unavailable");
    }
}
