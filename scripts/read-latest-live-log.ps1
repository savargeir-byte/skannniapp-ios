param(
    [string]$Dir = 'C:\APK_SKRAR\NEW',
    [int]$Tail = 200
)

$ErrorActionPreference = 'SilentlyContinue'

$live = Get-ChildItem -Path $Dir -Filter 'live_*.log' -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1

if (-not $live) {
    Write-Host ("NO_LOG in " + $Dir) -ForegroundColor Yellow
    Get-ChildItem -Path $Dir -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending | Select-Object -First 10 | Format-Table -AutoSize
    exit 0
}

Write-Host ("LIVE_FILE: " + $live.FullName) -ForegroundColor Green
Write-Host '---TAIL---' -ForegroundColor Cyan
Get-Content -Path $live.FullName -Tail $Tail

Write-Host '---FILTERED---' -ForegroundColor Cyan
Select-String -Path $live.FullName -Pattern 'MlKit|TextRecognizer|com\.google\.mlkit|ocr|CameraX|Analyzer|Invoice|Parser|Firebase|Firestore|Storage|AppCheck|denied|PERMISSION|Exception|error' -AllMatches |
    Select-Object -Last 80 |
    ForEach-Object { $_.Line }
