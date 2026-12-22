package com.ai_powered_code_editor.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.ai_powered_code_editor.exception.LoginRateLimitExceededException;
import com.ai_powered_code_editor.exception.LoginRateLimitUnavailableException;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.redis.lettuce.cas.LettuceBasedProxyManager;

@Component
public class LoginRateLimiter {

    private static final Logger log =
            LoggerFactory.getLogger(LoginRateLimiter.class);

    private static final int MAX_REQUESTS = 10;

    private static final String REDIS_KEY_PREFIX =
            "auth:rl:login:v1:";

    private final LettuceBasedProxyManager<byte[]> proxyManager;

    private final SecretKeySpec keySecret;

    private static final BucketConfiguration BUCKET_CONFIGURATION =
            BucketConfiguration.builder()
                    .addLimit(limit -> limit
                            .capacity(MAX_REQUESTS)
                            .refillIntervally(
                                    MAX_REQUESTS,
                                    Duration.ofMinutes(1)))
                    .build();

    public LoginRateLimiter(
            @Qualifier("loginProxyManager")
            LettuceBasedProxyManager<byte[]> proxyManager,

            @Value("${app.security.login-rate-limit-key}")
            String base64Key) {

        this.proxyManager = proxyManager;

        byte[] secret = Base64.getDecoder().decode(base64Key);

        if (secret.length < 32) {

            throw new IllegalArgumentException(
                    "Rate limiting secret must be at least 32 bytes"
            );
        }

        this.keySecret = new SecretKeySpec(
                secret, "HmacSHA256"
        );

        log.info("Login rate limiter initialized successfully");
    }

    /**
     * Checks whether the customer can make another login request.
     * @throws Exception 
     */
    public void check(String email) throws Exception {

        // Invalid or missing email is handled by Validation.java.
        if (email == null
                || email.isBlank()
                || email.length() > 255) {

            log.debug("No usable email supplied for rate limiting");

            return;
        }

        ConsumptionProbe probe;

        try {

            byte[] redisKey = generateRedisKey(email);

            Bucket bucket = proxyManager.getProxy(
                    redisKey,
                    () -> BUCKET_CONFIGURATION
            );

            probe = bucket.tryConsumeAndReturnRemaining(1);

        } catch (RuntimeException ex) {

            log.error(
                    "Login rate limiter unavailable: {}",
                    ex.getClass().getSimpleName()
            );

            throw new LoginRateLimitUnavailableException(ex);
        }

        // Reject the request when all ten tokens are consumed.
        if (!probe.isConsumed()) {

            long retryAfterSeconds = Math.max(
                    1,
                    (long) Math.ceil(
                            probe.getNanosToWaitForRefill()
                                    / 1_000_000_000.0
                    )
            );

            log.warn(
                    "Login rate limit exceeded. Retry after {} seconds",
                    retryAfterSeconds
            );

            throw new LoginRateLimitExceededException(
                    retryAfterSeconds
            );
        }

        log.debug(
                "Login request permitted. Remaining tokens: {}",
                probe.getRemainingTokens()
        );
    }

    /**
     * Generates a deterministic, pseudonymous Redis key
     * based on the normalized customer email.
     */
    private byte[] generateRedisKey(String email) {

        String normalizedEmail = email
                .strip()
                .toLowerCase(Locale.ROOT);

        try {

            Mac mac = Mac.getInstance("HmacSHA256");

            mac.init(keySecret);

            byte[] hashedEmail = mac.doFinal(
                    normalizedEmail.getBytes(StandardCharsets.UTF_8)
            );

            String redisKey = REDIS_KEY_PREFIX
                    + HexFormat.of().formatHex(hashedEmail);

            return redisKey.getBytes(StandardCharsets.UTF_8);

        } catch (GeneralSecurityException ex) {

            throw new IllegalStateException(
                    "Unable to generate Redis rate limiting key",
                    ex
            );
        }
    }
}
