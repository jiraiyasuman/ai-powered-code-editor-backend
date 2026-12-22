package com.ai_powered_code_editor.security;

import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.redis.lettuce.cas.LettuceBasedProxyManager;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import com.ai_powered_code_editor.exception.RecoveryRateLimitExceededException;

@Component
public class PasswordRecoveryRateLimiter {
    private static final Logger log = LoggerFactory.getLogger(PasswordRecoveryRateLimiter.class);
    private static final BucketConfiguration EMAIL = limit(3, Duration.ofMinutes(15));
    private static final BucketConfiguration FORGOT_IP = limit(20, Duration.ofMinutes(15));
    private static final BucketConfiguration RESET_IP = limit(10, Duration.ofMinutes(1));
    private final LettuceBasedProxyManager<byte[]> manager;
    private final SecretKeySpec secret;

    public PasswordRecoveryRateLimiter(
            @Qualifier("loginProxyManager") LettuceBasedProxyManager<byte[]> manager,
            @Value("${app.password-reset.rate-key}") String base64) {
        this.manager = manager;
        byte[] raw = Base64.getDecoder().decode(base64);
        if (raw.length < 32) throw new IllegalArgumentException("Recovery rate key must be at least 32 bytes");
        secret = new SecretKeySpec(raw, "HmacSHA256");
    }

    public void checkForgotIp(String ip) { check("forgot-ip", ip, FORGOT_IP, false); }
    public void checkResetIp(String ip) { check("reset-ip", ip, RESET_IP, false); }
    public boolean allowEmail(String email) { return check("email", email, EMAIL, true); }

    private static BucketConfiguration limit(long count, Duration duration) {
        return BucketConfiguration.builder()
                .addLimit(b -> b.capacity(count).refillIntervally(count, duration)).build();
    }

    private boolean check(String scope, String value, BucketConfiguration config, boolean silent) {
        io.github.bucket4j.ConsumptionProbe probe;
        try {
            probe = manager.getProxy(key(scope, value), () -> config).tryConsumeAndReturnRemaining(1);
        } catch (RuntimeException ex) {
            log.error("Recovery limiter unavailable: {}", ex.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Recovery temporarily unavailable");
        }
        if (probe.isConsumed()) return true;
        if (silent) return false; // same outward response for all email addresses
        long seconds = Math.max(1, 1 + (Math.max(1, probe.getNanosToWaitForRefill()) - 1) / 1_000_000_000);
        throw new RecoveryRateLimitExceededException(seconds);
    }

    private byte[] key(String scope, String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing limiter identity");
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(secret);
            String hash = HexFormat.of().formatHex(mac.doFinal((scope + ":" + value)
                    .getBytes(StandardCharsets.UTF_8)));
            return ("auth:rl:recovery:v1:" + scope + ":" + hash).getBytes(StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot derive recovery limiter key", e);
        }
    }
}
