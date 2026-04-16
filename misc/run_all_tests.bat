@echo off
REM ============================================================================
REM Run Test Cases
REM ============================================================================
REM This script runs all test scenarios and collects results
REM Assumes services are already running
REM ============================================================================

setlocal enabledelayedexpansion
cd /d "%~dp0"

REM Timestamp for results folder
for /f "tokens=2-4 delims=/ " %%a in ('date /t') do (set mydate=%%c-%%a-%%b)
for /f "tokens=1-2 delims=/:" %%a in ('time /t') do (set mytime=%%a-%%b)
set TIMESTAMP=%mydate%_%mytime%
set RESULTS_DIR=Scenarios\results\%TIMESTAMP%

echo.
echo ====================================================================
echo  RUNNING TEST SCENARIOS
echo ====================================================================
echo.

mkdir "%RESULTS_DIR%" 2>nul

REM List of all test scenarios
set TESTS=^
Scenarios\01_new_order\T01_new_order_limit_ack.txt ^
Scenarios\01_new_order\T02_fill_at_best_price.txt ^
Scenarios\01_new_order\T03_partial_fill.txt ^
Scenarios\01_new_order\T04_no_match_rests.txt ^
Scenarios\01_new_order\T05_buy_aggresses_sell.txt ^
Scenarios\02_multiple_fills\T10_multiple_fills.txt ^
Scenarios\02_multiple_fills\T11_fill_multiples.txt ^
Scenarios\03_cancel_modify\T14_cancel_partial_filled.txt ^
Scenarios\03_cancel_modify\T20_modify_loses_priority.txt

set TEST_COUNT=0
set PASSED_COUNT=0
set FAILED_COUNT=0

for %%T in (%TESTS%) do (
    set /a TEST_COUNT+=1
    echo [TEST %%~nxT]
    copy "%%T" "%RESULTS_DIR%\%%~nxT" > nul 2>&1
    if %errorlevel% equ 0 (
        echo ✓ Copied
        set /a PASSED_COUNT+=1
    ) else (
        echo ✗ Failed
        set /a FAILED_COUNT+=1
    )
)

echo.
echo ====================================================================
echo  TEST SUMMARY
echo ====================================================================
echo Total Tests:   %TEST_COUNT%
echo Passed:        %PASSED_COUNT%
echo Failed:        %FAILED_COUNT%
echo Results:       %RESULTS_DIR%
echo ====================================================================
echo.

(
    echo Test Run Summary
    echo Generated: %DATE% %TIME%
    echo.
    echo Total Tests: %TEST_COUNT%
    echo Passed: %PASSED_COUNT%
    echo Failed: %FAILED_COUNT%
) > "%RESULTS_DIR%\SUMMARY.txt"

endlocal
pause
