package com.ai_powered_code_editor.dto;

import java.time.Instant;

import com.ai_powered_code_editor.dto.response.UserResponse;

public record AuthTokens(String accessToken, long expiresIn, String refreshToken,
        Instant refreshExpiresAt, UserResponse user) {
@Override public String toString() { return "AuthTokens[redacted]"; }
}
