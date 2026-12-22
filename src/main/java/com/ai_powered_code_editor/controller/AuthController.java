package com.ai_powered_code_editor.controller;

import com.ai_powered_code_editor.dto.AuthTokens;
import com.ai_powered_code_editor.dto.request.*;

import com.ai_powered_code_editor.dto.response.*;
import com.ai_powered_code_editor.service.AuthService;
import com.ai_powered_code_editor.service.UserService;
import com.ai_powered_code_editor.util.Validation;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import static com.ai_powered_code_editor.controller.ControllerSupport.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService auth;
    private final UserService users;
    private final Validation validation;
    private final AuthCookies cookies;

    public AuthController(AuthService auth,UserService users,
                          Validation validation,AuthCookies cookies) {
        this.auth=auth;this.users=users;
        this.validation=validation;this.cookies=cookies;
    }

    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(CsrfToken token) {
        token.getToken();
        return noContent();
    }

    @PostMapping(value="/register",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UserResponse> register(@RequestBody UserRegistrationRequest request) {
        validation.validateRegistration(request);
        return created(users.register(request));
    }

    @PostMapping(value="/login",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UserLoginResponse> login(@RequestBody UserLoginRequest request) throws Exception {
        // Intentionally no @Valid or explicit validator here.
        // Existing AuthServiceImpl MUST run rateLimiter.check(email), then validation.validateLogin()
        // before authentication. This prevents malformed-password attempts bypassing the email quota.
        AuthTokens tokens=auth.login(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE,cookies.issue(tokens.refreshToken(),tokens.refreshExpiresAt()).toString())
                .body(new UserLoginResponse(tokens.accessToken(),tokens.expiresIn(),tokens.user()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenRefreshResponse> refresh(
            @CookieValue(name=AuthCookies.REFRESH,required=false) String rawCookie) throws Exception {
        // AuthService validates token format, ownership, expiry and replay.
        AuthTokens tokens=auth.refresh(rawCookie);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE,cookies.issue(tokens.refreshToken(),tokens.refreshExpiresAt()).toString())
                .body(new TokenRefreshResponse(tokens.accessToken(),tokens.expiresIn()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal Jwt jwt,
            @CookieValue(name=AuthCookies.REFRESH,required=false) String rawCookie) throws Exception {
        // Successful response only after Redis revocation and DB transaction complete.
        auth.logout(jwt,rawCookie);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE,cookies.clear().toString()).build();
    }

}
