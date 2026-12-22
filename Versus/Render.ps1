# Run in a hidden window. The game, input and audio stay in this process.
[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$App,
    [Parameter(Mandatory=$true)][string]$Output,
    [string]$Jdk,
    [string]$Python = 'python',
    [switch]$Proof,
    [switch]$Preview
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path -LiteralPath $App).Path
if (Test-Path -LiteralPath "$root/app" -PathType Container) { $root = Join-Path $root 'app' }
if (!(Test-Path -LiteralPath "$root/versus-1.0.0.jar") -or
    !(Test-Path -LiteralPath "$root/cutline-1.0.0.jar")) { throw 'Point -App at the extracted Windows folder.' }
if ($Jdk) { $bin = (Resolve-Path -LiteralPath "$Jdk/bin").Path }
else { $bin = Split-Path -Parent (Get-Command javac.exe).Source }
if (Test-Path -LiteralPath $Output) { throw 'Choose a fresh output directory.' }
$stage = (New-Item -ItemType Directory -Path $Output).FullName
$classes = (New-Item -ItemType Directory -Path "$stage/classes").FullName
$take = Join-Path $stage 'capture'
$cp = "$classes;$root/versus-1.0.0.jar;$root/*"
$sources = @("$PSScriptRoot/Duet.java", "$PSScriptRoot/DuetBoard.java", "$PSScriptRoot/DuetClips.java")
& "$bin/javac.exe" --release 17 -encoding UTF-8 -cp $cp -d $classes @sources
if ($LASTEXITCODE) { throw 'Compile failed. Use JDK 17 or newer.' }
$flags = @()
if ($Proof) { $flags += '--proof' }
if ($Preview) { $flags += '--preview' }
& "$bin/java.exe" "-Duser.home=$stage" "-Djava.io.tmpdir=$stage" '-Djava.awt.headless=true' -Xmx400m -ea -cp $cp bell.Duet $take @flags
if ($LASTEXITCODE) { throw 'Could not capture the game.' }
foreach ($name in 'play.csv','duet.tsv') {
    $expected = [IO.File]::ReadAllLines("$PSScriptRoot/$name")
    $actual = [IO.File]::ReadAllLines("$take/$name")
    if ($actual.Length -ne $expected.Length) { throw "Wrong row count for $name" }
    for ($i = 0; $i -lt $expected.Length; $i++) {
        if ($actual[$i] -cne $expected[$i]) { throw "First difference in $name at line $($i+1)" }
    }
    Write-Output "All $($actual.Length) rows of $name agree."
}
if ($Proof) { Write-Output "Stills and tables in $take"; return }
$wav = Join-Path $take 'live.wav'
$video = Join-Path $take 'Versus.mp4'
& $Python -X utf8 -B "$PSScriptRoot/mix.py" --app $root --take $take --out $wav --frames 3600
if ($LASTEXITCODE) { throw 'Mix failed. Check the Python environment and FFmpeg.' }
$target = if ($Preview) { '3900k' } else { '10800k' }
$encode = @('-c:v','libx264','-preset','medium','-threads','6','-pix_fmt','yuv420p','-b:v',$target,
    '-maxrate','17400k','-bufsize','30M','-color_range','tv','-colorspace','bt709',
    '-color_trc','bt709','-color_primaries','bt709','-passlogfile',"$take/vs")
& ffmpeg -v error -nostdin -y -i "$take/master.mp4" -map 0:v:0 @encode -pass 1 -an -f null NUL
if ($LASTEXITCODE) { throw 'First video pass failed.' }
& ffmpeg -v error -nostdin -n -i "$take/master.mp4" -i $wav -map 0:v:0 -map 1:a:0 @encode -pass 2 -c:a aac -b:a 256k -ar 48000 -movflags +faststart -metadata 'title=CUTLINE / VERSUS' -metadata 'comment=Offline split-screen. Simulated keys, real-time game rendering and input replays. One mid-course cut.' $video
if ($LASTEXITCODE) { throw 'Second video pass failed.' }
& $Python -X utf8 -B "$PSScriptRoot/check.py" --app $root --wav $wav --frames 3600 --encoded $video
if ($LASTEXITCODE) { throw 'Audio validation failed.' }
& ffprobe -v error -show_entries 'stream=codec_name,sample_rate,nb_frames,duration,width,height,channels,avg_frame_rate' -of compact $video
if ($LASTEXITCODE) { throw 'Video validation failed.' }
Write-Output "Verified $video"
