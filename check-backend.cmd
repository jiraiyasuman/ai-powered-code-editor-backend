@echo off
setlocal
cd /d "%~dp0"
docker compose ps -a
echo.
echo Actuator readiness:
curl.exe -sS --max-time 8 http://127.0.0.1:8082/actuator/health/readiness
echo.
echo OTLP receiver empty request - expected HTTP 200:
curl.exe -sS -o NUL -w "%%{http_code}\n" --max-time 5 -H "Content-Type: application/json" -d "{}" http://127.0.0.1:4318/v1/traces
echo Prometheus targets: http://127.0.0.1:9090/targets
echo Grafana: http://127.0.0.1:3000
