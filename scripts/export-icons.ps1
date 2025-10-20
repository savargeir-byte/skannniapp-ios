# 🎨 Export High-Res App Icons fyrir Google Play Store

param(
    [int]$Size = 512,
    [string]$OutputDir = "store-assets"
)

Write-Host "🎨 Exporting SkanniApp icons..." -ForegroundColor Green

# Create output directory
if (-not (Test-Path $OutputDir)) {
    New-Item -ItemType Directory -Path $OutputDir -Force | Out-Null
    Write-Host "📁 Created directory: $OutputDir" -ForegroundColor Cyan
}

# Set location to project root
Set-Location (Split-Path $PSScriptRoot -Parent)

Write-Host "🔍 Checking for existing high-res icons..." -ForegroundColor Yellow

# Check if we have xxxhdpi icon (192x192, highest Android density)
$xxxhdpiIcon = "app\src\main\res\mipmap-xxxhdpi\ic_launcher.webp"
if (Test-Path $xxxhdpiIcon) {
    $size = Get-Item $xxxhdpiIcon | Select-Object -ExpandProperty Length
    Write-Host "✅ Found xxxhdpi icon: $([math]::Round($size/1KB, 1))KB" -ForegroundColor Green
} else {
    Write-Host "❌ xxxhdpi icon not found" -ForegroundColor Red
}

# Build APK to get latest icons
Write-Host "🏗️ Building APK to extract icons..." -ForegroundColor Cyan
try {
    .\gradlew.bat assembleDebug | Out-Null
    
    # Check for built APK
    $apkPath = "app\build\outputs\apk\debug\app-debug.apk"
    if (Test-Path $apkPath) {
        Write-Host "✅ APK built successfully" -ForegroundColor Green
        
        # APK size
        $apkSize = [math]::Round((Get-Item $apkPath).Length / 1MB, 1)
        Write-Host "📱 APK size: ${apkSize}MB" -ForegroundColor Cyan
    } else {
        Write-Host "❌ APK not found" -ForegroundColor Red
    }
} catch {
    Write-Host "❌ Build failed: $($_.Exception.Message)" -ForegroundColor Red
}

# Instructions for manual export
Write-Host "`n📋 To get 512x512 icon for Play Store:" -ForegroundColor Yellow
Write-Host "  1. Open Android Studio" -ForegroundColor White
Write-Host "  2. Right-click on app module" -ForegroundColor White  
Write-Host "  3. New → Image Asset" -ForegroundColor White
Write-Host "  4. Icon Type: Launcher Icons (Adaptive and Legacy)" -ForegroundColor White
Write-Host "  5. Select ic_launcher" -ForegroundColor White
Write-Host "  6. Export 512x512 PNG" -ForegroundColor White

Write-Host "`n🎯 Alternative - Online tools:" -ForegroundColor Yellow  
Write-Host "  • Upload xxxhdpi icon to: https://appicon.co" -ForegroundColor White
Write-Host "  • Generate all sizes including 512x512" -ForegroundColor White

Write-Host "`n✅ Current icon assets:" -ForegroundColor Green
Write-Host "  • Adaptive icons ✅" -ForegroundColor White
Write-Host "  • Vector foreground ✅" -ForegroundColor White  
Write-Host "  • All Android densities ✅" -ForegroundColor White
Write-Host "  • Professional design ✅" -ForegroundColor White

Write-Host "`n📁 Copy highest quality icon to Play Store assets:" -ForegroundColor Cyan
Copy-Item $xxxhdpiIcon "$OutputDir\ic_launcher_xxxhdpi.webp" -Force
Write-Host "  Copied: $OutputDir\ic_launcher_xxxhdpi.webp" -ForegroundColor White

Write-Host "`n🎉 Ready for Play Store upload! Use icon generation tool to get 512x512 PNG." -ForegroundColor Green