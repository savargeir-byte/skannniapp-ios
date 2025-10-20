@echo off
echo 🚀 Building SkanniApp Release for Google Play Store...

REM Check if keystore exists
if not exist "keystore.properties" (
    echo ❌ keystore.properties not found!
    echo Run: .\scripts\write-keystore-properties.ps1
    pause
    exit /b 1
)

echo 🏗️ Building signed release APK...

REM Try build without daemon to avoid SSL issues
gradlew.bat --offline assembleRelease 2>nul
if %ERRORLEVEL% neq 0 (
    echo 🌐 Offline build failed, trying online...
    gradlew.bat --no-daemon assembleRelease
)

if %ERRORLEVEL% equ 0 (
    echo ✅ Release APK built successfully!
    echo 📁 Location: app\build\outputs\apk\release\app-release.apk
    
    if exist "app\build\outputs\apk\release\app-release.apk" (
        for %%I in ("app\build\outputs\apk\release\app-release.apk") do (
            set /a size=%%~zI/1024/1024
            echo 📱 APK size: !size!MB
        )
    )
) else (
    echo ❌ Build failed!
    echo Check Android SDK and keystore configuration
    pause
    exit /b 1
)

echo.
echo 🎯 Next steps:
echo   1. Test APK on device/emulator
echo   2. Build AAB: gradlew.bat bundleRelease
echo   3. Upload to Play Console

pause