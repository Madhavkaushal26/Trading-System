@echo off
setlocal

echo ========================================
echo   Debug Execution Service  
echo ========================================
echo.
echo This script rebuilds ONLY the Execution Service
echo with full error output (not quiet mode).
echo.

REM Stop any existing Execution Service on port 8083
echo Stopping any running Execution Service...
for /f "tokens=5" %%a in ('netstat -aon ^| findstr :8083 ^| findstr LISTENING') do (
    taskkill /f /pid %%a >nul 2>&1
)
echo [OK] Port 8083 cleared
echo.

REM Build with FULL output (remove -q flag to see all errors)
echo Rebuilding Execution Service with full error output...
echo.
call mvn clean package -DskipTests -pl trading-events-lib,execution-service -am

if %errorlevel% neq 0 (
    echo.
    echo [ERROR] Build failed with errors shown above.
    echo.
    echo Common issues:
    echo   - Missing dependencies in pom.xml
    echo   - Java version mismatch
    echo   - Kafka connection issues
    echo.
    pause
    exit /b 1
)

echo.
echo [OK] Execution Service built successfully
echo.
echo Starting Execution Service...
java -jar execution-service\target\execution-service-1.0.0.jar

pause
