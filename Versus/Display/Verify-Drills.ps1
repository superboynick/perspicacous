[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$App,
    [string]$VersusJar,
    [string]$Jdk,
    [string]$Output = [System.IO.Path]::GetTempPath(),
    [switch]$Full,
    [string[]]$Sizes = @('800x1080','1280x720','1920x800')
)

$ErrorActionPreference = 'Stop'
$appDir = (Resolve-Path -LiteralPath $App).Path
if (!$VersusJar) { $VersusJar = Join-Path $appDir 'versus-1.0.0.jar' }
$jar = (Resolve-Path -LiteralPath $VersusJar).Path
if ($Full) {
    $Sizes = @('800x1080','1280x720','1920x800','800x450','1024x768','1680x720','1920x1080')
}
$source = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot 'TwinDrillJourney.java')).Path
$tools = if ($Jdk) { (Resolve-Path -LiteralPath (Join-Path $Jdk 'bin')).Path }
         else { Split-Path -Parent (Get-Command javac.exe -ErrorAction Stop).Source }
if (-not (Get-ChildItem -LiteralPath $appDir -File -Filter 'cutline-*.jar')) {
    throw 'Pass the CUTLINE/app directory containing cutline-*.jar and its dependencies.'
}
if ($Sizes.Count -eq 0 -or ($Sizes | Group-Object | Where-Object Count -gt 1)) {
    throw 'Choose at least one distinct viewport size. Duplicate sizes are not supported.'
}
foreach ($size in $Sizes) {
    if ($size -cnotmatch '^[0-9]{3,4}x[0-9]{3,4}$') { throw "Invalid size $size" }
    $w,$h = $size.Split('x')
    if ([int]$w -lt 800 -or [int]$h -lt 450) { throw "Below minimum size $size" }
}

$folder = [System.IO.Directory]::CreateDirectory($Output).FullName
$work = (New-Item -ItemType Directory -Path (Join-Path $folder ('drills-' + [guid]::NewGuid().ToString('N')))).FullName
$bin = (New-Item -ItemType Directory -Path (Join-Path $work 'classes')).FullName
$cp = "$jar;$appDir/*"
$digest = (Get-FileHash -LiteralPath $jar -Algorithm SHA256).Hash
$jdkVersion = (& "$tools/javac.exe" -version) -replace '^javac\s+',''
if ($LASTEXITCODE -ne 0) { throw 'Could not identify the Java compiler.' }
$records = @()
$oldLocal = $env:LOCALAPPDATA
$env:LOCALAPPDATA = $work
Write-Output "Evidence directory $work"
Write-Output "Versus SHA-256 $digest"

Push-Location -LiteralPath $work
try {
    & "$tools/javac.exe" -proc:none -encoding UTF-8 --release 17 -cp $cp -d $bin $source
    if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed. A JDK 17 or later is required.' }
    foreach ($size in $Sizes) {
        $w,$h = $size.Split('x')
        $out = Join-Path $work $size
        & "$tools/java.exe" "-Duser.home=$work" "-Djava.io.tmpdir=$work" -Xmx384m -cp "$bin;$cp" bell.TwinDrillJourney $out $w $h |
            Tee-Object -FilePath (Join-Path $work "$size.log")
        if ($LASTEXITCODE -ne 0) { throw "Check failed at $size" }
        $line = (Get-Content -LiteralPath (Join-Path $work "$size.log"))[-1]
        if ($line -notmatch '^TwinDrillJourney (\d+) frames, .* OK$') { throw "Missing result for $size" }
        $frames = [int]$Matches[1]
        $pictures = @(Get-ChildItem -LiteralPath $out -File -Recurse -Filter '*.png' | Sort-Object Name)
        if (!$pictures.Count) { throw "Missing images for $size" }
        $records += [pscustomobject]@{
            JDK=$jdkVersion
            Viewport=$size
            Frames=$frames
            PNG=$pictures.Count
            Result='PASS'
            VersusSHA256=$digest
        }
        Write-Output "$size passed with $($pictures.Count) screenshots"
    }
    $csv = @{ Encoding='ASCII' }
    if ($PSVersionTable.PSVersion.Major -lt 6) { $csv.NoTypeInformation = $true }
    $records | Export-Csv -LiteralPath (Join-Path $work 'Summary.csv') @csv
} finally {
    Pop-Location
    $env:LOCALAPPDATA = $oldLocal
}
