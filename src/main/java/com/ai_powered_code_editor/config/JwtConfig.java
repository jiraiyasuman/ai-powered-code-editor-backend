package com.ai_powered_code_editor.config;

import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.ai_powered_code_editor.security.TokenBlacklistService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.server.ResponseStatusException;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {
    @Bean
    public SecretKey jwtSecretKey(JwtProperties properties) {
        byte[] raw = Base64.getDecoder().decode(properties.secret());
        if (raw.length < 32) throw new IllegalArgumentException("JWT secret must contain at least 32 random bytes");
        return new SecretKeySpec(raw, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSecretKey, JwtProperties props,
                                 TokenBlacklistService blacklist) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256).build();

        OAuth2TokenValidator<Jwt> defaults = JwtValidators.createDefaultWithIssuer(props.issuer());
        decoder.setJwtValidator(jwt -> {
            OAuth2TokenValidatorResult validated = defaults.validate(jwt);
            if (validated.hasErrors()) return validated;
            try {
                if (jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(Instant.now())
                        || jwt.getIssuedAt() == null
                        || jwt.getNotBefore() == null
                        || jwt.getIssuedAt().isAfter(Instant.now().plus(TokenBlacklistService.CLOCK_SKEW))
                        || jwt.getExpiresAt().isAfter(jwt.getIssuedAt().plus(props.accessTtl()))
                        || jwt.getAudience() == null || !jwt.getAudience().contains(props.audience())
                        || !"access".equals(jwt.getClaimAsString("token_use"))
                        || !"USER".equals(jwt.getClaimAsString("role"))) return invalid();
                UUID.fromString(jwt.getSubject());
                UUID jti = UUID.fromString(jwt.getId());
                UUID sid = UUID.fromString(jwt.getClaimAsString("sid"));
                return blacklist.isRevoked(jti, sid) ? invalid() : OAuth2TokenValidatorResult.success();
            } catch (ResponseStatusException e) {
                // Fail closed: never authorize when revocation state cannot be checked.
                return invalid();
            } catch (IllegalArgumentException | NullPointerException | ClassCastException e) {
                return invalid();
            }
        });
        return decoder;
    }

    private OAuth2TokenValidatorResult invalid() {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid or revoked access token", null));
    }
}
