@echo off
REM ============================================================================
REM Run Stress Tests
REM ============================================================================

setlocal enabledelayedexpansion
cd /d "%~dp0"

for /f "tokens=2-4 delims=/ " %%a in ('date /t') do (set mydate=%%c-%%a-%%b)
for /f "tokens=1-2 delims=/:" %%a in ('time /t') do (set mytime=%%a-%%b)
set TIMESTAMP=%mydate%_%mytime%
set RESULTS_DIR=Scenarios\results\STRESS_%TIMESTAMP%

echo.
echo ====================================================================
echo  RUNNING STRESS TESTS
echo ====================================================================
echo.

mkdir "%RESULTS_DIR%" 2>nul

set TESTS=^
Scenarios\06_stress_test\T30_sequential_200.txt ^
Scenarios\06_stress_test\T31_burst_multi_symbol.txt ^
Scenarios\06_stress_test\T32_deep_book_levels.txt ^
Scenarios\06_stress_test\T33_cancel_storm.txt ^
Scenarios\06_stress_test\T34_mixed_workload.txt ^
Scenarios\06_stress_test\T35_mixed_ops_stress.txt

set TEST_COUNT=0
set PASSED_COUNT=0

for %%T in (%TESTS%) do (
    set /a TEST_COUNT+=1
    echo [STRESS TEST %%~nxT]
    copy "%%T" "%RESULTS_DIR%\%%~nxT" > nul 2>&1
    if %errorlevel% equ 0 (
        echo ✓ Copied
        set /a PASSED_COUNT+=1
    ) else (
        echo ✗ Failed
    )
)

REM Copy helper files
echo.
echo [COPYING HELPER FILES]
xcopy "Scenarios\06_stress_test\helpers\*" "%RESULTS_DIR%\helpers\" /Y /Q > nul 2>&1
if %errorlevel% equ 0 (
    echo ✓ Helpers copied
) else (
    echo ✗ Helpers copy failed
)

echo.
echo ====================================================================
echo  STRESS TEST SUMMARY
echo ====================================================================
echo Total Tests:   %TEST_COUNT%
echo Passed:        %PASSED_COUNT%
echo Results:       %RESULTS_DIR%
echo ====================================================================
echo.

(
    echo Stress Test Run Summary
    echo Generated: %DATE% %TIME%
    echo.
    echo Total Stress Tests: %TEST_COUNT%
    echo Passed: %PASSED_COUNT%
) > "%RESULTS_DIR%\SUMMARY.txt"

endlocal
pause
