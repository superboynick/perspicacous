[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$App,
    [string]$Jdk,
    [string]$Output
)
$ErrorActionPreference='Stop'
$appDir=(Resolve-Path -LiteralPath $App).Path
if (!$Jdk) { $Jdk=Split-Path -Parent (Split-Path -Parent (Get-Command javac.exe).Source) }
$tools=(Resolve-Path -LiteralPath "$Jdk/bin").Path
if (!$Output) { $Output='tick-'+[guid]::NewGuid().ToString('N').Substring(0,10) }
if (Test-Path -LiteralPath $Output) { throw 'Use an unused output folder.' }
$dest=(New-Item -ItemType Directory -Path $Output).FullName
$libs="$appDir/versus-1.0.0.jar;$appDir/*"
& "$tools/javac.exe" "-J-Djava.io.tmpdir=$dest" "-J-Duser.home=$dest" --release 17 -proc:none -encoding UTF-8 -cp $libs -d "$dest/bin" "$PSScriptRoot/OneTick.java"
if ($LASTEXITCODE) { throw 'OneTick did not compile.' }
$oldLocal=$env:LOCALAPPDATA
try {
    $env:LOCALAPPDATA=$dest
    foreach ($lang in 'zh','en') {
        & "$tools/java.exe" "-Dproof.language=$lang" "-Duser.home=$dest" "-Djava.io.tmpdir=$dest" -Xmx256m -cp "$dest/bin;$libs" bell.OneTick "$dest/$lang"
        if ($LASTEXITCODE) { throw "Could not reproduce the worksheet in $lang." }
        $files=@(Get-ChildItem -LiteralPath "$dest/$lang" -File -Recurse -Filter '*.png')
        if ($files.Count -ne 4) { throw 'Incomplete capture.' }
    }
} finally { $env:LOCALAPPDATA=$oldLocal }
Write-Output "Reproduced the step on the desk card. See $dest"
