@echo off
setlocal

echo ========================================
echo   Rebuild and Restart a Single Service
echo ========================================
echo.
echo Which service do you want to rebuild?
echo.
echo   1. fix-gateway-service    (port 9876 / 9090)
echo   2. order-service          (port 8081)
echo   3. matching-engine-service (port 8082)
echo   4. execution-service      (port 8083)
echo   5. pricing-service        (port 8084)
echo   6. ws-gateway-service     (port 8080)
echo   7. Rebuild ALL services
echo.
set /p choice=Enter number (1-7): 

if "%choice%"=="1" (
    set SERVICE=fix-gateway-service
    set PORT=9876
    set ALT_PORT=9090
    set JAR=fix-gateway-service-1.0.0.jar
    set TITLE=FIX Gateway [:9876]
)
if "%choice%"=="2" (
    set SERVICE=order-service
    set PORT=8081
    set JAR=order-service-1.0.0.jar
    set TITLE=Order Service [:8081]
)
if "%choice%"=="3" (
    set SERVICE=matching-engine-service
    set PORT=8082
    set JAR=matching-engine-service-1.0.0.jar
    set TITLE=Matching Engine [:8082]
)
if "%choice%"=="4" (
    set SERVICE=execution-service
    set PORT=8083
    set JAR=execution-service-1.0.0.jar
    set TITLE=Execution Service [:8083]
)
if "%choice%"=="5" (
    set SERVICE=pricing-service
    set PORT=8084
    set JAR=pricing-service-1.0.0.jar
    set TITLE=Pricing Service [:8084]
)
if "%choice%"=="6" (
    set SERVICE=ws-gateway-service
    set PORT=8080
    set JAR=ws-gateway-service-1.0.0.jar
    set TITLE=WS Gateway [:8080]
)
if "%choice%"=="7" (
    echo Rebuilding all services...
    call mvn clean package -DskipTests -q
    if %errorlevel% neq 0 (
        echo [ERROR] Build failed. Check errors above.
        pause
        exit /b 1
    )
    echo [OK] All services rebuilt. Run start-all.bat to restart.
    pause
    exit /b 0
)

if "%SERVICE%"=="" (
    echo Invalid choice. Exiting.
    pause
    exit /b 1
)

REM Step 1: Kill the process currently on that port
echo Stopping %SERVICE% on port %PORT%...
for /f "tokens=5" %%a in ('netstat -aon ^| findstr :%PORT% ^| findstr LISTENING') do (
    taskkill /f /pid %%a >nul 2>&1
)
REM For fix-gateway also kill the actuator port
if "%choice%"=="1" (
    for /f "tokens=5" %%a in ('netstat -aon ^| findstr :9090 ^| findstr LISTENING') do (
        taskkill /f /pid %%a >nul 2>&1
    )
)
echo [OK] Old process stopped

REM Step 2: Rebuild the module (always include trading-events-lib as dependency)
echo Building %SERVICE%...
call mvn clean package -DskipTests -q -pl trading-events-lib,%SERVICE% -am
if %errorlevel% neq 0 (
    echo [ERROR] Build failed. Check errors above.
    pause
    exit /b 1
)
echo [OK] Build successful

REM Step 3: Wait a moment then start the new jar
timeout /t 2 /nobreak >nul
start "%TITLE%" cmd /k "echo Restarting %SERVICE%... && java -jar %SERVICE%\target\%JAR%"

echo.
echo [OK] %SERVICE% restarted in new window
echo.
pause
