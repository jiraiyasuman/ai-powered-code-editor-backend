package com.ai_powered_code_editor.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, String issuer, String audience,
                            Duration accessTtl, Duration refreshTtl,
                            boolean secureCookies) {
    public JwtProperties {
        if (secret == null || issuer == null || issuer.isBlank()
                || audience == null || audience.isBlank()
                || !Duration.ofMinutes(15).equals(accessTtl)
                || !Duration.ofDays(7).equals(refreshTtl)) {
            throw new IllegalArgumentException("Configure JWT secret, issuer, audience, 15m access TTL and 7d refresh TTL");
        }
    }
}
