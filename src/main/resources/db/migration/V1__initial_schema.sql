-- Baseline for a NEW empty PostgreSQL database. No destructive statements.
CREATE TABLE users (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role = 'USER'),
    enabled BOOLEAN NOT NULL
);

CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    user_id UUID NOT NULL REFERENCES users(id),
    token_hash VARCHAR(255) NOT NULL UNIQUE,
    family_id UUID NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ
);

CREATE TABLE password_reset_tokens (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    user_id UUID NOT NULL REFERENCES users(id),
    token_hash VARCHAR(255) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ
);

CREATE TABLE projects (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    user_id UUID NOT NULL REFERENCES users(id),
    project_name VARCHAR(150) NOT NULL,
    description TEXT,
    language VARCHAR(30) NOT NULL,
    upload_type VARCHAR(30) NOT NULL,
    repository_url TEXT
);

CREATE TABLE source_files (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    project_id UUID NOT NULL REFERENCES projects(id),
    file_name VARCHAR(255) NOT NULL,
    relative_path TEXT NOT NULL,
    storage_key TEXT NOT NULL UNIQUE,
    language VARCHAR(30) NOT NULL,
    file_size BIGINT NOT NULL,
    file_hash CHAR(64) NOT NULL
);

CREATE TABLE reviews (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    project_id UUID NOT NULL REFERENCES projects(id),
    status VARCHAR(20) NOT NULL,
    review_score NUMERIC(5,2),
    summary TEXT,
    error_message TEXT,
    score_version VARCHAR(20),
    coverage JSONB,
    idempotency_key VARCHAR(100) NOT NULL,
    completed_at TIMESTAMPTZ,
    CONSTRAINT uq_reviews_project_idempotency UNIQUE(project_id,idempotency_key)
);

CREATE TABLE review_files (
    review_id UUID NOT NULL REFERENCES reviews(id),
    source_file_id UUID NOT NULL REFERENCES source_files(id),
    PRIMARY KEY(review_id,source_file_id)
);

CREATE TABLE review_findings (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    review_id UUID NOT NULL,
    source_file_id UUID NOT NULL,
    source VARCHAR(20) NOT NULL,
    tool_name VARCHAR(80) NOT NULL,
    tool_version VARCHAR(50),
    rule_id VARCHAR(100),
    category VARCHAR(50) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    issue TEXT NOT NULL,
    explanation TEXT,
    suggestion TEXT,
    line_number INTEGER,
    fingerprint CHAR(64) NOT NULL,
    FOREIGN KEY(review_id,source_file_id) REFERENCES review_files(review_id,source_file_id),
    CONSTRAINT uq_findings_review_fingerprint UNIQUE(review_id,fingerprint)
);

CREATE TABLE review_metrics (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    review_id UUID NOT NULL REFERENCES reviews(id),
    source_file_id UUID,
    total_lines INTEGER,
    class_count INTEGER,
    function_count INTEGER,
    cyclomatic_complexity INTEGER,
    maintainability_index NUMERIC(5,2),
    avg_function_length NUMERIC(10,2),
    algorithm_version VARCHAR(30) NOT NULL
);

CREATE TABLE documentation (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    review_id UUID NOT NULL REFERENCES reviews(id),
    doc_type VARCHAR(30) NOT NULL,
    content TEXT NOT NULL
);

CREATE TABLE analysis_jobs (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    review_id UUID NOT NULL REFERENCES reviews(id),
    job_type VARCHAR(20) NOT NULL,
    payload JSONB,
    status VARCHAR(20) NOT NULL,
    attempts INTEGER NOT NULL,
    available_at TIMESTAMPTZ NOT NULL,
    lease_until TIMESTAMPTZ,
    claim_token UUID,
    error_message TEXT
);

CREATE TABLE report_exports (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    review_id UUID NOT NULL REFERENCES reviews(id),
    format VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    storage_key TEXT UNIQUE
);

CREATE TABLE audit_logs (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    user_id UUID REFERENCES users(id),
    action VARCHAR(100) NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_id UUID
);

CREATE TABLE cache_owner_revision (
    owner_id UUID PRIMARY KEY REFERENCES users(id),
    revision BIGINT NOT NULL
);

CREATE INDEX idx_refresh_family ON refresh_tokens(family_id);
CREATE INDEX idx_refresh_user ON refresh_tokens(user_id);
CREATE INDEX idx_reset_user ON password_reset_tokens(user_id);
CREATE INDEX idx_projects_user_created ON projects(user_id,created_at);
CREATE INDEX idx_source_files_project_path ON source_files(project_id,relative_path);
CREATE INDEX idx_reviews_project_created ON reviews(project_id,created_at);
CREATE INDEX idx_reviews_status ON reviews(status);
CREATE INDEX idx_review_files_source ON review_files(source_file_id);
CREATE INDEX idx_findings_review_severity ON review_findings(review_id,severity);
CREATE INDEX idx_metrics_review ON review_metrics(review_id);
CREATE INDEX idx_documentation_review ON documentation(review_id);
CREATE INDEX idx_jobs_status_available ON analysis_jobs(status,available_at);
CREATE INDEX idx_jobs_review ON analysis_jobs(review_id);
CREATE INDEX idx_exports_review ON report_exports(review_id);
CREATE INDEX idx_audit_user_created ON audit_logs(user_id,created_at);
