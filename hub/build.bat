@echo off
setlocal
cd /d "%~dp0"
if "%ANDROID_SDK%"=="" set "ANDROID_SDK=%LOCALAPPDATA%\Android\Sdk"
set "AJ=%ANDROID_SDK%\platforms\android-34\android.jar"
set "BT=%ANDROID_SDK%\build-tools\36.0.0"
if not exist "%AJ%" (echo ERROR: Android SDK platform 34 not found. Set ANDROID_SDK. & exit /b 1)
if not exist "%BT%\lib\d8.jar" (echo ERROR: build-tools 36.0.0 not found. & exit /b 1)
rem Source APKs: %APKS_DIR%, else .\apks, else ..\apks (Gilla-Mods repo layout).
if "%APKS_DIR%"=="" if exist apks\cne.apk set "APKS_DIR=apks"
if "%APKS_DIR%"=="" if exist ..\apks\CNE.apk set "APKS_DIR=..\apks"
if "%APKS_DIR%"=="" set "APKS_DIR=apks"
set "SRC_CNE=%APKS_DIR%\cne.apk"
if not exist "%SRC_CNE%" set "SRC_CNE=%APKS_DIR%\CNE.apk"
set "SRC_DEROOTIFY=%APKS_DIR%\derootify.apk"
if not exist "%SRC_DEROOTIFY%" set "SRC_DEROOTIFY=%APKS_DIR%\DeRootify-v1.0.2.apk"
set "SRC_LIGHTNING=%APKS_DIR%\lightning.apk"
if not exist "%SRC_LIGHTNING%" set "SRC_LIGHTNING=%APKS_DIR%\LightningLauncher.apk"
set "SRC_SPOOMZ=%APKS_DIR%\spoomz.apk"
if not exist "%SRC_SPOOMZ%" set "SRC_SPOOMZ=%APKS_DIR%\SpoomzLauncher_(1).apk"
set "SRC_ZAKO=%APKS_DIR%\zako.apk"
if not exist "%SRC_ZAKO%" set "SRC_ZAKO=%APKS_DIR%\ZakoLauncher-1.0.7-515899 (1).apk"
if not exist "%SRC_CNE%" (echo ERROR: CNE.apk not found under "%APKS_DIR%". Run apks\CNE\reassemble.bat first. & exit /b 1)
if not exist "%SRC_DEROOTIFY%" (echo ERROR: DeRootify APK not found under "%APKS_DIR%". & exit /b 1)
if not exist "%SRC_LIGHTNING%" (echo ERROR: LightningLauncher APK not found under "%APKS_DIR%". & exit /b 1)
if not exist "%SRC_SPOOMZ%" (echo ERROR: SpoomzLauncher APK not found under "%APKS_DIR%". & exit /b 1)
if not exist "%SRC_ZAKO%" (echo ERROR: ZakoLauncher APK not found under "%APKS_DIR%". & exit /b 1)
if exist build rmdir /s /q build
if exist dist rmdir /s /q dist
mkdir build\gen build\classes build\dex build\assets\apks dist
copy /y "%SRC_CNE%" build\assets\apks\cne.apk >nul
copy /y "%SRC_DEROOTIFY%" build\assets\apks\derootify.apk >nul
copy /y "%SRC_LIGHTNING%" build\assets\apks\lightning.apk >nul
copy /y "%SRC_SPOOMZ%" build\assets\apks\spoomz.apk >nul
copy /y "%SRC_ZAKO%" build\assets\apks\zako.apk >nul
echo [1/7] resources
"%BT%\aapt2.exe" compile --dir app\res -o build\res.zip || exit /b 1
"%BT%\aapt2.exe" link -o build\base.apk -I "%AJ%" --manifest app\AndroidManifest.xml -R build\res.zip -A build\assets --java build\gen -0 apk --auto-add-overlay || exit /b 1
echo [2/7] javac
javac --release 11 -encoding UTF-8 -classpath "%AJ%" -d build\classes app\java\com\gillahub\app\ApkInstaller.java app\java\com\gillahub\app\Catalog.java app\java\com\gillahub\app\MainActivity.java build\gen\com\gillahub\app\R.java || exit /b 1
echo [3/7] d8
jar cf build\classes.jar -C build\classes . || exit /b 1
java -cp "%BT%\lib\d8.jar" com.android.tools.r8.D8 --release --min-api 29 --lib "%AJ%" --output build\dex build\classes.jar || exit /b 1
echo [4/7] pack
python tools\apkpack.py build\base.apk build\dex\classes.dex build\unsigned.apk || exit /b 1
echo [5/7] zipalign
"%BT%\zipalign.exe" -f -p 4 build\unsigned.apk build\aligned.apk || exit /b 1
echo [6/7] sign
set "KS=keystore\gilla-hub.jks"
if not exist "%KS%" (
  if not exist keystore mkdir keystore
  keytool -genkeypair -keystore "%KS%" -storepass android -keypass android -alias gillahub -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Gilla Hub, O=Gilla Hub, C=US" || exit /b 1
)
java -cp "%BT%\lib\apksigner.jar" com.android.apksigner.ApkSignerTool sign --ks "%KS%" --ks-key-alias gillahub --ks-pass pass:android --key-pass pass:android --out dist\GillaHub.apk build\aligned.apk || exit /b 1
echo [7/7] verify
java -cp "%BT%\lib\apksigner.jar" com.android.apksigner.ApkSignerTool verify --print-certs dist\GillaHub.apk || exit /b 1
echo Built dist\GillaHub.apk
