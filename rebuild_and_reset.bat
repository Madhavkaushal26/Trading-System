@echo off
REM ============================================================================
REM Database Reset and Service Rebuild Script
REM ============================================================================
REM This script:
REM 1. Resets the database (deletes all test data)
REM 2. Rebuilds all three services
REM Use this before running tests to ensure clean state
REM ============================================================================

echo.
echo ====================================================================
echo  DATABASE RESET AND SERVICE REBUILD
echo ====================================================================
echo.

REM Reset Database
echo [1/4] RESETTING DATABASE...
psql -h localhost -U postgres -d trading_system -f "cleanup_database.sql"
if %errorlevel% neq 0 (
    echo ERROR: Database reset failed!
    echo Make sure PostgreSQL is running and credentials are correct.
    exit /b 1
)
echo     ✓ Database cleaned - all test data removed
echo.

REM Rebuild Services
echo [2/4] REBUILDING ORDER SERVICE...
cd order-service
mvn clean package -q -DskipTests
if %errorlevel% neq 0 (
    echo ERROR: order-service build failed!
    exit /b 1
)
cd ..
echo     ✓ order-service built successfully
echo.

echo [3/4] REBUILDING EXECUTION SERVICE...
cd execution-service
mvn clean package -q -DskipTests
if %errorlevel% neq 0 (
    echo ERROR: execution-service build failed!
    exit /b 1
)
cd ..
echo     ✓ execution-service built successfully
echo.

echo [4/4] REBUILDING MATCHING ENGINE...
cd matching-engine-service
mvn clean package -q -DskipTests
if %errorlevel% neq 0 (
    echo ERROR: matching-engine-service build failed!
    exit /b 1
)
cd ..
echo     ✓ matching-engine-service built successfully
echo.

echo ====================================================================
echo  REBUILD COMPLETE
echo ====================================================================
echo.
echo Next steps:
echo   1. Start services manually or use: start_services.bat
echo   2. Or run full test suite: run_all_tests.bat
echo.

pause
