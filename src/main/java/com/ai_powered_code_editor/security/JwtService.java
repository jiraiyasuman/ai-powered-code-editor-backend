package com.ai_powered_code_editor.security;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.ai_powered_code_editor.config.JwtProperties;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final JwtEncoder encoder;
    private final JwtProperties props;

    public JwtService(JwtEncoder encoder, JwtProperties props) {
        this.encoder = encoder;
        this.props = props;
    }

    public Jwt issue(UUID userId, UUID familyId, Instant familyExpiry) {
        Instant now = Instant.now();
        Instant expiry = now.plus(props.accessTtl());
        if (familyExpiry.isBefore(expiry)) expiry = familyExpiry;
        if (!expiry.isAfter(now)) throw new IllegalArgumentException("Expired session");
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.issuer())
                .subject(userId.toString())
                .audience(List.of(props.audience()))
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(expiry)
                .id(UUID.randomUUID().toString())
                .claim("sid", familyId.toString())
                .claim("role", "USER")
                .claim("token_use", "access")
                .build();
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims));
    }
}
