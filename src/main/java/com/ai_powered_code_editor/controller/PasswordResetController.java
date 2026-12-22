package com.ai_powered_code_editor.controller;

import com.ai_powered_code_editor.dto.request.*;
import com.ai_powered_code_editor.dto.response.MessageResponse;
import com.ai_powered_code_editor.service.PasswordResetTokenService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class PasswordResetController {
    private final PasswordResetTokenService recovery;
    private final AuthCookies cookies;

    public PasswordResetController(PasswordResetTokenService recovery, AuthCookies cookies) {
        this.recovery = recovery;
        this.cookies = cookies;
    }

    @PostMapping(value = "/forgot-password", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MessageResponse> forgotPassword(@RequestBody ForgotPasswordRequest request,
                                                           HttpServletRequest servlet) {
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore())
                .body(recovery.forgotPassword(request, servlet.getRemoteAddr()));
    }

    @PostMapping(value = "/reset-password", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> resetPassword(@RequestBody ResetPasswordRequest request,
                                               HttpServletRequest servlet) {
        recovery.resetPassword(request, servlet.getRemoteAddr());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookies.clear().toString()).build();
    }

}
