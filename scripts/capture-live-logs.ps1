param(
    [int]$Seconds = 150,
    [string]$PackageName = 'is.iceveflausnir.skanniapp'
)

$ErrorActionPreference = 'Stop'

# Resolve ADB
$adb = 'C:\Users\Computer\AppData\Local\Android\Sdk\platform-tools\adb.exe'
if (-not (Test-Path -LiteralPath $adb)) { $adb = 'adb' }

# Ensure output dir
$logDir = 'C:\APK_SKRAR\NEW'
if (-not (Test-Path -LiteralPath $logDir)) {
    New-Item -ItemType Directory -Path $logDir -Force | Out-Null
}

# Start server and (re)launch app
& $adb start-server | Out-Null
& $adb shell monkey -p $PackageName -c android.intent.category.LAUNCHER 1 | Out-Null

# Find PID with retries
$appPid = ''
for ($i = 0; $i -lt 20 -and -not $appPid; $i++) {
    Start-Sleep -Milliseconds 300
    $p = (& $adb shell pidof -s $PackageName) 2>$null
    if ($p) { $appPid = $p.Trim() }
}

# Prepare output file
$ts = Get-Date -Format 'yyyyMMdd_HHmmss'
$raw = Join-Path $logDir ("live_" + $ts + ".log")

Write-Host ("[LIVE] Writing to: " + $raw)
if ($appPid) { Write-Host ("[LIVE] App PID: " + $appPid) }
Write-Host ("[LIVE] Capturing for ~" + $Seconds + "s ... do your scan now.")

# Build args
$logArgs = @('logcat','-v','time')
if ($appPid) { $logArgs += @('--pid', $appPid) }

# Start logcat as child process with redirected output
$proc = Start-Process -FilePath $adb -ArgumentList $logArgs -NoNewWindow -RedirectStandardOutput $raw -PassThru

# Wait, then stop
Start-Sleep -Seconds $Seconds
if ($proc -and -not $proc.HasExited) {
    try { $proc.Kill() } catch {}
}

Write-Host ("[LIVE] Capture finished: " + $raw)

# Brief summary tail
if (Test-Path -LiteralPath $raw) {
    Write-Host "[LIVE] Last 20 lines:" -ForegroundColor Cyan
    Get-Content -Tail 20 -Path $raw | ForEach-Object { $_ }
}
