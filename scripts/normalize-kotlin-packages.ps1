param(
  [string]$Root = "C:\GitHub\New-SkanniApp\app\src\main\java"
)

$ErrorActionPreference = 'Stop'

function Write-Info($m){ Write-Host "[INFO] $m" -ForegroundColor Cyan }
function Write-Ok($m){ Write-Host "[OK]   $m" -ForegroundColor Green }
function Write-Warn($m){ Write-Host "[WARN] $m" -ForegroundColor Yellow }

$files = Get-ChildItem -Path $Root -Recurse -File -Filter *.kt
if(-not $files){ Write-Warn "No .kt files found under $Root"; exit 0 }

$fixed = 0
foreach($f in $files){
  try{
    $text = Get-Content -Path $f.FullName -Raw -Encoding UTF8
    if(-not $text){ continue }

    # Normalize BOM and any leading non-ASCII characters at file start
    $original = $text
    # Remove UTF-8 BOM if present
    if($text.StartsWith([char]0xFEFF)){
      $text = $text.Substring(1)
    }

    # If first line contains 'package', normalize the line to 'package <identifier>'
    $lines = $text -split "`r?`n"
    if($lines.Length -gt 0 -and $lines[0] -match 'package\s+([A-Za-z0-9_\.]+)'){
      $pkg = $Matches[1]
      $newFirst = "package $pkg"
      if($lines[0] -ne $newFirst){
        $lines[0] = $newFirst
        $text = ($lines -join "`r`n")
      }
    }

    if($text -ne $original){
      [System.IO.File]::WriteAllText($f.FullName, $text, (New-Object System.Text.UTF8Encoding($false)))
      $fixed++
    }
  } catch {
    Write-Warn "Failed to process $($f.FullName): $_"
  }
}

Write-Ok "Normalized package headers in $fixed files"