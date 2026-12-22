[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Output,
    [string]$Lib,
    [string]$Jdk,
    [switch]$Proof
)
$ErrorActionPreference = 'Stop'
if (!$Lib) { $Lib = Join-Path $PSScriptRoot '..\..\release\CUTLINE\app' }
$library = (Resolve-Path -LiteralPath $Lib).Path
if (!(Test-Path -LiteralPath "$library\workshop-1.0.0.jar" -PathType Leaf)) {
    throw 'Use the app directory from a build with the workshop installed.'
}
if ($Jdk) {
    $bin = (Resolve-Path -LiteralPath $Jdk).Path
    if (Test-Path -LiteralPath "$bin\bin\javac.exe") { $bin = Join-Path $bin 'bin' }
} else {
    $bin = Split-Path -Parent (Get-Command javac.exe -CommandType Application | Select-Object -First 1).Path
}
$javac = (Resolve-Path -LiteralPath "$bin\javac.exe").Path
$java = (Resolve-Path -LiteralPath "$bin\java.exe").Path
if (!$Proof) {
    Get-Command ffmpeg.exe,ffprobe.exe,py.exe -CommandType Application | Out-Null
    & py.exe -3.12 -c 'import numpy'
    if ($LASTEXITCODE) { throw 'Install NumPy for Python 3.12 to mix sound.' }
}
if (Test-Path -LiteralPath $Output) { throw 'Choose an unused output directory.' }
$dest = (New-Item -ItemType Directory -Path $Output).FullName
$classes = (New-Item -ItemType Directory -Path "$dest\classes").FullName
$work = (New-Item -ItemType Directory -Path "$dest\runtime").FullName
$run = Join-Path $dest 'capture'
$extra = @()
if ($Proof) { $extra += '--proof' }
$cp = "$library\workshop-1.0.0.jar;$library\*"
$oldTmp = $env:TMP
$oldTemp = $env:TEMP
Push-Location -LiteralPath $work
try {
    $env:TMP = $work
    $env:TEMP = $work
    & $javac "-J-Duser.home=$work" "-J-Djava.io.tmpdir=$work" '-proc:none' --release 17 -encoding UTF-8 -cp $cp -d $classes "$PSScriptRoot\WorkshopTour.java" "$PSScriptRoot\WorkshopFilm.java"
    if ($LASTEXITCODE) { throw 'Could not compile WorkshopTour.' }
    & $java "-Duser.home=$work" "-Djava.io.tmpdir=$work" '-Djava.awt.headless=true' -Xmx768m -cp "$classes;$cp" bell.WorkshopTour $run @extra
    if ($LASTEXITCODE) { throw 'Workshop capture failed.' }
} finally {
    Pop-Location
    $env:TMP = $oldTmp
    $env:TEMP = $oldTemp
}
if (!$Proof) {
    foreach ($file in 'master.mp4','preview.mp4') {
        $metadata = & ffprobe.exe -v error -count_packets -show_streams -show_format -of json "$run\$file" | ConvertFrom-Json
        if ($LASTEXITCODE -or $metadata.streams.Count -ne 1) { throw "Invalid stream count in $file" }
        $video = $metadata.streams[0]
        if ($video.width -ne 1600 -or $video.height -ne 900 -or $video.avg_frame_rate -ne '60/1' -or
            $video.nb_read_packets -ne 2400 -or [double]$metadata.format.duration -ne 40) {
            throw "Wrong geometry or length in $file"
        }
        Write-Output "$file / 1600 x 900 / 60 fps / 2400 frames / $($video.pix_fmt)"
    }
    & py.exe -3.12 -X utf8 "$PSScriptRoot\..\sound\reel.py" "$run\master.tsv" "$run\master.wav" --video "$run\master.mp4"
    if ($LASTEXITCODE) { throw 'Sound mix failed.' }
    $movie = Join-Path $dest 'Workshop.mp4'
    & $java "-Duser.home=$work" "-Djava.io.tmpdir=$work" '-Djava.awt.headless=true' -Xmx512m -cp "$classes;$cp" bell.WorkshopFilm $run $movie "$PSScriptRoot\workshop-chapters.txt"
    if ($LASTEXITCODE) { throw 'Could not finish the workshop film.' }
    $info = & ffprobe.exe -v error -count_packets -show_streams -show_format -show_chapters -of json $movie | ConvertFrom-Json
    $picture = @($info.streams | Where-Object codec_type -eq 'video')
    $sound = @($info.streams | Where-Object codec_type -eq 'audio')
    if ($LASTEXITCODE -or $picture.Count -ne 1 -or $picture[0].avg_frame_rate -ne '60/1' -or
        $picture[0].nb_read_packets -ne 2400 -or $picture[0].width -ne 1920 -or $picture[0].height -ne 1080 -or
        $picture[0].pix_fmt -ne 'yuv420p' -or $picture[0].color_range -ne 'tv' -or
        $picture[0].color_space -ne 'bt709' -or $picture[0].color_transfer -ne 'bt709' -or
        $picture[0].color_primaries -ne 'bt709' -or $sound.Count -ne 1 -or $sound[0].channels -ne 2 -or
        $sound[0].sample_rate -ne '44100' -or $info.chapters.Count -ne 5 -or [double]$info.format.duration -ne 40) {
        throw 'Invalid workshop film.'
    }
    Write-Output $movie
}
Write-Output $run
