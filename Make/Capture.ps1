[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$App,
    [string]$Output,
    [string]$Jdk,
    [string]$Game,
    [switch]$Simulate,
    [switch]$Movie
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
if ($Simulate -and $Movie) { throw 'Choose either -Simulate or -Movie.' }
$lib=(Resolve-Path -LiteralPath $App).Path
$root=(Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
if (!(Test-Path -LiteralPath "$lib\cutline-1.0.0.jar")) { throw 'Use the app folder of the extracted Windows game.' }
$bin=if($Jdk){(Resolve-Path -LiteralPath (Join-Path $Jdk 'bin')).Path}else{Split-Path -Parent (Get-Command javac.exe).Source}
if ($Movie) {
    if (!$Game) { throw 'Use -Game to give the root of the game source checkout.' }
    $source=(Resolve-Path -LiteralPath $Game).Path
    if(!(Test-Path -LiteralPath "$source\tools\sound\reel.py")){throw 'Game source required.'}
    Get-Command -Name ffmpeg.exe,ffprobe.exe,py.exe -CommandType Application | Out-Null
    & py.exe -3.12 -c 'import numpy'
    if ($LASTEXITCODE) { throw 'Python 3.12 with numpy required.' }
}
if (!$Output) { $Output='keys-'+[Guid]::NewGuid().ToString('N').Substring(0,10) }
if (Test-Path -LiteralPath $Output) { throw 'Supply a fresh output folder.' }
$dir=(New-Item -ItemType Directory -Path $Output).FullName
$java=Join-Path $bin 'java.exe'
$src=(Get-ChildItem -LiteralPath $PSScriptRoot -Filter '*.java' -File).FullName
& "$bin\javac.exe" --release 17 -encoding UTF-8 -proc:none -cp "$lib/*" -d "$dir/classes" $src
if ($LASTEXITCODE) { throw 'Java compilation failed.' }
$vm=@("-Duser.home=$dir","-Djava.io.tmpdir=$dir",'-Xms48m','-Xmx384m','-XX:ActiveProcessorCount=4',
    '-cp',"$dir/classes;$PSScriptRoot/letters;$lib/*")
if ($Simulate) {
    & $java @vm bell.KeyRun $root
    if ($LASTEXITCODE) { throw 'Input or timing verification failed.' }
    return
}
$film=Join-Path $dir 'edit'
$flags=@()
if (!$Movie) { $flags+='--proof' }
& $java @vm bell.KeysOnly $root $film @flags
if ($LASTEXITCODE) { throw 'Rendering failed.' }
if (!$Movie) { Write-Output "Verified. See $film";return }
& py.exe -3.12 -X utf8 "$source/tools/sound/reel.py" "$film/audio.tsv" "$film/track.wav" --video "$film/master.mp4"
if ($LASTEXITCODE) { throw 'Audio mix failed.' }
# Retain the BT.709 flags in the H.264 bitstream as well as the MP4 container.
$target=Join-Path $film 'Keys-Only.mp4'
$pack=@('-v','error','-n','-i',"$film/master.mp4",'-i',"$film/track.wav",'-f','ffmetadata','-i',"$PSScriptRoot/chapters.txt",
        '-map','0:v:0','-map','1:a:0','-map_metadata','2','-map_chapters','2','-c:v','copy','-bsf:v',
        'h264_metadata=colour_primaries=1:transfer_characteristics=1:matrix_coefficients=1:video_full_range_flag=0',
        '-color_range','tv','-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709',
        '-c:a','aac','-b:a','192k','-movflags','+faststart',$target)
& ffmpeg.exe @pack
if ($LASTEXITCODE) { throw 'Could not assemble chapters and sound.' }
& py.exe -3.12 -X utf8 "$PSScriptRoot/Audit.py" $film
if ($LASTEXITCODE) { throw 'Decoded media did not pass validation.' }
Write-Output $target
