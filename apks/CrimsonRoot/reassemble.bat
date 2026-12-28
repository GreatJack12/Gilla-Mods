@echo off
setlocal
set "SCRIPT_DIR=%~dp0"
set "OUT=%~1"
if "%OUT%"=="" set "OUT=%SCRIPT_DIR%..\CrimsonRoot (1).apk"
set "EXPECTED=552ac597f426b33306cee8295e87a2e15f03b7e7161f2694a9c91d5a74c880c3"

echo Reassembling CrimsonRoot (1).apk -^> "%OUT%"
copy /b "%SCRIPT_DIR%CrimsonRoot.apk.part00"+"%SCRIPT_DIR%CrimsonRoot.apk.part01"+"%SCRIPT_DIR%CrimsonRoot.apk.part02"+"%SCRIPT_DIR%CrimsonRoot.apk.part03" "%OUT%" >nul
if errorlevel 1 (
  echo ERROR: Failed to reassemble CrimsonRoot (1).apk.
  exit /b 1
)

for /f "skip=1 tokens=1" %%H in ('certutil -hashfile "%OUT%" SHA256') do (
  set "ACTUAL=%%H"
  goto :verify
)

:verify
if /i "%ACTUAL%"=="%EXPECTED%" (
  echo OK: SHA-256 verified ^(%ACTUAL%^)
  exit /b 0
) else (
  echo ERROR: SHA-256 mismatch!
  echo   expected: %EXPECTED%
  echo   actual:   %ACTUAL%
  exit /b 1
)
