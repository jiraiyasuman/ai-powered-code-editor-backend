package com.ai_powered_code_editor.controller;

import com.ai_powered_code_editor.config.JwtProperties;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.time.Instant;

@Component
public class AuthCookies {
    public static final String REFRESH = "refresh_token";
    private final JwtProperties props;
    public AuthCookies(JwtProperties props) { this.props = props; }

    public ResponseCookie issue(String token, Instant expiresAt) {
        Duration age = Duration.between(Instant.now(),expiresAt);
        return build(token, age.isNegative() ? Duration.ZERO : age);
    }
    public ResponseCookie clear() { return build("",Duration.ZERO); }
    private ResponseCookie build(String value, Duration age) {
        return ResponseCookie.from(REFRESH,value).httpOnly(true).secure(props.secureCookies())
                .sameSite("Strict").path("/api/v1/auth").maxAge(age).build();
    }
}
