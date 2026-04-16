@echo off
setlocal enabledelayedexpansion

echo ========================================
echo   Trading Platform - Starting Up
echo ========================================
echo.

REM --- Step 1: Check Docker is running ---
docker info >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] Docker Desktop is not running.
    echo Please start Docker Desktop and wait for it to fully load.
    echo Then run this script again.
    pause
    exit /b 1
)
echo [OK] Docker is running

REM --- Step 2: Verify containers are running ---
echo Checking if Docker containers are running...
docker ps | findstr "kafka" >nul
if %errorlevel% neq 0 (
    echo [WARNING] Docker containers are not running.
    echo Starting docker-compose...
    docker-compose up -d
    if %errorlevel% neq 0 (
        echo [ERROR] Failed to start docker-compose.
        echo Check your docker-compose.yml and try again.
        pause
        exit /b 1
    )
    echo [*] Waiting for containers to be ready...
    timeout /t 8 /nobreak >nul
    echo [OK] Docker containers started
) else (
    echo [OK] Containers are already running
)

REM --- Step 3: Build all Java services ---
echo.
echo Building all Java services (this may take a minute)...
call mvn clean package -DskipTests -q
if %errorlevel% neq 0 (
    echo [ERROR] Maven build failed.
    echo Fix the compilation errors shown above and run again.
    pause
    exit /b 1
)
echo [OK] All services built successfully

REM --- Step 4: Start services in order, each in its own window ---
echo.
echo Starting microservices...

REM FIX Gateway must start first — other services don't depend on it 
REM but MiniFix needs it on port 9876
start "FIX Gateway [:9876]" cmd /k "echo Starting FIX Gateway... && java -jar fix-gateway-service\target\fix-gateway-service-1.0.0.jar"
timeout /t 6 /nobreak >nul

REM Order Service — depends on Kafka and PostgreSQL (both already up)
start "Order Service [:8081]" cmd /k "echo Starting Order Service... && java -jar order-service\target\order-service-1.0.0.jar"
timeout /t 6 /nobreak >nul

REM Matching Engine — pure in-memory, no DB dependency
start "Matching Engine [:8082]" cmd /k "echo Starting Matching Engine... && java -jar matching-engine-service\target\matching-engine-service-1.0.0.jar"
timeout /t 5 /nobreak >nul

REM Execution Service — depends on Kafka and PostgreSQL
start "Execution Service [:8083]" cmd /k "echo Starting Execution Service... && java -jar execution-service\target\execution-service-1.0.0.jar"
timeout /t 5 /nobreak >nul

REM Pricing Service — pure compute, no DB
start "Pricing Service [:8084]" cmd /k "echo Starting Pricing Service... && java -jar pricing-service\target\pricing-service-1.0.0.jar"
timeout /t 5 /nobreak >nul

REM WS Gateway — start last, Angular will connect to this
start "WS Gateway [:8085]" cmd /k "echo Starting WS Gateway... && java -jar ws-gateway-service\target\ws-gateway-service-1.0.0.jar --server.port=8085"
timeout /t 8 /nobreak >nul

REM --- Step 5: Start Angular frontend ---
REM Use npx to run local Angular CLI (no global ng required)
start "Angular UI [:4200]" cmd /k "cd UI/trading-ui && npx ng serve --open"

REM --- Step 6: Wait a moment for services to initialize ---
timeout /t 5 /nobreak >nul

REM --- Step 7: Print summary ---
echo.
echo ========================================
echo   Trading Platform Started
echo ========================================
echo   FIX Gateway      -  port 9876  (FIX 4.4)
echo   Order Service    -  port 8081
echo   Matching Engine  -  port 8082
echo   Execution Svc    -  port 8083
echo   Pricing Service  -  port 8084
echo   WS Gateway       -  port 8085  (WebSocket)
echo   Angular UI       -  port 4200
echo   Kafka            -  port 9092
echo   PostgreSQL       -  port 5432
echo ========================================
echo.
echo   Browser will open at http://localhost:4200
echo   (give Angular 30-60 seconds to compile)
echo.
echo   MiniFix settings:
echo     Host:           localhost
echo     Port:           9876
echo     SenderCompID:   MINIFIX_CLIENT
echo     TargetCompID:   EXEC_SERVER
echo ========================================
echo.
pause
