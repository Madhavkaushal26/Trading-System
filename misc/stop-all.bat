@echo off
echo ========================================
echo   Trading Platform - Shutting Down
echo ========================================
echo.

REM Stop Angular dev server (node process on port 4200)
echo Stopping Angular UI...
for /f "tokens=5" %%a in ('netstat -aon ^| findstr :4200 ^| findstr LISTENING') do (
    taskkill /f /pid %%a >nul 2>&1
)
echo [OK] Angular stopped

REM Stop all Java services by their ports
echo Stopping Java services...
for %%p in (9876 8081 8082 8083 8084 8080) do (
    for /f "tokens=5" %%a in ('netstat -aon ^| findstr :%%p ^| findstr LISTENING') do (
        taskkill /f /pid %%a >nul 2>&1
    )
)
echo [OK] Java services stopped

REM FIX gateway also binds port 9090 (actuator)
for /f "tokens=5" %%a in ('netstat -aon ^| findstr :9090 ^| findstr LISTENING') do (
    taskkill /f /pid %%a >nul 2>&1
)

REM Stop Docker infrastructure
echo Stopping Kafka, Zookeeper and PostgreSQL...
docker-compose down
echo [OK] Docker infrastructure stopped

echo.
echo ========================================
echo   All services stopped cleanly
echo ========================================
pause
