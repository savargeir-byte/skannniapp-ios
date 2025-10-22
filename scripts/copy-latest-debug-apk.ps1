param(
  [string]$SourceDir = "app\build\outputs\apk\debug",
  [string]$DestDir = "C:\APK_SKRAR\NEW"
)

$ErrorActionPreference = 'Stop'

# Try the provided SourceDir first; if not present, search recursively under app for latest debug APK
$apk = $null
if (Test-Path $SourceDir) {
  $apk = Get-ChildItem -Path $SourceDir -Filter *.apk | Sort-Object LastWriteTime -Descending | Select-Object -First 1
}

if ($null -eq $apk) {
  # Fallback: search under app for debug APKs
  $candidates = Get-ChildItem -Path "app" -Recurse -Filter *.apk -ErrorAction SilentlyContinue |
    Where-Object { $_.FullName -match "outputs\\apk\\debug" -or $_.Name -match "debug" }
  $apk = $candidates | Sort-Object LastWriteTime -Descending | Select-Object -First 1
}

if ($null -eq $apk) {
  Write-Error "No debug APKs found under app directory."
  exit 1
}

if (!(Test-Path $DestDir)) {
  New-Item -ItemType Directory -Path $DestDir | Out-Null
}

$stamp = Get-Date -Format 'yyyyMMdd_HHmmss'
$outPath = Join-Path $DestDir ("SkanniApp-debug-$stamp.apk")
Copy-Item -Path $apk.FullName -Destination $outPath -Force
Write-Output "Copied: $outPath"