Write-Host "🎨 SkanniApp Icon Export" -ForegroundColor Green

# Create store-assets directory
New-Item -ItemType Directory -Path "store-assets" -Force | Out-Null

# Copy highest quality icon
$source = "app\src\main\res\mipmap-xxxhdpi\ic_launcher.webp"
if (Test-Path $source) {
    Copy-Item $source "store-assets\ic_launcher_high_res.webp" -Force
    $size = [math]::Round((Get-Item $source).Length / 1KB, 1)
    Write-Host "✅ Copied high-res icon: ${size}KB" -ForegroundColor Green
    Write-Host "📁 Location: store-assets\ic_launcher_high_res.webp" -ForegroundColor Cyan
} else {
    Write-Host "❌ High-res icon not found" -ForegroundColor Red
}

Write-Host "`n📋 Next steps for 512x512 Play Store icon:" -ForegroundColor Yellow
Write-Host "1. Upload ic_launcher_high_res.webp to https://appicon.co" -ForegroundColor White
Write-Host "2. Generate 512x512 PNG version" -ForegroundColor White
Write-Host "3. Download and use for Play Store listing" -ForegroundColor White

Write-Host "`n✅ Icons ready for Play Store!" -ForegroundColor Green