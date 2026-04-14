@echo off
setlocal

echo ========================================
echo   Check PostgreSQL Status
echo ========================================
echo.

REM Check if Docker is running
docker info >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] Docker is not running. Start Docker first.
    pause
    exit /b 1
)

echo Checking PostgreSQL is accepting connections...
docker exec postgres pg_isready -U postgres

if %errorlevel% neq 0 (
    echo.
    echo [WARNING] PostgreSQL is not ready yet.
    echo.
    echo Waiting 30 more seconds...
    timeout /t 30 /nobreak >nul
    echo Trying again...
    docker exec postgres pg_isready -U postgres
    if %errorlevel% neq 0 (
        echo.
        echo [ERROR] PostgreSQL still not responding!
        echo.
        echo Solutions:
        echo   1. Run: docker-compose down -v
        echo   2. Run: docker-compose up -d
        echo   3. Wait 90 seconds for PostgreSQL to fully initialize
        echo   4. Try this script again
        echo.
        pause
        exit /b 1
    )
)

echo [OK] PostgreSQL is ready and accepting connections
echo.
echo Checking if database 'trading_system' exists...
docker exec postgres psql -U postgres -d trading_system -c "SELECT 1" >nul 2>&1

if %errorlevel% neq 0 (
    echo [ERROR] Database 'trading_system' does not exist or init.sql failed
    pause
    exit /b 1
)

echo [OK] Database 'trading_system' exists
echo.
echo Checking tables...
docker exec postgres psql -U postgres -d trading_system -c "\dt"

echo.
pause
