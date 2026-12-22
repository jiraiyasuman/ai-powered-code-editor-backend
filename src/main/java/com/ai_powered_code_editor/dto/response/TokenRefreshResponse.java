package com.ai_powered_code_editor.dto.response;


/** Refresh token rotation is communicated via Set-Cookie, not JSON. */
public record TokenRefreshResponse(
    String accessToken,
    long expiresIn
) {
    @Override
    public String toString() {
        return "TokenRefreshResponse[redacted]";
    }
}
