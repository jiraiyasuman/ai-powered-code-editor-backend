package com.ai_powered_code_editor.exception;

import org.springframework.security.authentication.BadCredentialsException;

public class RefreshReplayException extends BadCredentialsException {
    public RefreshReplayException() { super("Invalid session"); }
}
