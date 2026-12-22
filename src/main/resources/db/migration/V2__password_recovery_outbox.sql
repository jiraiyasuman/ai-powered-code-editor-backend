CREATE TABLE password_recovery_requests (
    email VARCHAR(255) PRIMARY KEY,
    requested_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_recovery_request_time ON password_recovery_requests(requested_at);
CREATE TABLE password_recovery_mail (
    token_id UUID PRIMARY KEY REFERENCES password_reset_tokens(id) ON DELETE CASCADE,
    recipient VARCHAR(255) NOT NULL,
    encrypted_token TEXT NOT NULL,
    available_at TIMESTAMPTZ NOT NULL,
    lease_until TIMESTAMPTZ,
    claim_id UUID,
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0)
);
CREATE INDEX idx_recovery_mail_ready ON password_recovery_mail(available_at);
