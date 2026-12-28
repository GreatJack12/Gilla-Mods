@echo off
setlocal
cd /d "%~dp0"
if "%ANDROID_SDK%"=="" set "ANDROID_SDK=%LOCALAPPDATA%\Android\Sdk"
set "AJ=%ANDROID_SDK%\platforms\android-34\android.jar"
set "BT=%ANDROID_SDK%\build-tools\36.0.0"
if not exist "%AJ%" (echo ERROR: Android SDK platform 34 not found. Set ANDROID_SDK. & exit /b 1)
if not exist "%BT%\lib\d8.jar" (echo ERROR: build-tools 36.0.0 not found. & exit /b 1)
rem Inputs: .\apks\cne.apk + .\apks\zako.apk, else %APKS_DIR%, else ..\apks (Gilla-Mods repo layout).
if "%APKS_DIR%"=="" set "APKS_DIR=apks"
set "SRC_CNE="
if exist apks\cne.apk set "SRC_CNE=apks\cne.apk"
if not defined SRC_CNE if exist "%APKS_DIR%\cne.apk" set "SRC_CNE=%APKS_DIR%\cne.apk"
if not defined SRC_CNE if exist ..\apks\CNE.apk set "SRC_CNE=..\apks\CNE.apk"
if not defined SRC_CNE (echo ERROR: CNE.apk not found. In the repo run apks\CNE\reassemble.bat first. & exit /b 1)
set "SRC_ZAKO="
if exist apks\zako.apk set "SRC_ZAKO=apks\zako.apk"
if not defined SRC_ZAKO if exist "%APKS_DIR%\zako.apk" set "SRC_ZAKO=%APKS_DIR%\zako.apk"
if not defined SRC_ZAKO if exist ..\apks\zako.apk set "SRC_ZAKO=..\apks\zako.apk"
if not defined SRC_ZAKO if exist ..\apks\ZakoLauncher-1.0.7-515899 (1).apk set "SRC_ZAKO=..\apks\ZakoLauncher-1.0.7-515899 (1).apk"
if not defined SRC_ZAKO (echo ERROR: Original Zako APK not found. Put it at apks\zako.apk or set APKS_DIR. & exit /b 1)
if exist build rmdir /s /q build
if exist dist rmdir /s /q dist
mkdir build\gen build\classes build\dex build\assets\apks dist
copy /y "%SRC_CNE%" build\assets\apks\cne.apk >nul
python tools\payload_extract.py "%SRC_ZAKO%" build\assets\payload.dat || exit /b 1
echo [1/7] resources
"%BT%\aapt2.exe" compile --dir app\res -o build\res.zip || exit /b 1
"%BT%\aapt2.exe" link -o build\base.apk -I "%AJ%" --manifest app\AndroidManifest.xml -R build\res.zip -A build\assets --java build\gen -0 apk -0 dat --auto-add-overlay || exit /b 1
echo [2/7] javac
javac --release 11 -encoding UTF-8 -classpath "%AJ%" -d build\classes app\java\com\fr0gz\rooted\ApkInstaller.java app\java\com\fr0gz\rooted\MainActivity.java app\java\com\fr0gz\rooted\Payload.java app\java\com\fr0gz\rooted\RootShell.java build\gen\com\fr0gz\rooted\R.java || exit /b 1
echo [3/7] d8
jar cf build\classes.jar -C build\classes . || exit /b 1
java -cp "%BT%\lib\d8.jar" com.android.tools.r8.D8 --release --min-api 29 --lib "%AJ%" --output build\dex build\classes.jar || exit /b 1
echo [4/7] pack
python tools\apkpack.py build\base.apk build\dex\classes.dex build\unsigned.apk || exit /b 1
echo [5/7] zipalign
"%BT%\zipalign.exe" -f -p 4 build\unsigned.apk build\aligned.apk || exit /b 1
echo [6/7] sign
set "KS=keystore\fr0gz-hub.jks"
if not exist "%KS%" (
  if not exist keystore mkdir keystore
  keytool -genkeypair -keystore "%KS%" -storepass android -keypass android -alias fr0gz -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Fr0gz Hub, O=Fr0gz Hub, C=US" || exit /b 1
)
java -cp "%BT%\lib\apksigner.jar" com.android.apksigner.ApkSignerTool sign --ks "%KS%" --ks-key-alias fr0gz --ks-pass pass:android --key-pass pass:android --out dist\Fr0gzRooted.apk build\aligned.apk || exit /b 1
echo [7/7] verify
java -cp "%BT%\lib\apksigner.jar" com.android.apksigner.ApkSignerTool verify --print-certs dist\Fr0gzRooted.apk || exit /b 1
echo Built dist\Fr0gzRooted.apk
