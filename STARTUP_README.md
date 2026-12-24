# Reliable local startup — AI Code Review Assistant

Use this source version in place of the previous local backend. Keep your own .env and Git history private. The download intentionally does not contain .env, Git history, target/, old IDE Maven caches, or private source storage. It does contain the public Supabase CA file from the supplied project. Re-import as an existing Maven project in STS and regenerate the classpath (Maven > Update Project). Do not overwrite your private .env with the example unless you intend to configure credentials again.

## What was fixed

- The supplied .env requested OTLP export at 127.0.0.1:4318 even when the receiver was absent. In the local observability profile, a registered Spring Boot EnvironmentPostProcessor checks the actual OTLP/HTTP receiver before the tracing auto-configuration runs. If the receiver refuses connections or returns a non-200 response, it disables only OTLP export for that JVM run and logs one actionable warning. Prometheus, application logic and trace context remain enabled. On every startup the check runs again. It is not a log filter and does not change production remote exporter behavior. The checked endpoint is the bundled local HTTP receiver, not an authenticated/custom endpoint.
- Compose starts the infrastructure first via the Windows launcher, checks the monitoring URLs, and waits for application readiness. The backend waits for Redis health; the local OTLP guard gives the Collector additional time. Direct docker compose up also benefits from the guard. Readiness checks PostgreSQL and Redis, not optional telemetry.
- Compose routes OTLP over its private network to otel-collector:4318, and the Collector sends traces to tempo:4317. The HTTP receiver is published only on 127.0.0.1:4318 for STS. Management port 8082 is now published on loopback, separate from 8081. Local read-only Actuator security is active only when observability-local is active and prod is not.
- Existing named Redis, Prometheus, Grafana and source storage volumes are retained. Tempo uses a new named volume mounted at /var/tempo (the image's owned directory) with its existing 24-hour retention. Older traces in the previous ephemeral container are not migrated.
- Compose DB URL has a DB_DOCKER_URL override for container certificate paths; the default is the existing Supabase project. JDBC certificate verification stays enabled, and credentials remain separate.
- Removed Checkstyle's duplicate commons-logging and slf4j-simple transitive dependencies; Boot uses spring-jcl and Logback. Removed unused log4j2.properties.
- No changes to password reset, JWT authorization, database migrations, API DTOs or review business logic. No weakening of production security.

## 1. Recommended: run everything in Docker Desktop (Windows CMD)

Use current Docker Desktop with the Compose v2 plugin supporting --wait and --wait-timeout. Start Docker Desktop, stop the STS instance if it is running, and stop unrelated processes occupying the required ports only if you know they belong to you.

Copy your existing private .env to the new project (or copy .env.example and populate it). Make sure:
- DB_USERNAME, DB_PASSWORD and DB_URL are correct; DB_DOCKER_URL is optional for Compose.
- The certificate is at certificate/prod-ca-2021.crt; keep sslmode=verify-full.
- REDIS_PASSWORD and GRAFANA_ADMIN_PASSWORD are set to strong values. Existing Grafana admin password persists in its volume; changing the environment variable does not reset an initialized account.
- JWT, rate-limit, mail encryption, Gmail OAuth, real HTTPS reset URL and OpenAI credentials are populated as your app requires.
- For local plain HTTP set JWT_SECURE_COOKIES=false. Use HTTPS and secure cookies in production.
- Use KEY=value syntax in .env, not KEY:value, and keep .env excluded from Git.

Open CMD in the backend directory and run:

    start-backend.cmd

Equivalent basic startup:

    docker compose up -d --build --wait --wait-timeout 240

The launcher first starts infrastructure, waits for the monitoring endpoints, and then builds/starts the backend. The Java app remains usable when a reachable Redis and database are available even if optional tracing cannot start. In the event of a Docker infrastructure startup failure the launcher reports it instead of claiming success.

For later startups, once images exist:

    docker compose up -d --wait

Set Docker Desktop to launch when you sign in to Windows. The containers use restart: unless-stopped and will resume when the Docker engine restarts as long as they were not explicitly stopped. If you stopped them or ran docker compose down, start the project again with the command. Do not use docker compose down -v unless you explicitly want to erase named volumes.

## 2. Alternative: run backend in STS (not simultaneously with the Compose backend)

In CMD:

    start-sts-dependencies.cmd

This stops the Compose backend, starts its infrastructure, and publishes Redis only at 127.0.0.1:6379. Ensure an unrelated Redis service isn't occupying the port. Keep in the STS .env:

    SPRING_PROFILES_ACTIVE=observability-local
    SERVER_PORT=8081
    MANAGEMENT_PORT=8082
    MANAGEMENT_BIND_ADDRESS=127.0.0.1
    REDIS_HOST=127.0.0.1
    REDIS_PORT=6379
    REDIS_USERNAME=default
    OTEL_EXPORT_ENABLED=true
    OTEL_EXPORTER_OTLP_TRACES_ENDPOINT=http://127.0.0.1:4318/v1/traces
    OTEL_STARTUP_PROBE_ATTEMPTS=2

Use the project root as the STS run configuration working directory. Set the active profile there if the IDE does not read the .env profile; remove stale conflicting environment variables or launch arguments. Use the real .env credentials. Set the STS DB_URL certificate path to certificate/prod-ca-2021.crt or the actual absolute path (forward slashes on Windows).

Run as Spring Boot App. In this mode, Grafana Tempo traces and local Actuator work; the containerized Prometheus scrapes its own metrics only, deliberately not attempting to reach the loopback-only STS management port. For complete application metrics in Grafana, use the recommended all-Docker mode. If you specifically want STS application metrics locally, run native Prometheus with the included monitoring/prometheus/prometheus-native.yml (port 9091 so it does not conflict with Compose):

    prometheus.exe --config.file=monitoring/prometheus/prometheus-native.yml --web.listen-address=127.0.0.1:9091

Native Prometheus is a separate process you must install yourself. Its targets and metrics are at http://127.0.0.1:9091/targets. The Grafana data source still points at its Compose Prometheus, so use all-Docker mode for the pre-provisioned full stack dashboard. This intentionally avoids making an unauthenticated management port available on your LAN.

## 3. Check startup and dashboards

    check-backend.cmd
    docker compose ps -a
    docker compose logs --tail=80 backend otel-collector tempo

| Service | Local URL |
|---|---|
| Backend API | http://127.0.0.1:8081 (protected root may return 401) |
| Actuator discovery | http://127.0.0.1:8082/actuator |
| Actuator health | http://127.0.0.1:8082/actuator/health |
| Actuator readiness | http://127.0.0.1:8082/actuator/health/readiness |
| Actuator Prometheus text | http://127.0.0.1:8082/actuator/prometheus |
| Prometheus targets | http://127.0.0.1:9090/targets |
| Grafana | http://127.0.0.1:3000 |
| Dashboard | http://127.0.0.1:3000/d/ai-code-review-overview |
| Grafana Explore | http://127.0.0.1:3000/explore |

Verify the receiver with a POST, not a browser GET:

    curl.exe -i -H "Content-Type: application/json" -d "{}" http://127.0.0.1:4318/v1/traces

Expected HTTP 200. Generate real requests to the backend and view the Tempo source in Grafana Explore after batching. The empty probe only verifies receiver acceptance, not end-to-end trace delivery. In full Compose, Prometheus target backend:8082 should be UP after the backend becomes ready.

## 4. If a dependency fails after startup

The local startup probe is rerun on every JVM start. If startup logs say export was disabled, repair/start the Collector then restart Spring Boot (or docker compose restart backend) to re-enable exporting. If an active Collector disappears later, the standard OpenTelemetry exporter can report failed deliveries; normal subsequent exports can recover after connectivity returns, but spans can be dropped. This does not stop REST APIs. The restart policy helps recover exited containers, but is not a guarantee against incorrect credentials, port conflicts, external database/network outages, Docker Desktop not running, or a service that remains unhealthy without exiting. Configure production telemetry separately with authenticated TLS and an external supervision policy.

If you intentionally don't want traces, set OTEL_EXPORT_ENABLED=false. Local guard respects that value; the Compose environment also honors it. Metrics are unaffected.

## 5. Tests and limitations

Verified against the dependencies packaged in the submitted backend JAR (Boot 3.5.16):
- All main Java files compiled using the available OpenJDK 21 compiler (Java 17 source and target; annotation processing disabled in this isolated check). No new third-party dependencies are required.
- Real Spring Boot startup test with the registered environment post-processor and tracing auto-configuration, mocked HTTP receiver: receiver returns 200, returns 503, connection refused, explicit disable, production profile, both profiles, and restart after receiver becomes available. Verified actual OTLP exporter bean presence or absence.
- Added LocalOtlpAvailabilityPostProcessorTest.java (JUnit). Run using your normal Java 17 Maven toolchain:

    mvnw.cmd -Dtest=LocalOtlpAvailabilityPostProcessorTest test

Full Maven package/test, Docker daemon startup and live Supabase/Redis/Gmail/Grafana integration could not be executed in the editing workspace. YAML and configuration wiring were checked statically. Use the readiness endpoints and scripts above for the actual local deployment. Existing exposed credentials should be rotated; avoid sharing .env in future archives.
