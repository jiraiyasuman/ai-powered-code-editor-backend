@echo off
setlocal
for /L %%i in (1,1,30) do (
  curl.exe --fail --silent --max-time 2 http://127.0.0.1:9090/-/ready >nul 2>&1
  if not errorlevel 1 (
    curl.exe --fail --silent --max-time 2 http://127.0.0.1:3000/api/health >nul 2>&1
    if not errorlevel 1 (
      curl.exe --fail --silent --max-time 2 -H "Content-Type: application/json" -d "{}" http://127.0.0.1:4318/v1/traces >nul 2>&1
      if not errorlevel 1 (
        echo Prometheus, Grafana and OTLP HTTP receiver are responding.
        exit /b 0
      )
    )
  )
  timeout /t 1 /nobreak >nul
)
echo WARNING: One or more monitoring services are not ready. Check docker compose logs.
exit /b 1
