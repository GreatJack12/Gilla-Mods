@echo off
setlocal
set "SCRIPT_DIR=%~dp0"
set "OUT=%~1"
if "%OUT%"=="" set "OUT=%SCRIPT_DIR%..\CNE.apk"
set "EXPECTED=fbea9a2345454749c4066e5a05e318e553baa3e82c0dda2f96134b77a8cefbab"

echo Reassembling CNE.apk -^> "%OUT%"
copy /b "%SCRIPT_DIR%CNE.apk.part00"+"%SCRIPT_DIR%CNE.apk.part01"+"%SCRIPT_DIR%CNE.apk.part02"+"%SCRIPT_DIR%CNE.apk.part03" "%OUT%" >nul
if errorlevel 1 (
  echo ERROR: Failed to reassemble CNE.apk.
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
