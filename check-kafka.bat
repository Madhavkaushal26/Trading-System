@echo off
setlocal

echo ========================================
echo   Check Kafka Broker Status
echo ========================================
echo.

REM Check if Docker is running
docker info >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] Docker is not running. Start Docker first.
    pause
    exit /b 1
)

echo Checking Kafka broker API versions...
docker exec kafka kafka-broker-api-versions --bootstrap-server localhost:9092

if %errorlevel% neq 0 (
    echo.
    echo [ERROR] Kafka broker not responding!
    echo.
    echo Solutions:
    echo   1. Run: docker-compose down
    echo   2. Wait 10 seconds
    echo   3. Run: docker-compose up -d
    echo   4. Wait 60 seconds for Kafka to fully start
    echo   5. Try this script again
    echo.
    pause
    exit /b 1
)

echo.
echo [OK] Kafka broker is ready and responding
echo.
echo Listing topics...
docker exec kafka kafka-topics --list --bootstrap-server localhost:9092

echo.
pause
