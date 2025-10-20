# 🚀 Build Release APK/AAB fyrir Google Play Store

param(
    [switch]$AAB,  # Build Android App Bundle (.aab) instead of APK
    [switch]$Clean # Clean build
)

Write-Host "🏗️ Building SkanniApp for Google Play Store..." -ForegroundColor Green

# Set location to project root
Set-Location (Split-Path $PSScriptRoot -Parent)

# Clean if requested
if ($Clean) {
    Write-Host "🧹 Cleaning project..." -ForegroundColor Yellow
    .\gradlew.bat clean
}

# Check if keystore exists
if (-not (Test-Path "keystore.properties")) {
    Write-Host "❌ keystore.properties not found!" -ForegroundColor Red
    Write-Host "Run: .\scripts\write-keystore-properties.ps1" -ForegroundColor Yellow
    exit 1
}

# Build release
try {
    if ($AAB) {
        Write-Host "📦 Building Android App Bundle (.aab)..." -ForegroundColor Cyan
        .\gradlew.bat bundleRelease
        
        $aabPath = "app\build\outputs\bundle\release\app-release.aab"
        if (Test-Path $aabPath) {
            $size = [math]::Round((Get-Item $aabPath).Length / 1MB, 2)
            Write-Host "✅ AAB built successfully: $size MB" -ForegroundColor Green
            Write-Host "📁 Location: $aabPath" -ForegroundColor Cyan
        }
    } else {
        Write-Host "📱 Building signed APK..." -ForegroundColor Cyan
        .\gradlew.bat assembleRelease
        
        $apkPath = "app\build\outputs\apk\release\app-release.apk"
        if (Test-Path $apkPath) {
            $size = [math]::Round((Get-Item $apkPath).Length / 1MB, 2)
            Write-Host "✅ APK built successfully: $size MB" -ForegroundColor Green
            Write-Host "📁 Location: $apkPath" -ForegroundColor Cyan
        }
    }
    
    Write-Host "🎉 Release build complete!" -ForegroundColor Green
    
    # Show next steps
    Write-Host "`n📋 Next steps:" -ForegroundColor Yellow
    if ($AAB) {
        Write-Host "  1. Upload .aab file to Google Play Console" -ForegroundColor White
        Write-Host "  2. Fill out store listing information" -ForegroundColor White
        Write-Host "  3. Complete Data Safety declaration" -ForegroundColor White
    } else {
        Write-Host "  1. Test APK on device/emulator" -ForegroundColor White
        Write-Host "  2. Build AAB for Play Store: .\scripts\build-release.ps1 -AAB" -ForegroundColor White
    }
    
} catch {
    Write-Host "❌ Build failed: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}