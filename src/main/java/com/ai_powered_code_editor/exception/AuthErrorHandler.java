package com.ai_powered_code_editor.exception;

import org.springframework.http.*;

import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.*;

import com.ai_powered_code_editor.controller.AuthController;

@RestControllerAdvice(assignableTypes = AuthController.class)
public class AuthErrorHandler {
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> invalidCredentials(AuthenticationException exception) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Invalid credentials or session");
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).body(body);
    }
}
