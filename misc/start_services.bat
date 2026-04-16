@echo off
REM ============================================================================
REM Start All Services Script
REM ============================================================================
REM Starts all three microservices in separate command windows
REM ============================================================================

echo.
echo ====================================================================
echo  STARTING ALL SERVICES
echo ====================================================================
echo.

cd /d "%~dp0"

echo Starting Order Service on port 8081...
start "Order Service (8081)" cmd /k "cd order-service && java -jar target/order-service-1.0.0.jar"

timeout /t 3 /nobreak > nul

echo Starting Execution Service on port 8083...
start "Execution Service (8083)" cmd /k "cd execution-service && java -jar target/execution-service-1.0.0.jar"

timeout /t 3 /nobreak > nul

echo Starting Matching Engine on port 8082...
start "Matching Engine (8082)" cmd /k "cd matching-engine-service && java -jar target/matching-engine-service-1.0.0.jar"

echo.
echo ====================================================================
echo  SERVICES STARTED
echo ====================================================================
echo.
echo Order Service:     http://localhost:8081
echo Matching Engine:   http://localhost:8082
echo Execution Service: http://localhost:8083
echo.
echo Services are running in background windows.
echo Close each window to stop that service.
echo.

echo Waiting 10 seconds for services to fully initialize...
timeout /t 10 /nobreak > nul

echo Services should be ready. You can now run tests with: run_all_tests.bat
echo.

pause
