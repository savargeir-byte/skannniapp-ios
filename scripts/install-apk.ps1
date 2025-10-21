param(
    [string]$ApkPath = "C:\GitHub\New-SkanniApp\release_artifacts\SkanniApp-v1.0.29-HybridOCR.apk",
    [string]$PackageName = "io.github.saeargeir.skanniapp",
    [string]$SdkRoot = "",
    [switch]$WaitForUninstall
)

$ErrorActionPreference = 'Stop'

function Write-Info($msg){ Write-Host "[INFO] $msg" -ForegroundColor Cyan }
function Write-Ok($msg){ Write-Host "[OK]   $msg" -ForegroundColor Green }
function Write-Warn($msg){ Write-Host "[WARN] $msg" -ForegroundColor Yellow }
function Write-Err($msg){ Write-Host "[ERR]  $msg" -ForegroundColor Red }

function Get-AdbPath {
    param([string]$SdkRoot)
    $candidates = @()

    if([string]::IsNullOrWhiteSpace($SdkRoot) -eq $false){
        $candidates += (Join-Path $SdkRoot 'platform-tools\adb.exe')
    }

    # Try to read local.properties for sdk.dir (unescape Windows path correctly)
    $localProps = Join-Path "$PSScriptRoot\.." 'local.properties'
    if(Test-Path $localProps){
        $sdkLine = Get-Content $localProps | Where-Object { $_ -match '^sdk.dir=' } | Select-Object -Last 1
        if($sdkLine){
            $sdkDir = ($sdkLine -replace '^sdk.dir=', '').Trim()
            # Convert from Gradle properties escaping: C\:\\Users\\... -> C:\Users\...
            $sdkDir = $sdkDir.Replace('\:', ':').Replace('\\', '\')
            if([string]::IsNullOrWhiteSpace($sdkDir) -eq $false){
                $candidates += (Join-Path $sdkDir 'platform-tools\adb.exe')
            }
        }
    }

    # Env vars
    if($env:ANDROID_SDK_ROOT){ $candidates += (Join-Path $env:ANDROID_SDK_ROOT 'platform-tools\adb.exe') }
    if($env:ANDROID_HOME){ $candidates += (Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe') }

    # Common default path for this workspace
    $candidates += 'C:\Users\Computer\AppData\Local\Android\Sdk\platform-tools\adb.exe'
    $candidates += 'C:\Android\platform-tools\adb.exe'

    foreach($c in $candidates | Select-Object -Unique){ if(Test-Path $c){ return $c } }
    throw "adb.exe not found. Install Android SDK Platform-Tools or set ANDROID_SDK_ROOT. Checked: $($candidates -join '; ')"
}

function Wait-For-Device {
    param([string]$adb)
    Write-Info "Starting ADB server"
    & $adb start-server | Out-Null

    Write-Info "Waiting for a device (enable USB debugging and accept RSA prompt if shown)..."
    $maxWaitSec = 300
    $elapsed = 0
    while($true){
        $out = & $adb devices 2>$null
        $lines = ($out -split "`r?`n") | Where-Object { $_ -match "`t(device|unauthorized|offline)$" }
        if($lines){
            if($lines -match "`tdevice$"){
                $serial = ($lines -match "`tdevice$" | ForEach-Object { ($_ -split "`t")[0] })[0]
                Write-Ok "Device detected: $serial"
                return
            }
            elseif($lines -match "`tunauthorized$"){
                Write-Warn "Device unauthorized. Check your phone and tap 'Allow USB debugging'."
            }
            elseif($lines -match "`toffline$"){
                Write-Warn "Device is offline. Reconnect cable or toggle USB debugging."
            }
        } else {
            Write-Info "No devices yet..."
        }
        Start-Sleep -Seconds 2
        $elapsed += 2
        if($elapsed -ge $maxWaitSec){ throw "Timed out waiting for device after $maxWaitSec seconds." }
    }
}

function Install-Apk {
    param([string]$adb, [string]$apk, [string]$pkg)

    if(!(Test-Path $apk)){ throw "APK not found at $apk" }
    Write-Info "Installing APK: $apk"

    $result = & $adb install -r "$apk" 2>&1
    Write-Host $result
    if($LASTEXITCODE -eq 0 -and ($result -match 'Success')){ Write-Ok "Installed successfully"; return }

    # Retry with downgrade allowed
    Write-Warn "Initial install failed. Retrying with -d (allow downgrade)..."
    $result = & $adb install -r -d "$apk" 2>&1
    Write-Host $result
    if($LASTEXITCODE -eq 0 -and ($result -match 'Success')){ Write-Ok "Installed successfully with -d"; return }

    # Uninstall and try again (with -d first, then without)
    Write-Warn "Attempting uninstall of $pkg, then reinstall..."
    & $adb uninstall $pkg | Out-Host
    $result = & $adb install -r -d "$apk" 2>&1
    Write-Host $result
    if($LASTEXITCODE -eq 0 -and ($result -match 'Success')){ Write-Ok "Installed successfully after uninstall with -d"; return }

    Write-Warn "Retrying plain install after uninstall..."
    $result = & $adb install -r "$apk" 2>&1
    Write-Host $result
    if($LASTEXITCODE -eq 0 -and ($result -match 'Success')){ Write-Ok "Installed successfully after uninstall"; return }

    throw "Install failed. See output above."
}

function Launch-App {
    param([string]$adb, [string]$pkg)
    Write-Info "Launching $pkg"
    & $adb shell monkey -p $pkg -c android.intent.category.LAUNCHER 1 | Out-Host
}

try {
    if(!(Test-Path $ApkPath)){
        throw "APK not found at $ApkPath. Update -ApkPath parameter."
    }

    Write-Info "Using APK: $ApkPath"
    Write-Info "Package: $PackageName"
    $adb = Get-AdbPath -SdkRoot $SdkRoot
    Write-Ok "ADB: $adb"

    Wait-For-Device -adb $adb

    if($WaitForUninstall){
        Write-Warn "If install fails due to version downgrade, please uninstall the app from all profiles (Owner/Work/Secure) on the phone. I'll keep trying automatically."
        $deadline = (Get-Date).AddMinutes(15)
        while((Get-Date) -lt $deadline){
            Write-Info "Attempting install with downgrade allowed (-d)..."
            $result = & $adb install -r -d "$ApkPath" 2>&1
            Write-Host $result
            if($LASTEXITCODE -eq 0 -and ($result -match 'Success')){
                Write-Ok "Installed successfully"
                Launch-App -adb $adb -pkg $PackageName
                Write-Ok "All done."
                exit 0
            }
            if(($result -join "`n") -match 'INSTALL_FAILED_VERSION_DOWNGRADE'){
                Write-Warn "Still installed on the device (newer version present). Please uninstall SkanniApp from all profiles, then I'll install automatically. Retrying in 5s..."
                Start-Sleep -Seconds 5
                continue
            }
            # Other failure - try uninstall then retry once per loop
            Write-Warn "Attempting uninstall then reinstall..."
            & $adb uninstall $PackageName | Out-Host
            $result = & $adb install -r -d "$ApkPath" 2>&1
            Write-Host $result
            if($LASTEXITCODE -eq 0 -and ($result -match 'Success')){
                Write-Ok "Installed successfully after uninstall"
                Launch-App -adb $adb -pkg $PackageName
                Write-Ok "All done."
                exit 0
            }
            Write-Warn "Install not yet successful. Retrying in 5s..."
            Start-Sleep -Seconds 5
        }
        throw "Timed out waiting for uninstall."
    } else {
        Install-Apk -adb $adb -apk $ApkPath -pkg $PackageName
        Launch-App -adb $adb -pkg $PackageName
        Write-Ok "All done."
    }
}
catch {
    Write-Err $_
    exit 1
}