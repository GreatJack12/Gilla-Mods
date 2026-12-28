@echo off
setlocal
rem Fr0gz Rooted build: runs build.sh (Git Bash or WSL is needed).
if not defined ANDROID_SDK (
  if exist "%LOCALAPPDATA%\Android\Sdk\platforms\android-34\android.jar" set "ANDROID_SDK=%LOCALAPPDATA%\Android\Sdk"
)
where sh >nul 2>nul
if errorlevel 1 (
  echo ERROR: "sh" was not found. Run build.sh from Git Bash or WSL.
  exit /b 1
)
sh "%~dp0build.sh" %*
