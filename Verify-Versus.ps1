# Run with the original unmodified Windows distribution. Each child probe
# manages its own output, simulated input, temporary directory and profile.
[CmdletBinding()]
param(
    [string]$App=(Join-Path $PSScriptRoot '..\CUTLINE\app'),
    [string]$Output,
    [string]$Jdk,
    [switch]$Full,
    [switch]$Waveforms,
    [string]$Python='python'
)
$ErrorActionPreference='Stop'
$base=Join-Path $PSScriptRoot 'Versus'
$ref=Join-Path $base 'Clocks\Expected'
$lib=(Resolve-Path -LiteralPath $App).Path
if (Test-Path -LiteralPath "$lib/app" -PathType Container) { $lib=Join-Path $lib 'app' }
if (!$Jdk) { $Jdk=Split-Path -Parent (Split-Path -Parent (Get-Command javac.exe).Source) }
$jdkRoot=(Resolve-Path -LiteralPath $Jdk).Path
if (!(Test-Path -LiteralPath "$jdkRoot/bin/javac.exe")) { throw 'Pass a JDK 17 or 21 folder with bin/javac.exe.' }
if (!$Output) { $Output='vs-'+[guid]::NewGuid().ToString('N').Substring(0,10) }
if (Test-Path -LiteralPath $Output) { throw 'Use a new output directory.' }

function Compare-CutlineVersusTables {
    param([string]$List, [string]$Root, [switch]$SkipStereo)
    foreach ($row in Get-Content -LiteralPath $List) {
        if ($row -notmatch '^([0-9a-fA-F]{64})\s+(.+)$') { throw "Malformed manifest in $List" }
        $name=$Matches[2].Trim()
        $hash=$Matches[1]
        if ($SkipStereo -and $name -eq 'capture/Stereo.csv') { continue }
        $file=Join-Path $Root $name
        if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $hash) {
            throw "Unexpected hash for $file. For a new build, use the individual checks in the Versus folder."
        }
        Write-Output "OK  $name"
    }
}
Compare-CutlineVersusTables "$ref/libraries.sha256" $lib
$dest=(New-Item -ItemType Directory -Path $Output).FullName
& "$base/Clocks/Verify.ps1" -App $lib -Output "$dest/clock" -Jdk $jdkRoot -Waveforms:$Waveforms -Python $Python
Compare-CutlineVersusTables "$ref/results.sha256" "$dest/clock" -SkipStereo:(-not $Waveforms)
& "$base/Keyboard/Verify.ps1" -App $lib -Output "$dest/inputs" -Jdk $jdkRoot -Capture:$Full
if ($Full) {
    & "$base/Display/Check-OneTick.ps1" -App $lib -Output "$dest/tick" -Jdk $jdkRoot
    & "$base/Display/Verify-Drills.ps1" -App $lib -Output "$dest/screen" -Jdk $jdkRoot -Full
    $table=@(Get-ChildItem -LiteralPath "$dest/screen" -Recurse -File -Filter 'Summary.csv')
    if ($table.Count -ne 1) { throw 'Display run did not produce its summary.' }
    $views=@(Import-Csv -LiteralPath $table[0].FullName)
    if ($views.Count -ne 7 -or ($views | Measure-Object -Property PNG -Sum).Sum -ne 307 -or
        ($views | Measure-Object -Property Frames -Sum).Sum -ne 23576) {
        throw 'Display run did not cover every size, frame or capture.'
    }
}
Write-Output "VERSUS verified in $dest"
