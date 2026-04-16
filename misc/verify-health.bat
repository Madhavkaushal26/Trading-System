@echo off
REM verify-health.bat
REM Script to check the health of all microservices via Spring Boot Actuator endpoints

echo Verifying health of all microservices...
echo.

REM Check order-service (8081)
echo Checking order-service (http://localhost:8081/actuator/health)...
curl -s http://localhost:8081/actuator/health | find "UP" > nul
if %ERRORLEVEL% equ 0 (
    echo   [OK] order-service is HEALTHY
) else (
    echo   [DOWN] order-service is DOWN or unreachable
)

REM Check matching-engine-service (8082)
echo Checking matching-engine-service (http://localhost:8082/actuator/health)...
curl -s http://localhost:8082/actuator/health | find "UP" > nul
if %ERRORLEVEL% equ 0 (
    echo   [OK] matching-engine-service is HEALTHY
) else (
    echo   [DOWN] matching-engine-service is DOWN or unreachable
)

REM Check execution-service (8083)
echo Checking execution-service (http://localhost:8083/actuator/health)...
curl -s http://localhost:8083/actuator/health | find "UP" > nul
if %ERRORLEVEL% equ 0 (
    echo   [OK] execution-service is HEALTHY
) else (
    echo   [DOWN] execution-service is DOWN or unreachable
)

REM Check pricing-service (8084)
echo Checking pricing-service (http://localhost:8084/actuator/health)...
curl -s http://localhost:8084/actuator/health | find "UP" > nul
if %ERRORLEVEL% equ 0 (
    echo   [OK] pricing-service is HEALTHY
) else (
    echo   [DOWN] pricing-service is DOWN or unreachable
)

REM Check ws-gateway-service (8085)
echo Checking ws-gateway-service (http://localhost:8085/actuator/health)...
curl -s http://localhost:8085/actuator/health | find "UP" > nul
if %ERRORLEVEL% equ 0 (
    echo   [OK] ws-gateway-service is HEALTHY
) else (
    echo   [DOWN] ws-gateway-service is DOWN or unreachable
)

REM Check fix-gateway-service (9876)
echo Checking fix-gateway-service (http://localhost:9876/actuator/health)...
curl -s http://localhost:9876/actuator/health | find "UP" > nul
if %ERRORLEVEL% equ 0 (
    echo   [OK] fix-gateway-service is HEALTHY
) else (
    echo   [DOWN] fix-gateway-service is DOWN or unreachable
)

echo.
echo Health verification complete.
echo.
pause
