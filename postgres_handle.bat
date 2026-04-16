@echo off
setlocal enabledelayedexpansion

echo ========================================
echo   PostgreSQL Service Handler
echo ========================================
echo.
echo This script handles local PostgreSQL conflicts
echo with Docker port 5432.
echo.

REM --- Check if local PostgreSQL service exists ---
echo [*] Checking for local PostgreSQL service...
sc query postgresql-x64-16 >nul 2>&1
if %errorlevel% neq 0 (
    echo [INFO] No local PostgreSQL service found (postgresql-x64-16)
    echo.
    echo Your system is clean. You can safely run:
    echo   start-all.bat
    echo.
    pause
    exit /b 0
)

REM --- Check if service is running ---
for /f "tokens=3" %%A in ('sc query postgresql-x64-16 ^| find "STATE"') do set SERVICE_STATE=%%A

if "%SERVICE_STATE%"=="RUNNING" (
    echo [WARNING] Local PostgreSQL service is RUNNING
    echo This may conflict with Docker PostgreSQL on port 5432
    echo.
    echo [*] Stopping local PostgreSQL service...
    powershell -Command "Stop-Service postgresql-x64-16 -Force -ErrorAction SilentlyContinue"
    timeout /t 3 /nobreak >nul
    
    REM --- Verify it stopped ---
    for /f "tokens=3" %%A in ('sc query postgresql-x64-16 ^| find "STATE"') do set SERVICE_STATE=%%A
    if "%SERVICE_STATE%"=="STOPPED" (
        echo [OK] Local PostgreSQL service successfully STOPPED
    ) else (
        echo [ERROR] Failed to stop PostgreSQL service
        echo Please stop it manually: Services ^> postgresql-x64-16 ^> Right-click ^> Stop
        pause
        exit /b 1
    )
) else (
    echo [INFO] Local PostgreSQL service is already STOPPED
)

echo.
echo ========================================
echo   Setup Complete
echo ========================================
echo.
echo Docker PostgreSQL (port 5432) is now safe to use
echo You can now safely run:
echo   start-all.bat
echo.
pause
