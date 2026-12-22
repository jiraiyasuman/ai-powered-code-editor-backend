package com.ai_powered_code_editor.exception;

public class AuthStoreUnavailableException extends RuntimeException {
    public AuthStoreUnavailableException(Throwable cause) {
        super("Authentication store unavailable", cause);
    }
}
