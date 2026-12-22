package com.ai_powered_code_editor.dto.response;


/** expiresIn is seconds; refresh token is issued as Secure HttpOnly cookie, not JSON. */
public record UserLoginResponse(
    String accessToken,
    long expiresIn,
    UserResponse user
) {
    @Override
    public String toString() {
        return "UserLoginResponse[redacted]";
    }
}
