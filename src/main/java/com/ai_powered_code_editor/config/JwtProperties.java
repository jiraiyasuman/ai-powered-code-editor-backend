package com.ai_powered_code_editor.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String secret,
        String issuer,
        String audience,
        Duration accessTtl,
        Duration refreshTtl,
        boolean secureCookies
) {

    public JwtProperties {

        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException(
                    "JWT secret must be configured"
            );
        }

        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException(
                    "JWT issuer must be configured"
            );
        }

        if (audience == null || audience.isBlank()) {
            throw new IllegalArgumentException(
                    "JWT audience must be configured"
            );
        }

        if (!Duration.ofMinutes(15).equals(accessTtl)) {
            throw new IllegalArgumentException(
                    "JWT access TTL must be exactly 15 minutes"
            );
        }

        if (!Duration.ofMinutes(15).equals(refreshTtl)) {
            throw new IllegalArgumentException(
                    "JWT refresh TTL must be exactly 15 minutes"
            );
        }
    }
}