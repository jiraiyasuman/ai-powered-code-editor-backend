# AI Code Review Assistant — Docker observability setup

## What changed
This is a clean copy of the uploaded source project, using the existing
Java 17 / Spring Boot 3.5.16 Maven build and exact artifact
ai-code-review-assistant-0.0.1-SNAPSHOT.jar. Your business logic, existing JWT
security, Flyway migrations and public Supabase CA certificate are retained.
The original .env (which may contain live credentials), generated target/,
private storage, and IDE-specific metadata are deliberately not included.

- Dockerfile: copy only pom.xml, source and the public CA; preserve non-root runtime.
- .dockerignore: exclude secrets, private keys and private files.
- application.properties: optional .env import, defaults for pool and management
  ports, Redis username setting; explicit OTLP metrics/log export disable.
- application-observability-local.properties: local-only metrics/tracing.
- application-prod.properties: protected production defaults.
- LocalMonitoringSecurityConfig.java: higher-priority GET-only chain for health
  and Prometheus on the separate management port, active ONLY in the
  observability-local profile. Existing JWT SecurityConfig protects all other
  requests. Never enable this profile in internet-facing deployments.
- docker-compose.yml: backend, Redis, Prometheus, Collector, Tempo, Grafana.
- monitoring/: separate Prometheus scrape and alert rules, Collector and Tempo
  configs, Grafana provisioning and a 12-panel backend dashboard.
- .env.example: corrected Gmail API keys, no SMTP, no live secrets.

## Step 1 — Prepare the project
Install/start Docker Desktop (Linux containers) and extract the ZIP. Open
PowerShell in the folder containing pom.xml, Dockerfile and docker-compose.yml.
Stop the existing STS app if 8081 is occupied. Stop existing Compose stack
with docker compose down from its own directory if necessary. Do not delete
volumes. The new stack does not publish Redis or management ports.

The certificate is already under certificate/prod-ca-2021.crt; the Dockerfile
copies it to /app/certificate/prod-ca-2021.crt. Supabase stays external.

## Step 2 — Configure environment
If you have the original working .env, copy it into this extracted project
directory (do not commit it). Add/set REDIS_PASSWORD to a strong non-empty
password and GRAFANA_ADMIN_PASSWORD to a different strong password.
If starting fresh:
    Copy-Item .env.example .env
    notepad .env
Replace every REPLACE / YOUR_FRONTEND_DOMAIN placeholder. Keep the existing
database credentials, Google OAuth sender credentials and OpenAI key.
PASSWORD_RESET_FRONTEND_URL must use HTTPS (the actual mailer rejects HTTP).
Keep existing JWT and password-reset cryptographic keys if you need existing
tokens/outbox entries to remain valid; do not casually overwrite them.

For a new deployment, generate a fresh random 32-byte Base64 value for each
JWT_SECRET, LOGIN_RATE_LIMIT_KEY, PASSWORD_RESET_MAIL_KEY and
PASSWORD_RESET_RATE_KEY separately (PowerShell):
    $b = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($b); [Convert]::ToBase64String($b); $rng.Dispose()
Repeat the entire snippet for each key.

Keep JWT_SECURE_COOKIES=false ONLY for intentional local HTTP testing; use
true in HTTPS deployments. Use independent Redis and Grafana passwords
(letters/numbers or properly quoted secrets). If reusing an existing Redis
volume, do not erase it merely to fix authentication; preserve blacklist data.

The Compose file overrides DB_URL with the existing Supabase session pooler
host and Linux certificate path. If changing Supabase projects, edit DB_URL
in both the Compose file and .env and update the public certificate.
For a host JVM outside Docker, .env uses the relative certificate path and
Redis must be reachable from the host (not from this unexposed container).
Compose is a local integration profile; its Redis/OTLP URLs use service names.

## Step 3 — Build and launch
    docker compose config --quiet
    docker compose up -d --build
    docker compose ps
    docker compose logs -f backend

If the original source has build issues, resolve the Maven error first.
Docker builds skip test execution; run ./mvnw.cmd clean verify separately
with appropriate test dependencies before production deployment.

## Step 4 — Check Redis and backend
    docker compose exec redis redis-cli ping
Expected PONG.
    docker compose exec backend curl -fsS http://localhost:8082/actuator/health
Expected {"status":"UP"} if DB and Redis are healthy.
    docker compose exec backend curl -fsS http://localhost:8082/actuator/prometheus
Expected Prometheus metric text.
    curl.exe -i http://localhost:8081/api/v1/auth/csrf
Generate additional authorized API calls through Postman; login/refresh/logout
require the CSRF cookie and matching X-XSRF-TOKEN header as in existing code.

## Step 5 — Prometheus
Open http://localhost:9090/targets and verify backend:8082 is UP.
Open http://localhost:9090/query and execute:
    up{job="ai-code-review-assistant"}
Expected 1. For request rate:
    sum(rate(http_server_requests_seconds_count{job="ai-code-review-assistant"}[5m]))
Open http://localhost:9090/alerts for the bundled alert rules. No Alertmanager or
notification destination is configured; these alerts are visible only in UI.
If target gives 401/403 verify active profile observability-local and rebuild.
Do not make all Actuator endpoints public.

## Step 6 — Grafana
Open http://localhost:3000; username admin and the GRAFANA_ADMIN_PASSWORD
configured in .env. If reusing a preexisting Grafana data volume, this variable
only sets the initial password; use your existing admin account.
Connections > Data sources: Prometheus and Tempo are provisioned automatically.
Dashboards > AI Code Review > AI Code Review Assistant | Backend Overview.
Twelve panels cover availability, throughput, error rate, P95 latency, CPU,
heap, Hikari active/pending/idle, JVM threads, uptime and status breakdown.
Some time series appear only after requests or database activity. If no
traffic exists, rate and percentile panels may be empty. Allow at least two
15-second scrapes. Bucket4j/Redis business counters are not instrumented by
this bundle; no simulated metrics are used.

## Step 7 — OpenTelemetry traces via Tempo
Grafana > Explore > Tempo. Pick the last 15 minutes; search using TraceQL:
    { resource.service.name = "ai-powered-code-editor" }
    { resource.service.name = "ai-powered-code-editor" && duration > 500ms }
Generate API traffic, allow a few seconds for batches to export, then rerun.
Collector has no general dashboard. Its logs are available via:
    docker compose logs --tail=100 otel-collector
    docker compose logs --tail=100 tempo
Sampling defaults to 1.0 for the local stack; set OTEL_SAMPLING_PROBABILITY=0.1
in .env and run docker compose up -d --force-recreate backend to reduce volume.
Trace data is local and disposable (Tempo container /tmp, 24h retention).
Prometheus/Grafana/Redis/private storage use named persistent volumes.
Logs remain in Docker logs; Loki is not configured.

## Step 8 — Stop/restart safely
    docker compose down
    docker compose up -d
Do not use docker compose down -v unless you intend to remove stored data.
If a port conflicts, use netstat -ano | findstr :8081 (or 3000/9090) and stop
the owning application gracefully.

## Production boundary (Railway)
Compose is a local integration stack, not a one-click hardened production
deployment. On Railway deploy each service separately, configure env vars,
a writable persistent volume for UID 10001, private authenticated Redis
with TLS where supported, and private authenticated metrics/OTLP access.
Use prod profile, not observability-local; keep secure cookies enabled.
The main server gets Railway PORT; do not point public HTTP health checks
at the separate management port. The local private monitoring network has
no TLS or auth for OTLP/Tempo; do not expose it publicly.
Image tags are explicit reproducible examples, not asserted latest or
vulnerability-free. Review supported versions and scan before production.

## Validation
Source and Maven coordinates were inspected; YAML and dashboard JSON syntax,
mount paths and ZIP contents were checked. Docker, Maven and network deployment
were not executed here. A successful runtime, DB authentication, complete
trace export, and existing API tests remain to be verified on your machine.
