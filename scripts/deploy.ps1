<#
.SYNOPSIS
    Repeatable build-and-upload script for ScoreDeck Android apps to connected end devices via ADB.

.DESCRIPTION
    Automatically discovers all `:apps:*` modules from settings.gradle.kts, builds the requested
    variant in a single Gradle invocation, and installs the APKs onto one or all connected Android
    devices (USB or Wireless ADB).

.PARAMETER Apps
    App module names to deploy (e.g. -Apps hub,flipseven). Defaults to all `:apps:*` modules
    declared in settings.gradle.kts.

.PARAMETER Exclude
    App module names to skip (e.g. -Exclude template).

.PARAMETER Variant
    Build variant to assemble and install: 'debug' (default) or 'release'.

.PARAMETER Serial
    Target ADB device serial or host:port (e.g. -Serial 192.168.1.42:5555).

.PARAMETER Connect
    Optional Wireless ADB endpoint(s) (host:port) to connect via `adb connect` before deploying.
    Supports repeated values and comma-separated lists.

.PARAMETER AllDevices
    Install the selected apps onto every online connected Android device (ideal for local multiplayer testing).

.PARAMETER SkipBuild
    Skip Gradle compilation and install the already-built APKs from build/outputs/apk.

.PARAMETER CleanBuild
    Run Gradle `clean` before assembling the APKs.

.PARAMETER CleanInstall
    Uninstall each app from the target device before installing (resets app data and resolves signature conflicts).

.PARAMETER GrantPermissions
    Pass `-g` to `adb install` to grant all runtime permissions automatically (requires device support).

.PARAMETER Launch
    Launch the installed app(s) on the target device after installation succeeds.

.PARAMETER List
    List discovered app modules (with versions and APK status) and connected ADB devices, then exit.

.PARAMETER DryRun
    Print the Gradle and ADB commands that would run without executing them.

.EXAMPLE
    .\scripts\deploy.ps1
    Builds and uploads all apps (debug) to the connected device.

.EXAMPLE
    .\scripts\deploy.ps1 -Apps hub,flipseven -AllDevices
    Builds and uploads Hub and Flip 7 to all connected devices.

.EXAMPLE
    .\scripts\deploy.ps1 -SkipBuild -CleanInstall -Launch -Apps hub
    Re-installs the existing Hub APK cleanly and launches it.

.EXAMPLE
    .\scripts\deploy.ps1 -Connect 192.168.1.50:5555,192.168.1.51:5555 -AllDevices -Apps flipseven
    Connects multiple Wireless ADB devices and deploys Flip 7 to all online devices.
#>
[CmdletBinding()]
param(
    [string[]]$Apps = @(),
    [string[]]$Exclude = @(),
    [ValidateSet('debug', 'release')]
    [string]$Variant = 'debug',
    [string]$Serial = '',
    [string[]]$Connect = @(),
    [switch]$AllDevices,
    [switch]$SkipBuild,
    [switch]$CleanBuild,
    [switch]$CleanInstall,
    [switch]$GrantPermissions,
    [switch]$Launch,
    [switch]$List,
    [switch]$DryRun
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$SettingsFile = Join-Path $RepoRoot 'settings.gradle.kts'
$VersionsFile = Join-Path $RepoRoot 'versions.properties'
$LocalPropsFile = Join-Path $RepoRoot 'local.properties'
$GradleWrapper = Join-Path $RepoRoot 'gradlew.bat'

function Write-Step {
    param([string]$Message)
    Write-Host ""
    Write-Host "==> $Message" -ForegroundColor Cyan
}

function Write-Ok {
    param([string]$Message)
    Write-Host "  [OK] $Message" -ForegroundColor Green
}

function Write-Warn {
    param([string]$Message)
    Write-Host "  [WARN] $Message" -ForegroundColor Yellow
}

function Write-Err {
    param([string]$Message)
    Write-Host "  [FAIL] $Message" -ForegroundColor Red
}

function Split-CommaList {
    param([string[]]$Values)
    $result = New-Object System.Collections.Generic.List[string]
    foreach ($item in $Values) {
        if ([string]::IsNullOrWhiteSpace($item)) { continue }
        foreach ($part in ($item -split ',')) {
            $trimmed = $part.Trim()
            if ($trimmed.Length -gt 0) {
                $normalized = $trimmed -replace '^:apps:', '' -replace '^apps[/:]', ''
                if (-not $result.Contains($normalized)) {
                    $result.Add($normalized)
                }
            }
        }
    }
    return $result.ToArray()
}

function Resolve-AdbPath {
    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($cmd) {
        return $cmd.Source
    }

    $sdkCandidates = New-Object System.Collections.Generic.List[string]

    if (Test-Path $LocalPropsFile) {
        foreach ($line in (Get-Content -Path $LocalPropsFile)) {
            $trimmed = $line.Trim()
            if ($trimmed -match '^sdk\.dir\s*=\s*(.+)$') {
                $rawPath = $Matches[1].Trim()
                # Unescape Java .properties escaping (e.g. C\:\\Users\\...)
                $unescaped = $rawPath -replace '\\:', ':' -replace '\\\\', '\'
                $sdkCandidates.Add($unescaped)
            }
        }
    }

    if ($env:ANDROID_HOME) { $sdkCandidates.Add($env:ANDROID_HOME) }
    if ($env:ANDROID_SDK_ROOT) { $sdkCandidates.Add($env:ANDROID_SDK_ROOT) }
    if ($env:LOCALAPPDATA) { $sdkCandidates.Add((Join-Path $env:LOCALAPPDATA 'Android\Sdk')) }

    foreach ($sdk in $sdkCandidates) {
        if ([string]::IsNullOrWhiteSpace($sdk)) { continue }
        $candidate = Join-Path $sdk 'platform-tools\adb.exe'
        if (Test-Path $candidate) {
            return (Resolve-Path $candidate).Path
        }
    }

    throw "Could not locate 'adb.exe'. Add Android platform-tools to PATH or set sdk.dir in local.properties."
}

function Invoke-Adb {
    param(
        [string]$AdbPath,
        [string[]]$Arguments
    )

    $prevPref = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        $outputLines = & $AdbPath @Arguments 2>&1 | ForEach-Object { $_.ToString() }
        $exitCode = $LASTEXITCODE
    }
    finally {
        $ErrorActionPreference = $prevPref
    }

    return [pscustomobject]@{
        ExitCode = $exitCode
        Output   = ($outputLines -join "`n").Trim()
        Lines    = @($outputLines)
    }
}

function Read-VersionsProperties {
    $map = @{}
    if (-not (Test-Path $VersionsFile)) { return $map }
    foreach ($line in (Get-Content -Path $VersionsFile)) {
        $trimmed = $line.Trim()
        if ([string]::IsNullOrEmpty($trimmed) -or $trimmed.StartsWith('#')) { continue }
        $eqIdx = $trimmed.IndexOf('=')
        if ($eqIdx -gt 0) {
            $k = $trimmed.Substring(0, $eqIdx).Trim()
            $v = $trimmed.Substring($eqIdx + 1).Trim()
            $map[$k] = $v
        }
    }
    return $map
}

function Get-DiscoveredApps {
    if (-not (Test-Path $SettingsFile)) {
        throw "Could not find settings.gradle.kts at $SettingsFile"
    }

    $versions = Read-VersionsProperties
    $discovered = New-Object System.Collections.Generic.List[object]
    $content = Get-Content -Path $SettingsFile -Raw
    $matches = [regex]::Matches($content, '(?m)^\s*include\(\s*":apps:([A-Za-z0-9_-]+)"\s*\)')

    foreach ($m in $matches) {
        $name = $m.Groups[1].Value
        $moduleDir = Join-Path $RepoRoot (Join-Path 'apps' $name)
        $buildFile = Join-Path $moduleDir 'build.gradle.kts'
        if (-not (Test-Path $buildFile)) { continue }

        $buildText = Get-Content -Path $buildFile -Raw
        $appId = ''
        if ($buildText -match 'applicationId\s*=\s*"([^"]+)"') {
            $appId = $Matches[1]
        }
        elseif ($buildText -match 'namespace\s*=\s*"([^"]+)"') {
            $appId = $Matches[1]
        }

        $verName = if ($versions.ContainsKey("apps.$name.versionName")) { $versions["apps.$name.versionName"] } else { '?' }
        $verCode = if ($versions.ContainsKey("apps.$name.versionCode")) { $versions["apps.$name.versionCode"] } else { '?' }

        $discovered.Add([pscustomobject]@{
            Name          = $name
            GradleModule  = ":apps:$name"
            ModuleDir     = $moduleDir
            ApplicationId = $appId
            VersionName   = $verName
            VersionCode   = $verCode
        })
    }

    return $discovered.ToArray()
}

function Resolve-ApkPath {
    param(
        [pscustomobject]$App,
        [string]$BuildVariant
    )

    $apkDir = Join-Path $App.ModuleDir (Join-Path 'build\outputs\apk' $BuildVariant)
    if (-not (Test-Path $apkDir)) {
        return $null
    }

    $metadataFile = Join-Path $apkDir 'output-metadata.json'
    if (Test-Path $metadataFile) {
        try {
            $meta = Get-Content -Path $metadataFile -Raw | ConvertFrom-Json
            if ($meta.elements -and $meta.elements.Count -gt 0 -and $meta.elements[0].outputFile) {
                $candidate = Join-Path $apkDir $meta.elements[0].outputFile
                if (Test-Path $candidate) {
                    return (Resolve-Path $candidate).Path
                }
            }
        }
        catch {
            # Fall back to file globbing below
        }
    }

    $preferred = Join-Path $apkDir "$($App.Name)-$BuildVariant.apk"
    if (Test-Path $preferred) {
        return (Resolve-Path $preferred).Path
    }

    $anyApk = Get-ChildItem -Path $apkDir -Filter '*.apk' -File -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
    if ($anyApk) {
        return $anyApk.FullName
    }

    return $null
}

function Get-AdbDevices {
    param([string]$AdbPath)

    $res = Invoke-Adb -AdbPath $AdbPath -Arguments @('devices', '-l')
    if ($res.ExitCode -ne 0) {
        throw "adb devices failed (exit $($res.ExitCode)): $($res.Output)"
    }

    $devices = New-Object System.Collections.Generic.List[object]
    foreach ($line in $res.Lines) {
        $trimmed = $line.Trim()
        if ([string]::IsNullOrEmpty($trimmed)) { continue }
        if ($trimmed.StartsWith('List of devices') -or $trimmed.StartsWith('*')) { continue }

        if ($trimmed -match '^(\S+)\s+(\S+)(.*)$') {
            $serialVal = $Matches[1]
            $stateVal = $Matches[2]
            $rest = $Matches[3]
            $model = ''
            if ($rest -match 'model:(\S+)') {
                $model = $Matches[1]
            }
            $devices.Add([pscustomobject]@{
                Serial = $serialVal
                State  = $stateVal
                Model  = $model
                Raw    = $trimmed
            })
        }
    }

    return $devices.ToArray()
}

function Format-CommandArgs {
    param([string]$Executable, [string[]]$Arguments)
    $quoted = foreach ($a in $Arguments) {
        if ($a -match '\s') { "`"$a`"" } else { $a }
    }
    return "$Executable $($quoted -join ' ')"
}

# --- Main ---

$allApps = @(Get-DiscoveredApps)
if ($allApps.Count -eq 0) {
    throw "No `:apps:*` modules found in $SettingsFile."
}

$requestedApps = @(Split-CommaList -Values $Apps)
$excludedApps = @(Split-CommaList -Values $Exclude)
$connectTargets = @(Split-CommaList -Values $Connect)

if ($requestedApps.Count -gt 0) {
    $availableNames = @($allApps | ForEach-Object { $_.Name })
    $unknown = @($requestedApps | Where-Object { $availableNames -notcontains $_ })
    if ($unknown.Count -gt 0) {
        throw "Unknown app(s): $($unknown -join ', '). Available apps: $($availableNames -join ', ')"
    }
    $selectedApps = @($allApps | Where-Object { $requestedApps -contains $_.Name })
}
else {
    $selectedApps = @($allApps)
}

if ($excludedApps.Count -gt 0) {
    $selectedApps = @($selectedApps | Where-Object { $excludedApps -notcontains $_.Name })
}

if ($selectedApps.Count -eq 0) {
    throw "No apps selected after applying filters."
}

$adbPath = Resolve-AdbPath

if ($connectTargets.Count -gt 0) {
    $failedConnectTargets = New-Object System.Collections.Generic.List[string]
    foreach ($target in $connectTargets) {
        Write-Step "Connecting to Wireless ADB endpoint $target"
        if ($DryRun) {
            Write-Host "  [DRY-RUN] $(Format-CommandArgs -Executable $adbPath -Arguments @('connect', $target))"
        }
        else {
            $connRes = Invoke-Adb -AdbPath $adbPath -Arguments @('connect', $target)
            Write-Host "  $($connRes.Output)"
            if ($connRes.ExitCode -ne 0 -or $connRes.Output -match 'failed|cannot|unable') {
                if ($AllDevices) {
                    Write-Warn "Failed to connect to Wireless ADB device '$target' (continuing due to -AllDevices)."
                    $failedConnectTargets.Add($target)
                    continue
                }
                throw "Failed to connect to Wireless ADB device '$target'."
            }
        }
    }

    if ($AllDevices -and $failedConnectTargets.Count -gt 0) {
        Write-Warn "Could not connect to: $($failedConnectTargets -join ', '). Deployment will continue for currently online devices."
    }

    if ([string]::IsNullOrWhiteSpace($Serial) -and -not $AllDevices) {
        if ($connectTargets.Count -eq 1) {
            $Serial = $connectTargets[0]
        }
        else {
            throw "Multiple -Connect endpoints supplied. Also pass -AllDevices or specify -Serial <id>."
        }
    }
}

$allDevicesList = @(Get-AdbDevices -AdbPath $adbPath)
$onlineDevices = @($allDevicesList | Where-Object { $_.State -eq 'device' })
$problemDevices = @($allDevicesList | Where-Object { $_.State -ne 'device' })

if ($List) {
    Write-Step "Discovered App Modules ($Variant variant)"
    $appTable = foreach ($app in $allApps) {
        $apk = Resolve-ApkPath -App $app -BuildVariant $Variant
        [pscustomobject]@{
            App           = $app.Name
            Module        = $app.GradleModule
            ApplicationId = $app.ApplicationId
            Version       = "$($app.VersionName) ($($app.VersionCode))"
            ApkReady      = if ($apk) { 'Yes' } else { 'No' }
        }
    }
    $appTable | Format-Table -AutoSize

    Write-Step "Connected ADB Devices ($adbPath)"
    if ($allDevicesList.Count -eq 0) {
        Write-Warn "No devices attached."
    }
    else {
        $allDevicesList | Select-Object Serial, State, Model | Format-Table -AutoSize
    }
    exit 0
}

# Resolve target device(s)
foreach ($pd in $problemDevices) {
    $hint = if ($pd.State -eq 'unauthorized') {
        'unlock the phone and accept the USB debugging prompt'
    }
    else {
        'reconnect the cable or restart adb'
    }
    Write-Warn "Ignoring device '$($pd.Serial)' (state: $($pd.State)) - $hint"
}

$targetDevices = @()
if ($AllDevices) {
    if ($onlineDevices.Count -eq 0) {
        if ($DryRun) {
            $targetDevices = @([pscustomobject]@{ Serial = '<connected-device>'; State = 'device'; Model = 'dry-run' })
        }
        else {
            throw "No online Android devices found. Connect a device with USB debugging enabled or pass -Connect <ip:port>."
        }
    }
    else {
        $targetDevices = $onlineDevices
    }
}
elseif (-not [string]::IsNullOrWhiteSpace($Serial)) {
    $matched = @($onlineDevices | Where-Object { $_.Serial -eq $Serial })
    if ($matched.Count -eq 0) {
        if ($DryRun) {
            $targetDevices = @([pscustomobject]@{ Serial = $Serial; State = 'device'; Model = 'dry-run' })
        }
        else {
            $avail = if ($onlineDevices.Count -gt 0) {
                ($onlineDevices | ForEach-Object { "$($_.Serial) ($($_.Model))" }) -join ', '
            }
            else {
                'none'
            }
            throw "Requested device '$Serial' is not online. Online devices: $avail"
        }
    }
    else {
        $targetDevices = $matched
    }
}
else {
    if ($onlineDevices.Count -eq 1) {
        $targetDevices = $onlineDevices
    }
    elseif ($onlineDevices.Count -eq 0) {
        if ($DryRun) {
            $targetDevices = @([pscustomobject]@{ Serial = '<connected-device>'; State = 'device'; Model = 'dry-run' })
        }
        else {
            throw "No online Android devices found. Connect a device with USB debugging enabled or pass -Connect <ip:port>."
        }
    }
    else {
        Write-Host ""
        Write-Err "Multiple online devices detected. Specify one with -Serial <id> or deploy to all with -AllDevices:"
        $onlineDevices | Select-Object Serial, Model | Format-Table -AutoSize
        exit 1
    }
}

$variantCap = $Variant.Substring(0, 1).ToUpperInvariant() + $Variant.Substring(1)

Write-Step "Deployment Plan"
Write-Host "  Apps     : $(($selectedApps | ForEach-Object { "$($_.Name) (v$($_.VersionName))" }) -join ', ')"
Write-Host "  Variant  : $Variant"
Write-Host "  Devices  : $(($targetDevices | ForEach-Object { if ($_.Model) { "$($_.Serial) [$($_.Model)]" } else { $_.Serial } }) -join ', ')"
Write-Host "  ADB      : $adbPath"

# Step 1: Build selected apps in a single Gradle invocation
if (-not $SkipBuild) {
    if (-not (Test-Path $GradleWrapper)) {
        throw "Gradle wrapper not found at $GradleWrapper"
    }

    $gradleTasks = New-Object System.Collections.Generic.List[string]
    if ($CleanBuild) {
        foreach ($app in $selectedApps) {
            $gradleTasks.Add("$($app.GradleModule):clean")
        }
    }
    foreach ($app in $selectedApps) {
        $gradleTasks.Add("$($app.GradleModule):assemble$variantCap")
    }

    Write-Step "Building APKs via Gradle"
    $gradleCmd = Format-CommandArgs -Executable $GradleWrapper -Arguments $gradleTasks.ToArray()
    Write-Host "  $gradleCmd"

    if (-not $DryRun) {
        Push-Location $RepoRoot
        try {
            & $GradleWrapper @($gradleTasks.ToArray())
            if ($LASTEXITCODE -ne 0) {
                throw "Gradle build failed with exit code $LASTEXITCODE."
            }
        }
        finally {
            Pop-Location
        }
        Write-Ok "Build completed."
    }
    else {
        Write-Host "  [DRY-RUN] Skipping Gradle execution."
    }
}
else {
    Write-Step "Skipping Gradle build (-SkipBuild)"
}

# Step 2: Verify APK paths
$resolvedApks = @{}
foreach ($app in $selectedApps) {
    $apkPath = Resolve-ApkPath -App $app -BuildVariant $Variant
    if (-not $apkPath) {
        if ($DryRun) {
            $apkPath = Join-Path $app.ModuleDir "build\outputs\apk\$Variant\$($app.Name)-$Variant.apk"
        }
        else {
            throw "Built APK not found for $($app.GradleModule) ($Variant). Run without -SkipBuild first."
        }
    }
    if ($apkPath -like '*-unsigned.apk') {
        Write-Warn "$($app.Name): APK '$apkPath' is unsigned and will likely be rejected by Android unless signingConfig is configured."
    }
    $resolvedApks[$app.Name] = $apkPath
}

# Step 3: Upload / install to target device(s)
$results = New-Object System.Collections.Generic.List[object]
$hasFailure = $false

foreach ($dev in $targetDevices) {
    $devLabel = if ($dev.Model) { "$($dev.Serial) ($($dev.Model))" } else { $dev.Serial }
    Write-Step "Uploading to $devLabel"

    foreach ($app in $selectedApps) {
        $apkPath = $resolvedApks[$app.Name]

        if ($CleanInstall -and -not [string]::IsNullOrWhiteSpace($app.ApplicationId)) {
            $uninstallArgs = @('-s', $dev.Serial, 'uninstall', $app.ApplicationId)
            if ($DryRun) {
                Write-Host "  [DRY-RUN] $(Format-CommandArgs -Executable $adbPath -Arguments $uninstallArgs)"
            }
            else {
                $unRes = Invoke-Adb -AdbPath $adbPath -Arguments $uninstallArgs
                if ($unRes.ExitCode -eq 0) {
                    Write-Host "  Uninstalled existing $($app.ApplicationId)"
                }
                else {
                    Write-Host "  Package $($app.ApplicationId) not currently installed (continuing)."
                }
            }
        }

        $installArgs = New-Object System.Collections.Generic.List[string]
        $installArgs.Add('-s')
        $installArgs.Add($dev.Serial)
        $installArgs.Add('install')
        $installArgs.Add('-r')
        if ($Variant -eq 'debug') {
            $installArgs.Add('-d')
        }
        if ($GrantPermissions) {
            $installArgs.Add('-g')
        }
        $installArgs.Add($apkPath)

        if ($DryRun) {
            Write-Host "  [DRY-RUN] $(Format-CommandArgs -Executable $adbPath -Arguments $installArgs.ToArray())"
            $status = 'DRY-RUN'
        }
        else {
            $apkSizeMb = [math]::Round((Get-Item $apkPath).Length / 1MB, 1)
            Write-Host "  Installing $($app.Name) v$($app.VersionName) ($apkSizeMb MB)..."
            $instRes = Invoke-Adb -AdbPath $adbPath -Arguments $installArgs.ToArray()
            if ($instRes.ExitCode -eq 0 -and $instRes.Output -match 'Success') {
                Write-Ok "$($app.Name) ($($app.ApplicationId)) installed."
                $status = 'OK'
            }
            else {
                $hasFailure = $true
                $status = 'FAILED'
                Write-Err "$($app.Name) failed to install:"
                Write-Host "    $($instRes.Output)" -ForegroundColor DarkRed
                if ($instRes.Output -match 'INSTALL_FAILED_UPDATE_INCOMPATIBLE') {
                    Write-Warn "Signature mismatch detected. Re-run with -CleanInstall to replace the existing installation."
                }
            }
        }

        if ($Launch -and ($status -eq 'OK' -or $status -eq 'DRY-RUN') -and -not [string]::IsNullOrWhiteSpace($app.ApplicationId)) {
            $launchArgs = @('-s', $dev.Serial, 'shell', 'am', 'start', '-n', "$($app.ApplicationId)/.MainActivity")
            if ($DryRun) {
                Write-Host "  [DRY-RUN] $(Format-CommandArgs -Executable $adbPath -Arguments $launchArgs)"
            }
            else {
                $launchRes = Invoke-Adb -AdbPath $adbPath -Arguments $launchArgs
                if ($launchRes.ExitCode -eq 0) {
                    Write-Ok "Launched $($app.ApplicationId)/.MainActivity"
                }
                else {
                    Write-Warn "Installed, but failed to launch $($app.ApplicationId): $($launchRes.Output)"
                }
            }
        }

        $results.Add([pscustomobject]@{
            Device        = $dev.Serial
            App           = $app.Name
            Version       = "$($app.VersionName) ($($app.VersionCode))"
            ApplicationId = $app.ApplicationId
            Status        = $status
        })
    }
}

Write-Step "Deployment Summary"
$results | Format-Table -AutoSize

if ($hasFailure) {
    exit 1
}
