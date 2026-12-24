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
docker compose config --quiet
if errorlevel 1 exit /b 1
echo Starting the backend and infrastructure. Stop any running STS instance on ports 8081 and 8082 first.
rem Start optional monitoring before the Java process; the JVM guard handles unavailable OTLP.
docker compose up -d --wait --wait-timeout 120 redis tempo otel-collector prometheus grafana
if errorlevel 1 (
  echo Infrastructure startup failed. Check container status.
  docker compose ps -a
  exit /b 1
)
call "%~dp0scripts\wait-monitoring.cmd"
if errorlevel 1 echo WARNING: Monitoring not ready. Backend will use its local availability guard.
docker compose up -d --build --wait --wait-timeout 240 backend
if errorlevel 1 (
  echo Startup did not reach readiness. Check the following container list and backend logs.
  docker compose ps -a
  docker compose logs --tail=60 backend otel-collector tempo redis
  exit /b 1
)
echo NOTE: If startup logs say trace export was disabled, restart backend after the collector is ready.
echo Backend: http://127.0.0.1:8081
echo Actuator: http://127.0.0.1:8082/actuator/health
echo Prometheus: http://127.0.0.1:9090/targets
echo Grafana: http://127.0.0.1:3000
docker compose ps
