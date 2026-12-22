# Run in a new PowerShell process. All outputs go in one new directory.
[CmdletBinding()]
param (
    [Parameter(Mandatory=$true)][Alias('App')][string]$Lib,
    [Parameter(Mandatory=$true)][string]$Output,
    [string]$Runs,
    [string]$Jdk,
    [string]$Python,
    [switch]$Proof
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$libPath = (Resolve-Path -LiteralPath $Lib).Path
$project = $PSScriptRoot
if (-not $Runs) {
    $Runs = Join-Path $project '../Workshop/runs'
    if (-not (Test-Path -LiteralPath "$Runs/3-321-keys.csv")) {
        $Runs = Join-Path $project 'runs'
    }
}
$bank = (Resolve-Path -LiteralPath $Runs).Path
if (-not $Jdk) {
    $bin = Split-Path (Get-Command javac.exe -CommandType Application).Source
} else {
    $bin = (Resolve-Path -LiteralPath "$Jdk/bin").Path
}
if (-not $Python) { $Python = (Get-Command python.exe -CommandType Application).Source }
$Python = (Get-Command $Python -CommandType Application).Source
foreach ($program in 'ffmpeg.exe','ffprobe.exe',"$bin/java.exe","$bin/javac.exe") {
    [void](Get-Command $program -CommandType Application)
}
foreach ($file in '3-321-keys.csv','alternatives.csv','3-321.maze','3-321.mazerun','3-992.maze','3-992.mazerun',
                 '5-373.maze','5-373.mazerun','5-732.maze','5-732.mazerun') {
    if (-not (Test-Path -LiteralPath "$bank/$file" -PathType Leaf)) { throw "Missing route input $file" }
}
# In a Windows PowerShell 5.1 child of PowerShell 7, the Utility module may be unavailable.
function Get-FootpathJarDigest ([string]$Jar) {
    $sha = [System.Security.Cryptography.SHA256]::Create()
    try {
        $stream = [System.IO.File]::OpenRead($Jar)
        try {
            return [System.BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-', '')
        } finally { $stream.Dispose() }
    } finally { $sha.Dispose() }
}
$release = @{
    'cutline-1.0.0.jar' = '7BA22864B66A43B4245E3A9392D2CB5FCE89CD4C14436E4379A0B2E5DFDEA6BE'
    'workshop-1.0.0.jar' = '08870D3890DF591002AEF3220AEF96156054121CB49B89F39112A90C5FF2B2BE'
}
foreach ($name in $release.Keys) {
    if ((Get-FootpathJarDigest "$libPath/$name") -ne $release[$name]) {
        Write-Warning "This is a different $name. The capture checks still apply."
    }
}
if (Test-Path -LiteralPath $Output) { throw 'Output must name a new directory.' }
$destination = (New-Item -ItemType Directory -Path $Output).FullName
$cp = "$destination/classes;$libPath/workshop-1.0.0.jar;$libPath/*"
$work = "$destination/capture"
$clip = "$destination/No-Footpath.mp4"
$oldEnvironment = @{}
foreach ($key in 'TEMP','TMP','OPENBLAS_NUM_THREADS','MKL_NUM_THREADS','OMP_NUM_THREADS') {
    $oldEnvironment[$key] = [Environment]::GetEnvironmentVariable($key)
}
Push-Location -LiteralPath $destination
try {
    $env:TMP = $env:TEMP = $destination
    $env:OMP_NUM_THREADS = $env:OPENBLAS_NUM_THREADS = $env:MKL_NUM_THREADS = '1'
    & $Python -B -X utf8 -c 'import numpy,sys; assert sys.version_info >= (3,10)'
    if ($LASTEXITCODE -ne 0) { throw 'Python 3.10+ and numpy are required for the original game mix.' }
    & "$bin/javac.exe" "-J-Duser.home=$destination" "-J-Djava.io.tmpdir=$destination" '-J-XX:ActiveProcessorCount=4' '-proc:none' --release 17 -encoding UTF-8 -cp $cp -d "$destination/classes" "$project/NoFootpath.java" "$project/Margin.java"
    if ($LASTEXITCODE -ne 0) { throw 'Compilation failed.' }
    $extra = @()
    if ($Proof) { $extra += '--proof' }
    & "$bin/java.exe" "-Duser.home=$destination" "-Djava.io.tmpdir=$destination" '-Djava.awt.headless=true' '-XX:ActiveProcessorCount=4' -Xms96m -Xmx512m -cp $cp bell.NoFootpath $work $bank @extra *> "$destination/capture.log"
    $status = $LASTEXITCODE
    Get-Content -LiteralPath "$destination/capture.log" -Tail 12
    if ($status -ne 0) { throw "Capture failed. See $destination/capture.log" }
    & $Python -B -X utf8 "$project/sound/reel.py" "$work/master.tsv" "$work/master.wav" --audio-dir "$work/sound" --lufs -16
    if ($LASTEXITCODE -ne 0) { throw 'Audio rendering failed.' }
    if (-not $Proof) {
        $metadata = 'h264_metadata=colour_primaries=1:transfer_characteristics=1:matrix_coefficients=1:video_full_range_flag=0'
        & ffmpeg.exe -v error -n -nostdin -threads 2 -i "$work/picture.mp4" -i "$work/master.wav" -f ffmetadata -i "$project/chapters.txt" -map 0:v:0 -map 1:a:0 -map_metadata 2 -map_chapters 2 -c:v copy -bsf:v $metadata -c:a aac -b:a 192k -threads:a 2 -movflags '+faststart' $clip
        if ($LASTEXITCODE -ne 0) { throw 'Mux failed.' }
        & $Python -B -X utf8 "$project/Verify.py" $clip
        if ($LASTEXITCODE -ne 0) { throw 'Final output validation failed.' }
    }
} finally {
    Pop-Location
    foreach ($key in $oldEnvironment.Keys) {
        [Environment]::SetEnvironmentVariable($key,$oldEnvironment[$key])
    }
}
