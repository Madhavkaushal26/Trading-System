@echo off
REM ============================================================================
REM Replace placeholders in stress test files
REM ============================================================================

setlocal enabledelayedexpansion

cd /d "%~dp0"

echo.
echo ====================================================================
echo  REPLACING PLACEHOLDERS IN STRESS TESTS
echo ====================================================================
echo.

REM Replace placeholders in all test files
set "SEARCH_SENDER={{SENDER_COMP_ID}}"
set "REPLACE_SENDER=MINIFIX_CLIENT"
set "SEARCH_TARGET={{TARGET_COMP_ID}}"
set "REPLACE_TARGET=EXEC_SERVER"
set "SEARCH_HOST={{OMS_HOST}}"
set "REPLACE_HOST=localhost"
set "SEARCH_PORT={{OMS_PORT}}"
set "REPLACE_PORT=8081"

for %%F in (Scenarios\06_stress_test\T30_sequential_200.txt Scenarios\06_stress_test\T31_burst_multi_symbol.txt Scenarios\06_stress_test\T32_deep_book_levels.txt Scenarios\06_stress_test\T33_cancel_storm.txt Scenarios\06_stress_test\T34_mixed_workload.txt Scenarios\06_stress_test\T35_mixed_ops_stress.txt) do (
    echo Updating: %%F
    
    REM Use PowerShell for reliable find-and-replace
    powershell -Command "(Get-Content '%%F') -replace '\{\{SENDER_COMP_ID\}\}', 'MINIFIX_CLIENT' -replace '\{\{TARGET_COMP_ID\}\}', 'EXEC_SERVER' -replace '\{\{OMS_HOST\}\}', 'localhost' -replace '\{\{OMS_PORT\}\}', '8081' | Set-Content '%%F'"
)

echo.
echo ====================================================================
echo  ✓ Placeholders replaced
echo ====================================================================
echo.
echo SenderCompID:  MINIFIX_CLIENT
echo TargetCompID:  EXEC_SERVER
echo OMS_HOST:      localhost
echo OMS_PORT:      8081
echo.

pause
