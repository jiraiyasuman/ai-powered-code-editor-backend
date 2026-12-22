package com.ai_powered_code_editor.exception;

public class RecoveryRateLimitExceededException extends RuntimeException {
    private final long retryAfterSeconds;
    public RecoveryRateLimitExceededException(long seconds) {
        super("Too many recovery requests");
        this.retryAfterSeconds = seconds;
    }
    public long getRetryAfterSeconds() { return retryAfterSeconds; }
}
