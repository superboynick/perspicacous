[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Output,
    [string]$Lib = "$PSScriptRoot\..\..\release\CUTLINE\app"
)

$ErrorActionPreference = "Stop"
$libPath = (Resolve-Path -LiteralPath $Lib).Path
if (Test-Path -LiteralPath $Output) { throw 'Choose a new output folder.' }
$destination = (New-Item -ItemType Directory -Path $Output).FullName
$classes = Join-Path $destination 'classes'
$run = Join-Path $destination 'capture'

javac --release 17 -encoding UTF-8 -cp "$libPath/*" -d $classes `
    "$PSScriptRoot\FirstMoves.java" "$PSScriptRoot\MovesLayout.java" "$PSScriptRoot\OpeningInput.java"
if ($LASTEXITCODE -ne 0) { throw 'Could not compile the capture tool.' }
java -cp "$classes;$libPath/*" bell.FirstMoves $run
if ($LASTEXITCODE -ne 0) { throw 'Capture failed.' }
py -3.12 "$PSScriptRoot\..\sound\reel.py" "$run\master.tsv" "$run\master.wav" --video "$run\master.mp4"
if ($LASTEXITCODE -ne 0) { throw 'Sound mix failed.' }

$filter = 'addroi=x=0:y=0:w=224:h=128:qoffset=-3/7,addroi=x=528:y=16:w=224:h=48:qoffset=-1/4,addroi=x=1136:y=592:w=144:h=80:qoffset=-1/4'
ffmpeg -loglevel error -n -i "$run\master.mp4" -i "$run\master.wav" -f ffmetadata -i "$PSScriptRoot\chapters.txt" `
    -map 0:v -map 1:a -map_metadata 2 -map_chapters 2 -vf $filter -c:v libx264 -threads 4 -preset medium `
    -crf 19 -maxrate 6000k -bufsize 8400k -pix_fmt yuv420p -g 60 -force_key_frames '0,8,18' `
    -colorspace bt709 -color_primaries bt709 -color_trc bt709 -c:a aac -b:a 160k -movflags +faststart `
    "$destination\First-Moves.mp4"
if ($LASTEXITCODE -ne 0) { throw 'Delivery encode failed.' }
Write-Output "$destination\First-Moves.mp4"
