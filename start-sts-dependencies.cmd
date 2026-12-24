@echo off
setlocal
cd /d "%~dp0"
if not exist ".env" (
  echo Missing .env. Copy .env.example to .env and configure your real credentials.
  exit /b 1
)
docker info >nul 2>&1
if errorlevel 1 (
  echo Docker Desktop is not running. Start Docker Desktop and try again.
  exit /b 1
)
docker compose -f docker-compose.yml -f compose.sts.yml config --quiet
if errorlevel 1 exit /b 1
rem Do not run two Spring instances against the same database/storage unintentionally.
docker compose stop backend
if errorlevel 1 exit /b 1
docker compose -f docker-compose.yml -f compose.sts.yml up -d --wait --wait-timeout 120 redis tempo otel-collector prometheus grafana
if errorlevel 1 (
  docker compose ps -a
  exit /b 1
)
echo Waiting for the monitoring services...
call "%~dp0scripts\wait-monitoring.cmd"
if errorlevel 1 (
  echo Collector did not become ready. Check docker compose logs otel-collector tempo.
  echo STS may still start with its optional trace exporter disabled.
  exit /b 1
)
echo Infrastructure ready. Start the Spring Boot application in STS.
echo Grafana: http://127.0.0.1:3000
