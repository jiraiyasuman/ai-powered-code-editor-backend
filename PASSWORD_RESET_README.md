# AI Code Review Assistant — integrated password recovery

This is a complete updated copy of your Maven/STS project, not a collection of disconnected classes. Existing controllers, services, repositories, DTOs, Java 17, single USER role, caching and observability dependencies were retained.

## Start in STS

1. Extract the ZIP into a new directory. Import Existing Maven Projects and select the directory containing pom.xml. Close the previous project with the same name or use a separate workspace.
2. Select JDK 17 and Maven > Update Project. The original dependency versions and wrapper were retained; the duplicate validation dependency was removed.
3. Create an empty PostgreSQL database (e.g. ai_code_review) and start standalone Redis. Use your actual JDBC URL, credentials and SSL requirements.
4. Set all variables listed in .env.example under Run Configurations > Spring Boot App > Environment. Spring Boot does not automatically load .env.example. Never commit real credentials. Generate four independently random Base64 keys (JWT_SECRET, LOGIN_RATE_LIMIT_KEY, PASSWORD_RESET_MAIL_KEY, PASSWORD_RESET_RATE_KEY) using openssl rand -base64 32 four separate times. All application replicas need matching values. AES mail key must be exactly 32 decoded bytes.
5. Configure SMTP and a verified sender. PASSWORD_RESET_FRONTEND_URL must be the approved HTTPS reset page URL (no query, fragment or user credentials). Set a valid OpenAI key for your existing Spring AI configuration. This patch does not implement new analyzer features.
6. Launch the app. JWT_SECURE_COOKIES=true for HTTPS; false only for intentional local HTTP development. Existing CSRF token/header flow for login/refresh/logout remains unchanged.

Windows commands (with required environment variables set):

    .\mvnw.cmd clean test
    .\mvnw.cmd spring-boot:run

Use installed Maven (mvn clean test) if wrapper download is unavailable.

## Schema migration

- V1__initial_schema.sql represents the uploaded entity model, including inherited audit columns and cache_owner_revision required by ServiceCache.
- V2__password_recovery_outbox.sql creates password_recovery_requests and password_recovery_mail. Hibernate validates schema, Flyway migrates on startup.
- Existing populated database: do not simply run V1, drop tables, set baseline-on-migrate=true, or reuse an occupied migration version. Back up and compare the actual schema/history against V1 first. Add missing audit/cache columns/tables via reviewed migration. If no Flyway history exists and schema has been independently verified to match V1, an operator may explicitly baseline at version 1 then apply V2. If Flyway is already in use, adapt the recovery migration to the next unused version and reconcile baseline without rewriting existing migrations.
- V1 was checked against source entity column/table names but not run against a live database.

## API

POST /api/v1/auth/forgot-password
Content-Type: application/json

    {"email":"user@example.com"}

202 Accepted

    {"message":"If an eligible account exists, reset instructions will be sent."}

POST /api/v1/auth/reset-password
Content-Type: application/json

    {"token":"<43-character-token-from-email>","newPassword":"<new-password>"}

204 No Content plus a clearing refresh-cookie header. Errors use existing ApiErrorResponse: 400 invalid input, 401 invalid/expired/consumed token, 429 IP quota with Retry-After, 503 recovery limiter or security store unavailable. Database errors do not return a false 2xx.

Send these requests without Authorization header (an expired bearer may be rejected even on a public endpoint). Both routes are already permitAll in SecurityConfig. Keep other protected routes and CSRF controls. The new PasswordResetController owns these two URLs; duplicate methods were removed from AuthController.

## Recovery design

- IP quota checked, input validated, normalized email quota checked, then PostgreSQL queues the request. Known/unknown accounts have the same generic response, no user query or SMTP on HTTP thread; timing is not mathematically guaranteed identical.
- Worker creates a single active random 256-bit token for enabled users. Multiple requests do not invalidate an existing valid link. Default 15 min; configurable 5–30 minutes.
- Reset-token table stores SHA-256 hash only. Mail payload encrypted with AES-256-GCM and token UUID as authenticated additional data; token and mail outbox committed together. PostgreSQL SKIP LOCKED leases let replicas process separate rows. SMTP outside DB transaction, 3 attempts with backoff. At-least-once mail delivery: crashes or lost acknowledgement may send duplicate links. After retry exhaustion user may need to wait for token expiry.
- Reset uses same user locking as existing login/refresh/logout/change password. Verify expiration and single use, BCrypt hash new password, revoke all active session families with existing Redis blacklist, revoke refresh tokens in PostgreSQL, consume reset tokens and update cache revision in DB transaction. Do not automatically sign in.
- Redis/DB cannot commit atomically. Redis revocation happens before DB commit: if DB rolls back, extra logout can occur, but password remains unchanged. Never undo revocation just to restore a failed transaction.
- Independent Bucket4j quotas: 3/email/15min (silent suppression); 20 forgot/IP/15min, 10 reset/IP/min (429); login remains 10/email/min. Interval refill allows boundary bursts; not strict rolling window. Redis keys use HMAC, fail closed on failure.
- Dedicated recovery scheduler replaces old in-memory mail executor. JPA auditing now handles anonymous registration/background token creation with SYSTEM actor and authenticated JWT user actors. Token entity toString redacts credentials.

## Frontend integration

Email link format: https://approved-frontend/reset-password#token=...
Read fragment token into component memory, immediately remove the fragment via history.replaceState, send above JSON only after password and confirmation match. Do not log token or store in query params, localStorage or analytics. Disable provider click tracking for reset email; configure Referrer-Policy: no-referrer, restrictive CSP and HTTPS. After 204, drop access token and redirect to login; refresh cookie cleared automatically. Separate post-reset notification is a recommended follow-up and not included in this patch.

No cross-origin CORS was introduced. Use same-origin reverse proxy or explicitly configure trusted origins and preserve cookie/CSRF security.

## Production checklist

- Ingress global/per-client rate and body-size limits for both public endpoints, including malformed JSON before MVC. App checks request.getRemoteAddr(); configure trusted proxy handling or enforce per-client IP at edge. Default forwarding disabled; never trust arbitrary X-Forwarded-For.
- Secure Redis with TLS/ACL, persistence, replication and no eviction of revocation/rate-limit keys. Consider separate cache Redis; retain refresh rows until associated JWTs expire including skew. All replicas need shared blacklist.
- Store secrets in secret manager; disable HTTP request-body logging, JDBC bind-value tracing and email debugging. Monitor queue depth/age, failures, Redis and DB health. Bound and monitor ingress and expired token retention cleanup.
- AES encryption expects one active key version. Before rotation drain/invalidate pending mail, or introduce key IDs and multiple decrypt keys.
- Stage migrations, backups, HTTPS, dependency updates and full integration verification.

## Tests and verification

Three focused JUnit test classes: RecoveryTokenCipherTest, PasswordResetTokenServiceImplTest, PasswordRecoveryStoreTest. Cover cipher, quota suppression, validation order, single-use and expiry unit checks, and failure of session revocation.

Existing contextLoads test now runs only when RUN_FULL_CONTEXT_TEST=true; requires a dedicated test database and fully configured dependencies. Recovery scheduler is disabled in that context test to avoid sending mail. Run ordinary unit tests first, then context test with dedicated infrastructure.

Required staging tests: concurrent same-token resets (one success), known/unknown/disabled emails, expired/replayed links, 429 across multiple instances, SMTP downtime/restart, DB rollback after Redis revocation, old JWT/refresh rejection, new login success, existing feature regression, secure proxy configuration.

Verification in this environment: Java 17 syntax parsing, POM XML parse, static entity/schema consistency and unique route mapping. Actual AES-GCM cipher checked using JDK with temporary annotation stubs (round trip, random IVs, tamper/wrong AAD rejection, invalid key size). Maven wrapper could not download Maven here; whole-project compilation, JUnit execution, PostgreSQL/Redis/SMTP live tests remain unverified.
