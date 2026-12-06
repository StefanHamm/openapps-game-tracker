<#
.SYNOPSIS
    Automated emulator screenshot capture and layout-wrapping audit tool for ScoreDeck.

.DESCRIPTION
    Boots a headless Android emulator (or reuses an already-running emulator), builds/installs
    `:apps:hub`, switches locales and logical screen widths (dp) / font scales, navigates through
    requested game counters, captures PNG screenshots, and automatically inspects each UI tree
    for text wrapping, sibling overlaps, and off-screen clipping.

    Never touches connected physical devices unless -Serial is explicitly provided.

.PARAMETER Games
    Game IDs to capture (comma-separated or array): 'all' (default), 'home', or any ':games:*'
    module name (e.g. scrabble, commander, flipseven, wizard, sushigo, spynet, kniffel).

.PARAMETER Locales
    App locales to test via Android per-app locale API (e.g. en, de, es, fr). Default: de.

.PARAMETER Widths
    Logical screen widths in dp (e.g. 392, 360). Applies matching `wm density` and always
    resets display density in a finally block. Default: 392.

.PARAMETER FontScales
    System font_scale values to test (e.g. 1.0, 1.15). Always resets to 1.0 when finished.
    Default: 1.0.

.PARAMETER Views
    'live' (default: live counter screens + key sub-views/sheets) or 'all' (also captures
    launchers and extra scrolled/secondary states).

.PARAMETER OutputDir
    Directory to write PNGs, report.json, and report.md. Defaults to
    build/screenshots/<yyyyMMdd-HHmmss> (already gitignored).

.PARAMETER Avd
    AVD name to boot when no emulator is online. Defaults to the first compact phone AVD
    (preferring Pixel_3a*) or the first available AVD.

.PARAMETER Serial
    Explicit ADB serial to target. If omitted, reuses an online emulator-* or boots an AVD.

.PARAMETER SkipBuild
    Skip Gradle `:apps:hub:assembleDebug` and install the existing debug APK.

.PARAMETER SkipInstall
    Skip APK installation (assumes the latest Hub debug build is already installed).

.PARAMETER KeepEmulator
    Leave an emulator booted by this script running for fast follow-up runs.

.PARAMETER StopEmulator
    Shut down the emulator after capturing (even if it was already running).

.PARAMETER IncludeXml
    Keep raw uiautomator XML dumps alongside each PNG for debugging.

.PARAMETER List
    List discovered games, available AVDs, and online emulators, then exit.

.EXAMPLE
    .\scripts\capture-screenshots.ps1 -Games scrabble -Locales en,de -Widths 392,360 -SkipBuild
    Captures Scrabble across English/German and 392dp/360dp widths using the existing APK.

.EXAMPLE
    .\scripts\capture-screenshots.ps1 -Games all -Locales de -Widths 392 -KeepEmulator
    Captures all counters in German at 392dp and leaves the emulator running for quick re-checks.

.EXAMPLE
    .\scripts\capture-screenshots.ps1 -Games scrabble,commander -Locales de -Widths 360 -OutputDir C:\tmp\audit
    Writes screenshots plus report.json and report.md to C:\tmp\audit.
#>
[CmdletBinding()]
param(
    [string[]]$Games = @('all'),
    [string[]]$Locales = @('de'),
    [int[]]$Widths = @(392),
    [double[]]$FontScales = @(1.0),
    [ValidateSet('live', 'all')]
    [string]$Views = 'live',
    [string]$OutputDir = '',
    [string]$Avd = '',
    [string]$Serial = '',
    [switch]$SkipBuild,
    [switch]$SkipInstall,
    [switch]$KeepEmulator,
    [switch]$StopEmulator,
    [switch]$IncludeXml,
    [switch]$List
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$SettingsFile = Join-Path $RepoRoot 'settings.gradle.kts'
$LocalPropsFile = Join-Path $RepoRoot 'local.properties'
$GradleWrapper = Join-Path $RepoRoot 'gradlew.bat'
$HubPackage = 'com.scoredeck.hub'
$HubActivity = 'com.scoredeck.hub/.MainActivity'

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

function Split-List {
    param([string[]]$Values)
    $list = New-Object System.Collections.Generic.List[string]
    foreach ($v in $Values) {
        if ([string]::IsNullOrWhiteSpace($v)) { continue }
        foreach ($part in ($v -split ',')) {
            $t = $part.Trim()
            if ($t.Length -gt 0 -and -not $list.Contains($t)) {
                $list.Add($t)
            }
        }
    }
    return $list.ToArray()
}

function Resolve-SdkDir {
    $candidates = New-Object System.Collections.Generic.List[string]
    if (Test-Path $LocalPropsFile) {
        foreach ($line in (Get-Content -Path $LocalPropsFile)) {
            $trimmed = $line.Trim()
            if ($trimmed -match '^sdk\.dir\s*=\s*(.+)$') {
                $raw = $Matches[1].Trim()
                $candidates.Add(($raw -replace '\\:', ':' -replace '\\\\', '\'))
            }
        }
    }
    if ($env:ANDROID_HOME) { $candidates.Add($env:ANDROID_HOME) }
    if ($env:ANDROID_SDK_ROOT) { $candidates.Add($env:ANDROID_SDK_ROOT) }
    if ($env:LOCALAPPDATA) { $candidates.Add((Join-Path $env:LOCALAPPDATA 'Android\Sdk')) }

    foreach ($dir in $candidates) {
        if (-not [string]::IsNullOrWhiteSpace($dir) -and (Test-Path $dir)) {
            return (Resolve-Path $dir).Path
        }
    }
    throw "Could not locate Android SDK. Set sdk.dir in local.properties or ANDROID_HOME."
}

function Resolve-ToolPath {
    param([string]$SdkDir, [string]$RelativePath, [string]$CmdName)
    $direct = Join-Path $SdkDir $RelativePath
    if (Test-Path $direct) {
        return (Resolve-Path $direct).Path
    }
    $cmd = Get-Command $CmdName -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    throw "Could not find '$CmdName' (checked $direct and PATH)."
}

function Invoke-Exec {
    param([string]$Exe, [string[]]$ArgsList)
    $prev = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        $lines = & $Exe @ArgsList 2>&1 | ForEach-Object { $_.ToString() }
        $code = $LASTEXITCODE
    }
    finally {
        $ErrorActionPreference = $prev
    }
    return [pscustomobject]@{
        ExitCode = $code
        Lines    = @($lines)
        Output   = ($lines -join "`n").Trim()
    }
}

function Invoke-Adb {
    param([string[]]$ArgsList)
    return Invoke-Exec -Exe $script:AdbPath -ArgsList $ArgsList
}

function Invoke-DevAdb {
    param([string[]]$ArgsList)
    $full = @('-s', $script:TargetSerial) + $ArgsList
    return Invoke-Exec -Exe $script:AdbPath -ArgsList $full
}

function Get-DiscoveredGames {
    $content = Get-Content -Path $SettingsFile -Raw
    $matches = [regex]::Matches($content, '(?m)^\s*include\(\s*":games:([A-Za-z0-9_-]+)"\s*\)')
    $games = New-Object System.Collections.Generic.List[string]
    foreach ($m in $matches) {
        $name = $m.Groups[1].Value
        if (-not $games.Contains($name)) {
            $games.Add($name)
        }
    }
    return $games.ToArray()
}

function Read-AndroidStringMap {
    param([string]$ResDir, [string]$Locale)
    $map = @{}
    $files = @((Join-Path $ResDir 'values\strings.xml'))
    if ($Locale -and $Locale -ne 'en') {
        $locFile = Join-Path $ResDir "values-$Locale\strings.xml"
        if (Test-Path $locFile) { $files += $locFile }
    }
    foreach ($f in $files) {
        if (-not (Test-Path $f)) { continue }
        [xml]$doc = Get-Content -Path $f -Raw -Encoding UTF8
        foreach ($node in $doc.SelectNodes('//resources/string')) {
            $k = $node.GetAttribute('name')
            if ([string]::IsNullOrWhiteSpace($k)) { continue }
            $val = $node.InnerText
            $val = $val -replace "\\'", "'" -replace '\\"', '"' -replace '\\n', "`n"
            $map[$k] = $val.Trim()
        }
    }
    return $map
}

function Get-LocaleStrings {
    param([string]$Locale, [string[]]$GameList)
    $all = @{}
    $sources = @(
        (Join-Path $RepoRoot 'core\src\main\res'),
        (Join-Path $RepoRoot 'apps\hub\src\main\res')
    )
    foreach ($g in $GameList) {
        $sources += (Join-Path $RepoRoot "games\$g\src\main\res")
    }
    foreach ($src in $sources) {
        $m = Read-AndroidStringMap -ResDir $src -Locale $Locale
        foreach ($k in $m.Keys) {
            $all[$k] = $m[$k]
        }
    }
    return $all
}

function Get-GameTitleKey {
    param([string]$GameId, [hashtable]$StrMap)
    # Match <prefix>_game_title inside the game's own strings.xml
    $resDir = Join-Path $RepoRoot "games\$GameId\src\main\res"
    $baseMap = Read-AndroidStringMap -ResDir $resDir -Locale 'en'
    foreach ($k in $baseMap.Keys) {
        if ($k -like '*_game_title') { return $k }
    }
    return $null
}

function Get-GameAllGamesKey {
    param([string]$GameId)
    $resDir = Join-Path $RepoRoot "games\$GameId\src\main\res"
    $baseMap = Read-AndroidStringMap -ResDir $resDir -Locale 'en'
    foreach ($k in $baseMap.Keys) {
        if ($k -like '*_all_games') { return $k }
    }
    return $null
}

function Get-OnlineEmulators {
    $res = Invoke-Adb -ArgsList @('devices')
    $list = New-Object System.Collections.Generic.List[string]
    foreach ($line in $res.Lines) {
        if ($line -match '^(emulator-\d+)\s+device\b') {
            $list.Add($Matches[1])
        }
    }
    return $list.ToArray()
}

function Get-AvailableAvds {
    $res = Invoke-Exec -Exe $script:EmulatorPath -ArgsList @('-list-avds')
    $avds = @($res.Lines | ForEach-Object { $_.Trim() } | Where-Object { $_ -and $_ -notlike 'INFO*' -and $_ -notlike 'WARNING*' })
    return $avds
}

function Start-HeadlessEmulator {
    param([string]$AvdName)
    Write-Step "Booting headless emulator '$AvdName'"
    $existing = @(Get-OnlineEmulators)
    $argsList = @('-avd', $AvdName, '-no-window', '-no-audio', '-no-boot-anim', '-no-snapshot-save', '-gpu', 'auto')
    $proc = Start-Process -FilePath $script:EmulatorPath -ArgumentList $argsList -PassThru -WindowStyle Hidden

    $serial = $null
    for ($i = 0; $i -lt 90; $i++) {
        if ($proc.HasExited) {
            throw "Emulator process exited prematurely with code $($proc.ExitCode)."
        }
        $online = @(Get-OnlineEmulators)
        $candidate = $online | Where-Object { $existing -notcontains $_ } | Select-Object -First 1
        if (-not $candidate -and $online.Count -gt 0) {
            $candidate = $online[0]
        }
        if ($candidate) {
            $boot = (Invoke-Adb -ArgsList @('-s', $candidate, 'shell', 'getprop', 'sys.boot_completed')).Output.Trim()
            if ($boot -eq '1') {
                $serial = $candidate
                break
            }
        }
        Start-Sleep -Seconds 2
    }
    if (-not $serial) {
        throw "Timed out waiting for emulator '$AvdName' to boot."
    }
    Write-Ok "Emulator online and booted: $serial"
    return $serial
}

function Parse-Bounds {
    param([string]$BoundsStr)
    if ($BoundsStr -match '^\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]$') {
        $l = [int]$Matches[1]; $t = [int]$Matches[2]; $r = [int]$Matches[3]; $b = [int]$Matches[4]
        return [pscustomobject]@{
            Left   = $l
            Top    = $t
            Right  = $r
            Bottom = $b
            Width  = ($r - $l)
            Height = ($b - $t)
            CenterX = [int](($l + $r) / 2)
            CenterY = [int](($t + $b) / 2)
        }
    }
    return $null
}

function Get-UiXml {
    param([string]$TempXmlPath)
    for ($attempt = 0; $attempt -lt 3; $attempt++) {
        Invoke-DevAdb -ArgsList @('shell', 'uiautomator', 'dump', '/sdcard/scoredeck_ui.xml') | Out-Null
        $pull = Invoke-DevAdb -ArgsList @('pull', '/sdcard/scoredeck_ui.xml', $TempXmlPath)
        if ($pull.ExitCode -eq 0 -and (Test-Path $TempXmlPath)) {
            try {
                [xml]$doc = Get-Content -Path $TempXmlPath -Raw -Encoding UTF8
                if ($doc.DocumentElement) { return $doc }
            }
            catch { }
        }
        Start-Sleep -Milliseconds 300
    }
    throw "Failed to dump UI hierarchy via uiautomator."
}

function Find-UiNode {
    param(
        [xml]$Doc,
        [string]$Text = '',
        [string]$ContentDesc = '',
        [int]$MinY = 0,
        [int]$MaxY = 999999
    )
    $nodes = $Doc.SelectNodes('//node')
    foreach ($n in $nodes) {
        $b = Parse-Bounds $n.GetAttribute('bounds')
        if (-not $b -or $b.Width -le 0 -or $b.Height -le 0) { continue }
        if ($b.CenterY -lt $MinY -or $b.CenterY -gt $MaxY) { continue }
        if ($Text -and $n.GetAttribute('text') -eq $Text) {
            return [pscustomobject]@{ Node = $n; Bounds = $b }
        }
        if ($ContentDesc -and $n.GetAttribute('content-desc') -eq $ContentDesc) {
            return [pscustomobject]@{ Node = $n; Bounds = $b }
        }
    }
    return $null
}

function Tap-Point {
    param([int]$X, [int]$Y, [int]$WaitMs = 550)
    Invoke-DevAdb -ArgsList @('shell', 'input', 'tap', "$X", "$Y") | Out-Null
    if ($WaitMs -gt 0) { Start-Sleep -Milliseconds $WaitMs }
}

function Tap-Node {
    param(
        [string]$Text = '',
        [string]$ContentDesc = '',
        [int]$MinY = 0,
        [int]$MaxY = 999999,
        [int]$WaitMs = 600,
        [int]$ScrollAttempts = 0
    )
    for ($s = 0; $s -le $ScrollAttempts; $s++) {
        $doc = Get-UiXml -TempXmlPath $script:TempXml
        $hit = Find-UiNode -Doc $doc -Text $Text -ContentDesc $ContentDesc -MinY $MinY -MaxY $MaxY
        if ($hit) {
            # Avoid tapping nodes hidden behind the floating bottom navigation bar
            if ($hit.Bounds.CenterY -gt ($script:ScreenHeight - [int](100 * $script:CurrentDensity / 160.0)) -and $ScrollAttempts -gt 0 -and $s -lt $ScrollAttempts) {
                Swipe-Down
                continue
            }
            Tap-Point -X $hit.Bounds.CenterX -Y $hit.Bounds.CenterY -WaitMs $WaitMs
            return $true
        }
        if ($s -lt $ScrollAttempts) {
            Swipe-Down
        }
    }
    return $false
}

function Swipe-Down {
    param([int]$DurationMs = 260)
    $x = [int]($script:ScreenWidth / 2)
    $y1 = [int]($script:ScreenHeight * 0.72)
    $y2 = [int]($script:ScreenHeight * 0.25)
    Invoke-DevAdb -ArgsList @('shell', 'input', 'swipe', "$x", "$y1", "$x", "$y2", "$DurationMs") | Out-Null
    Start-Sleep -Milliseconds 400
}

function Swipe-Up {
    param([int]$DurationMs = 260)
    $x = [int]($script:ScreenWidth / 2)
    $y1 = [int]($script:ScreenHeight * 0.25)
    $y2 = [int]($script:ScreenHeight * 0.75)
    Invoke-DevAdb -ArgsList @('shell', 'input', 'swipe', "$x", "$y1", "$x", "$y2", "$DurationMs") | Out-Null
    Start-Sleep -Milliseconds 400
}

function Inspect-UiLayout {
    param(
        [xml]$Doc,
        [int]$ScreenW,
        [int]$ScreenH,
        [int]$DensityDpi,
        [double]$FontScale
    )
    $scale = ($DensityDpi / 160.0) * $FontScale
    $dpPx = $DensityDpi / 160.0
    $anomalies = New-Object System.Collections.Generic.List[object]

    $visibleItems = New-Object System.Collections.Generic.List[object]
    foreach ($n in $Doc.SelectNodes('//node')) {
        $text = $n.GetAttribute('text')
        $desc = $n.GetAttribute('content-desc')
        $cls = $n.GetAttribute('class')
        $b = Parse-Bounds $n.GetAttribute('bounds')
        if (-not $b -or $b.Width -le 0 -or $b.Height -le 0) { continue }
        # Ignore system status/nav bars
        if ($b.Bottom -le [int](28 * $dpPx) -or $b.Top -ge ($ScreenH - [int](20 * $dpPx))) { continue }

        # 1. Off-screen horizontal clipping (e.g. switch or chip pushed past right edge)
        if ($b.Right -gt $ScreenW -or $b.Left -lt 0) {
            $label = if ($text) { $text } elseif ($desc) { "[$desc]" } else { $cls }
            $anomalies.Add([pscustomobject]@{
                Type    = 'CLIPPED_OFFSCREEN'
                Label   = $label
                Bounds  = $n.GetAttribute('bounds')
                Details = "Node extends outside [0, $ScreenW] (left=$($b.Left), right=$($b.Right))"
            })
        }

        if (-not [string]::IsNullOrWhiteSpace($text)) {
            $visibleItems.Add([pscustomobject]@{
                Text   = $text
                Class  = $cls
                Bounds = $b
                Raw    = $n.GetAttribute('bounds')
            })

            # 2. Multi-line wrap on short UI labels/chips/inputs (<= 24 chars, not big display numerals)
            $isPureScore = $text -match '^\d{1,4}$'
            $isParagraph = $text.Length -gt 28
            # Rotated tabletop text (height > width * 1.4 on Commander seats) is vertical, not wrapped
            $isVerticalText = ($b.Height -gt ($b.Width * 1.5)) -and ($b.Width -lt [int](28 * $scale))
            if (-not $isPureScore -and -not $isParagraph -and -not $isVerticalText) {
                $heightDp = $b.Height / $scale
                # Normal single-line label/button text is ~14-24dp tall; 2 wrapped lines are >= 29dp
                # Exclude big headers (width > 120dp and single word/short title in headline typography)
                $isSmallChipOrLabel = ($text.Length -le 22) -and ($b.Width -lt [int](150 * $dpPx))
                $looksWrapped = ($heightDp -ge 29.0) -and $isSmallChipOrLabel
                if ($looksWrapped) {
                    $anomalies.Add([pscustomobject]@{
                        Type    = 'WRAPPED_LABEL'
                        Label   = $text
                        Bounds  = $n.GetAttribute('bounds')
                        Details = "Short label height $([math]::Round($heightDp, 1))dp (likely wrapped to 2+ lines)"
                    })
                }
            }
        }
    }

    # 3. Horizontal collision/touch between distinct text elements on the same row
    for ($i = 0; $i -lt $visibleItems.Count; $i++) {
        $a = $visibleItems[$i]
        for ($j = $i + 1; $j -lt $visibleItems.Count; $j++) {
            $b = $visibleItems[$j]
            $vOverlap = [math]::Min($a.Bounds.Bottom, $b.Bounds.Bottom) - [math]::Max($a.Bounds.Top, $b.Bounds.Top)
            $minH = [math]::Min($a.Bounds.Height, $b.Bounds.Height)
            if ($minH -le 0 -or ($vOverlap / $minH) -lt 0.6) { continue }

            # Skip nested/identical boxes
            $aContainsB = ($a.Bounds.Left -le $b.Bounds.Left -and $a.Bounds.Right -ge $b.Bounds.Right)
            $bContainsA = ($b.Bounds.Left -le $a.Bounds.Left -and $b.Bounds.Right -ge $a.Bounds.Right)
            if ($aContainsB -or $bContainsA) { continue }

            $leftNode = if ($a.Bounds.Left -lt $b.Bounds.Left) { $a } else { $b }
            $rightNode = if ($a.Bounds.Left -lt $b.Bounds.Left) { $b } else { $a }
            $gapPx = $rightNode.Bounds.Left - $leftNode.Bounds.Right
            if ($gapPx -le 2) {
                $anomalies.Add([pscustomobject]@{
                    Type    = 'SIBLING_COLLISION'
                    Label   = "$($leftNode.Text) <-> $($rightNode.Text)"
                    Bounds  = "$($leftNode.Raw) vs $($rightNode.Raw)"
                    Details = "Horizontal gap is ${gapPx}px on the same row"
                })
            }
        }
    }

    return $anomalies.ToArray()
}

function Save-Capture {
    param(
        [string]$SubDir,
        [string]$FileStem,
        [string]$GameId,
        [string]$ViewName,
        [string]$Locale,
        [int]$WidthDp,
        [double]$FontScale,
        [int]$WaitMs = 550
    )
    if ($WaitMs -gt 0) { Start-Sleep -Milliseconds $WaitMs }
    $pngPath = Join-Path $SubDir "$FileStem.png"
    Invoke-DevAdb -ArgsList @('shell', 'screencap', '-p', '/sdcard/scoredeck_screen.png') | Out-Null
    Invoke-DevAdb -ArgsList @('pull', '/sdcard/scoredeck_screen.png', $pngPath) | Out-Null
    $doc = Get-UiXml -TempXmlPath $script:TempXml
    if ($IncludeXml) {
        Copy-Item -Path $script:TempXml -Destination (Join-Path $SubDir "$FileStem.xml") -Force
    }
    $anomalies = @(Inspect-UiLayout -Doc $doc -ScreenW $script:ScreenWidth -ScreenH $script:ScreenHeight -DensityDpi $script:CurrentDensity -FontScale $FontScale)
    $relPath = $pngPath.Substring($script:ResolvedOutputDir.Length).TrimStart('\', '/') -replace '\\', '/'

    $entry = [pscustomobject]@{
        file      = $relPath
        fullPath  = $pngPath
        game      = $GameId
        view      = $ViewName
        locale    = $Locale
        widthDp   = $WidthDp
        fontScale = $FontScale
        anomalies = $anomalies
    }
    $script:CapturedEntries.Add($entry)

    $flagText = if ($anomalies.Count -gt 0) {
        " [$($anomalies.Count) issue(s): $(($anomalies | ForEach-Object { "$($_.Type): $($_.Label)" }) -join '; ')]"
    } else {
        " [clean]"
    }
    $color = if ($anomalies.Count -gt 0) { 'Yellow' } else { 'Gray' }
    Write-Host "    captured $relPath$flagText" -ForegroundColor $color
    return $doc
}

function Set-AppLocale {
    param([string]$Locale)
    $res = Invoke-DevAdb -ArgsList @('shell', 'cmd', 'locale', 'set-app-locales', $HubPackage, '--locales', $Locale)
    if ($res.ExitCode -ne 0) {
        Write-Warn "cmd locale set-app-locales returned $($res.ExitCode): $($res.Output)"
    }
    Start-Sleep -Milliseconds 500
}

function Ensure-AllGamesPinned {
    param([hashtable]$Str, [int]$MaxToAdd = 12)
    $addLabel = $Str['hub_add_game']
    if (-not (Tap-Node -ContentDesc $addLabel -WaitMs 700)) {
        if (-not (Tap-Node -Text $addLabel -WaitMs 700)) {
            return
        }
    }
    $searchPlaceholder = $Str['hub_search_placeholder']
    for ($i = 0; $i -lt $MaxToAdd; $i++) {
        $doc = Get-UiXml -TempXmlPath $script:TempXml
        $searchNode = Find-UiNode -Doc $doc -Text $searchPlaceholder
        $minY = if ($searchNode) { $searchNode.Bounds.Bottom } else { [int]($script:ScreenHeight * 0.45) }
        $plusHit = Find-UiNode -Doc $doc -ContentDesc $addLabel -MinY $minY
        if (-not $plusHit) { break }
        Tap-Point -X $plusHit.Bounds.CenterX -Y $plusHit.Bounds.CenterY -WaitMs 350
    }
    # Close Add Game bottom sheet
    Invoke-DevAdb -ArgsList @('shell', 'input', 'keyevent', '4') | Out-Null
    Start-Sleep -Milliseconds 550
}

function Exit-ActiveGameToHub {
    param([string]$GameId, [hashtable]$Str)
    $endLabel = $Str['game_end']
    $discardLabel = $Str['game_discard']
    $allGamesKey = Get-GameAllGamesKey -GameId $GameId
    $allGamesLabel = if ($allGamesKey -and $Str.ContainsKey($allGamesKey)) { $Str[$allGamesKey] } else { $null }

    if ($GameId -eq 'commander') {
        $hubTitle = $Str['commander_hub_title']
        if (Tap-Node -ContentDesc $hubTitle -WaitMs 650) {
            if (Tap-Node -Text $endLabel -WaitMs 600 -ScrollAttempts 2) {
                if (-not (Tap-Node -Text $discardLabel -WaitMs 600)) {
                    Tap-Node -Text $endLabel -WaitMs 600 | Out-Null
                }
            }
        }
    }
    else {
        # Scroll to bottom where End Game sits
        for ($i = 0; $i -lt 3; $i++) {
            $doc = Get-UiXml -TempXmlPath $script:TempXml
            if (Find-UiNode -Doc $doc -Text $endLabel) { break }
            Swipe-Down
        }
        if (Tap-Node -Text $endLabel -WaitMs 600 -ScrollAttempts 2) {
            if (-not (Tap-Node -Text $discardLabel -WaitMs 600)) {
                Tap-Node -Text $endLabel -WaitMs 600 | Out-Null
            }
        }
    }

    if ($allGamesLabel) {
        if (-not (Tap-Node -Text $allGamesLabel -WaitMs 600)) {
            Swipe-Up
            Tap-Node -Text $allGamesLabel -WaitMs 600 | Out-Null
        }
    }
    # Scroll back to top of Hub list
    Swipe-Up
    Swipe-Up
}

function Capture-GameViews {
    param(
        [string]$GameId,
        [hashtable]$Str,
        [string]$SubDir,
        [string]$Locale,
        [int]$WidthDp,
        [double]$FontScale
    )
    $titleKey = Get-GameTitleKey -GameId $GameId -StrMap $Str
    if (-not $titleKey -or -not $Str.ContainsKey($titleKey)) {
        Write-Warn "Skipping '$GameId': could not resolve game title string."
        return
    }
    $gameTitle = $Str[$titleKey]
    $startLabel = $Str['game_start_button']

    if (-not (Tap-Node -Text $gameTitle -WaitMs 700 -ScrollAttempts 4)) {
        Write-Warn "Could not find '$gameTitle' on Hub shelf; skipping."
        return
    }

    if ($Views -eq 'all') {
        Save-Capture -SubDir $SubDir -FileStem "${GameId}_01_launcher" -GameId $GameId -ViewName 'launcher' -Locale $Locale -WidthDp $WidthDp -FontScale $FontScale | Out-Null
    }

    if (-not (Tap-Node -Text $startLabel -WaitMs 800 -ScrollAttempts 4)) {
        Write-Warn "Could not find '$startLabel' for $GameId; returning to Hub."
        $allKey = Get-GameAllGamesKey -GameId $GameId
        if ($allKey -and $Str.ContainsKey($allKey)) {
            Swipe-Up
            Tap-Node -Text $Str[$allKey] -WaitMs 500 | Out-Null
        }
        return
    }

    switch ($GameId) {
        'scrabble' {
            Save-Capture -SubDir $SubDir -FileStem "scrabble_02_quick" -GameId $GameId -ViewName 'live_quick' -Locale $Locale -WidthDp $WidthDp -FontScale $FontScale | Out-Null
            if (Tap-Node -Text $Str['scrabble_mode_word'] -WaitMs 700) {
                Save-Capture -SubDir $SubDir -FileStem "scrabble_03_word_calc" -GameId $GameId -ViewName 'live_word_calc' -Locale $Locale -WidthDp $WidthDp -FontScale $FontScale | Out-Null
            }
            if ($Views -eq 'all') {
                # Enter a short word so Tally Racks becomes enabled and capture End-Game Racks
                if (Tap-Node -Text $Str['scrabble_word_label'] -WaitMs 400) {
                    Invoke-DevAdb -ArgsList @('shell', 'input', 'text', 'QUARZ') | Out-Null
                    Start-Sleep -Milliseconds 350
                    Invoke-DevAdb -ArgsList @('shell', 'input', 'keyevent', '4') | Out-Null
                    Start-Sleep -Milliseconds 350
                    Save-Capture -SubDir $SubDir -FileStem "scrabble_04_word_calc_filled" -GameId $GameId -ViewName 'word_calc_filled' -Locale $Locale -WidthDp $WidthDp -FontScale $FontScale | Out-Null
                    # Tap primary CTA (+ QUARZ ...) via Pass button fallback if needed
                    Tap-Node -Text $Str['scrabble_pass_turn'] -WaitMs 500 -ScrollAttempts 1 | Out-Null
                    Swipe-Up
                    if (Tap-Node -Text $Str['scrabble_tally_racks'] -WaitMs 600) {
                        Tap-Node -Text $Str['scrabble_midround_confirm'] -WaitMs 600 | Out-Null
                        Save-Capture -SubDir $SubDir -FileStem "scrabble_05_endgame_racks" -GameId $GameId -ViewName 'endgame_racks' -Locale $Locale -WidthDp $WidthDp -FontScale $FontScale | Out-Null
                    }
                }
            }
        }
        'commander' {
            Save-Capture -SubDir $SubDir -FileStem "commander_02_tabletop" -GameId $GameId -ViewName 'live_tabletop' -Locale $Locale -WidthDp $WidthDp -FontScale $FontScale | Out-Null
            if (Tap-Node -Text $Str['commander_counters_button'] -WaitMs 700) {
                Save-Capture -SubDir $SubDir -FileStem "commander_03_markers_sheet" -GameId $GameId -ViewName 'markers_sheet' -Locale $Locale -WidthDp $WidthDp -FontScale $FontScale | Out-Null
                Invoke-DevAdb -ArgsList @('shell', 'input', 'keyevent', '4') | Out-Null
                Start-Sleep -Milliseconds 550
            }
            if (Tap-Node -ContentDesc $Str['commander_hub_title'] -WaitMs 700) {
                Save-Capture -SubDir $SubDir -FileStem "commander_04_table_menu" -GameId $GameId -ViewName 'table_menu' -Locale $Locale -WidthDp $WidthDp -FontScale $FontScale | Out-Null
                Invoke-DevAdb -ArgsList @('shell', 'input', 'keyevent', '4') | Out-Null
                Start-Sleep -Milliseconds 550
            }
        }
        default {
            Save-Capture -SubDir $SubDir -FileStem "${GameId}_02_live" -GameId $GameId -ViewName 'live' -Locale $Locale -WidthDp $WidthDp -FontScale $FontScale | Out-Null
            if ($Views -eq 'all') {
                Swipe-Down
                Save-Capture -SubDir $SubDir -FileStem "${GameId}_03_live_scroll" -GameId $GameId -ViewName 'live_scroll' -Locale $Locale -WidthDp $WidthDp -FontScale $FontScale | Out-Null
            }
        }
    }

    Exit-ActiveGameToHub -GameId $GameId -Str $Str
}

# --- Main ---

$sdkDir = Resolve-SdkDir
$script:AdbPath = Resolve-ToolPath -SdkDir $sdkDir -RelativePath 'platform-tools\adb.exe' -CmdName 'adb'
$script:EmulatorPath = Resolve-ToolPath -SdkDir $sdkDir -RelativePath 'emulator\emulator.exe' -CmdName 'emulator'

$discoveredGames = @(Get-DiscoveredGames)
$requestedGames = @(Split-List -Values $Games)
$requestedLocales = @(Split-List -Values $Locales)

if ($List) {
    Write-Step "Discovered Game Modules"
    Write-Host "  $($discoveredGames -join ', ')"
    Write-Step "Available AVDs"
    $avds = @(Get-AvailableAvds)
    if ($avds.Count -eq 0) { Write-Warn "No AVDs found." } else { $avds | ForEach-Object { Write-Host "  $_" } }
    Write-Step "Online Emulators"
    $emus = @(Get-OnlineEmulators)
    if ($emus.Count -eq 0) { Write-Host "  (none running)" } else { $emus | ForEach-Object { Write-Host "  $_" } }
    exit 0
}

$includeHome = $false
$targetGames = New-Object System.Collections.Generic.List[string]
if ($requestedGames -contains 'all') {
    $includeHome = $true
    foreach ($g in $discoveredGames) { $targetGames.Add($g) }
}
else {
    foreach ($g in $requestedGames) {
        if ($g -eq 'home') {
            $includeHome = $true
        }
        elseif ($discoveredGames -contains $g) {
            $targetGames.Add($g)
        }
        else {
            throw "Unknown game '$g'. Available: home, all, $($discoveredGames -join ', ')"
        }
    }
}

if ([string]::IsNullOrWhiteSpace($OutputDir)) {
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $OutputDir = Join-Path $RepoRoot "build\screenshots\$stamp"
}
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null
$script:ResolvedOutputDir = (Resolve-Path $OutputDir).Path
$script:TempXml = Join-Path $script:ResolvedOutputDir '_tmp_ui.xml'
$script:CapturedEntries = New-Object System.Collections.Generic.List[object]

# Step 1: Build Hub APK unless skipped
$apkPath = Join-Path $RepoRoot 'apps\hub\build\outputs\apk\debug\hub-debug.apk'
if (-not $SkipBuild -and -not $SkipInstall) {
    Write-Step "Building :apps:hub:assembleDebug"
    Push-Location $RepoRoot
    try {
        & $GradleWrapper ':apps:hub:assembleDebug'
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle build failed with exit code $LASTEXITCODE."
        }
    }
    finally {
        Pop-Location
    }
    Write-Ok "APK built: $apkPath"
}
elseif (-not $SkipInstall -and -not (Test-Path $apkPath)) {
    throw "APK not found at $apkPath. Run without -SkipBuild first."
}

# Step 2: Acquire target emulator (never touch physical devices unless -Serial given)
$startedEmulatorHere = $false
if (-not [string]::IsNullOrWhiteSpace($Serial)) {
    $script:TargetSerial = $Serial
    Write-Step "Using explicitly specified device: $Serial"
}
else {
    $onlineEmus = @(Get-OnlineEmulators)
    if ($onlineEmus.Count -gt 0) {
        $script:TargetSerial = $onlineEmus[0]
        Write-Step "Reusing running emulator: $($script:TargetSerial)"
    }
    else {
        $avds = @(Get-AvailableAvds)
        if ($avds.Count -eq 0) {
            throw "No online emulator and no AVDs available. Create an AVD first."
        }
        $chosenAvd = if (-not [string]::IsNullOrWhiteSpace($Avd)) {
            $Avd
        }
        else {
            ($avds | Where-Object { $_ -like '*Pixel_3a*' } | Select-Object -First 1) ?? $avds[0]
        }
        $script:TargetSerial = Start-HeadlessEmulator -AvdName $chosenAvd
        $startedEmulatorHere = $true
    }
}

# Read physical screen dimensions
$sizeOut = (Invoke-DevAdb -ArgsList @('shell', 'wm', 'size')).Output
if ($sizeOut -match '(\d+)x(\d+)') {
    $script:ScreenWidth = [int]$Matches[1]
    $script:ScreenHeight = [int]$Matches[2]
}
else {
    $script:ScreenWidth = 1080
    $script:ScreenHeight = 2220
}
$script:CurrentDensity = 440

try {
    # Step 3: Install APK
    if (-not $SkipInstall) {
        Write-Step "Installing Hub debug APK onto $($script:TargetSerial)"
        $inst = Invoke-DevAdb -ArgsList @('install', '-r', '-d', '-g', $apkPath)
        if ($inst.ExitCode -ne 0 -or $inst.Output -notmatch 'Success') {
            throw "APK install failed: $($inst.Output)"
        }
        Write-Ok "Installed $HubPackage"
    }

    # Step 4: Clean state & pin all games to Hub shelf once
    Write-Step "Initializing clean Hub shelf"
    Invoke-DevAdb -ArgsList @('shell', 'pm', 'clear', $HubPackage) | Out-Null
    Set-AppLocale -Locale $requestedLocales[0]
    Invoke-DevAdb -ArgsList @('shell', 'am', 'start', '-W', '-n', $HubActivity) | Out-Null
    Start-Sleep -Seconds 2
    $initStrings = Get-LocaleStrings -Locale $requestedLocales[0] -GameList $discoveredGames
    Ensure-AllGamesPinned -Str $initStrings -MaxToAdd ($discoveredGames.Count + 4)

    # Step 5: Capture matrix (Locale x Width x FontScale)
    foreach ($locale in $requestedLocales) {
        $strMap = Get-LocaleStrings -Locale $locale -GameList $discoveredGames
        Set-AppLocale -Locale $locale

        foreach ($widthDp in $Widths) {
            $targetDensity = [int][math]::Round(($script:ScreenWidth * 160.0) / $widthDp)
            $script:CurrentDensity = $targetDensity
            Invoke-DevAdb -ArgsList @('shell', 'wm', 'density', "$targetDensity") | Out-Null

            foreach ($fs in $FontScales) {
                $fsStr = $fs.ToString([System.Globalization.CultureInfo]::InvariantCulture)
                Invoke-DevAdb -ArgsList @('shell', 'settings', 'put', 'system', 'font_scale', $fsStr) | Out-Null
                Start-Sleep -Milliseconds 600

                $bucketName = if ($FontScales.Count -gt 1 -or $fs -ne 1.0) {
                    "${locale}_${widthDp}dp_fs${fsStr}"
                } else {
                    "${locale}_${widthDp}dp"
                }
                $subDir = Join-Path $script:ResolvedOutputDir $bucketName
                New-Item -ItemType Directory -Force -Path $subDir | Out-Null

                Write-Step "Capturing matrix: locale=$locale width=${widthDp}dp (${targetDensity}dpi) fontScale=$fsStr"
                # Ensure app is foregrounded
                Invoke-DevAdb -ArgsList @('shell', 'am', 'start', '-W', '-n', $HubActivity) | Out-Null
                Start-Sleep -Milliseconds 700

                if ($includeHome) {
                    Save-Capture -SubDir $subDir -FileStem '00_hub_home' -GameId 'home' -ViewName 'home' -Locale $locale -WidthDp $widthDp -FontScale $fs | Out-Null
                }

                foreach ($gameId in $targetGames) {
                    Capture-GameViews -GameId $gameId -Str $strMap -SubDir $subDir -Locale $locale -WidthDp $widthDp -FontScale $fs
                }
            }
        }
    }
}
finally {
    Write-Step "Restoring emulator display settings"
    Invoke-DevAdb -ArgsList @('shell', 'wm', 'density', 'reset') | Out-Null
    Invoke-DevAdb -ArgsList @('shell', 'settings', 'put', 'system', 'font_scale', '1.0') | Out-Null
    if (Test-Path $script:TempXml) {
        Remove-Item -Path $script:TempXml -Force -ErrorAction SilentlyContinue
    }
    if ($StopEmulator -or ($startedEmulatorHere -and -not $KeepEmulator)) {
        Write-Host "  Stopping emulator $($script:TargetSerial)..." -ForegroundColor DarkGray
        Invoke-DevAdb -ArgsList @('emu', 'kill') | Out-Null
    }
}

# Step 6: Emit report.json and report.md
$entries = $script:CapturedEntries.ToArray()
$flagged = @($entries | Where-Object { $_.anomalies.Count -gt 0 })

$reportObj = [pscustomobject]@{
    generatedAt = (Get-Date).ToString('o')
    outputDir   = $script:ResolvedOutputDir
    totalShots  = $entries.Count
    flaggedShots = $flagged.Count
    captures    = $entries
}
$jsonPath = Join-Path $script:ResolvedOutputDir 'report.json'
$reportObj | ConvertTo-Json -Depth 6 | Set-Content -Path $jsonPath -Encoding UTF8

$mdLines = New-Object System.Collections.Generic.List[string]
$mdLines.Add("# ScoreDeck Screenshot Audit")
$mdLines.Add("")
$mdLines.Add("- **Captures**: $($entries.Count) ($($flagged.Count) flagged with layout anomalies)")
$mdLines.Add("- **Generated**: $((Get-Date).ToString('yyyy-MM-dd HH:mm:ss'))")
$mdLines.Add("")

if ($flagged.Count -gt 0) {
    $mdLines.Add("## Flagged Layout Anomalies")
    $mdLines.Add("")
    $mdLines.Add("| Screenshot | Type | Element | Details |")
    $mdLines.Add("| :--- | :--- | :--- | :--- |")
    foreach ($f in $flagged) {
        foreach ($a in $f.anomalies) {
            $safeLabel = ($a.Label -replace '\|', '\|')
            $safeDetails = ($a.Details -replace '\|', '\|')
            $mdLines.Add("| ``$($f.file)`` | ``$($a.Type)`` | $safeLabel | $safeDetails |")
        }
    }
    $mdLines.Add("")
}

$mdLines.Add("## All Captures")
$mdLines.Add("")
foreach ($e in $entries) {
    $status = if ($e.anomalies.Count -gt 0) { "FLAGGED ($($e.anomalies.Count))" } else { "OK" }
    $mdLines.Add("### ``$($e.file)`` — $($e.game) / $($e.view) ($($e.locale), $($e.widthDp)dp, fs $($e.fontScale)) — $status")
    $mdLines.Add("")
    $mdLines.Add("![$($e.game) $($e.view)]($($e.file))")
    $mdLines.Add("")
}

$mdPath = Join-Path $script:ResolvedOutputDir 'report.md'
$mdLines | Set-Content -Path $mdPath -Encoding UTF8

Write-Step "Capture Summary"
Write-Host "  Output Dir   : $($script:ResolvedOutputDir)"
Write-Host "  Screenshots  : $($entries.Count)"
Write-Host "  Flagged      : $($flagged.Count)"
Write-Host "  JSON Report  : $jsonPath"
Write-Host "  MD Report    : $mdPath"
