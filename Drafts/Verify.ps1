[CmdletBinding()]
param(
    [string]$Lib,
    [string]$Jdk,
    [string]$Output,
    [switch]$Baseline,
    [ValidateRange(720,3840)][int]$Width=1600,
    [ValidateRange(405,2160)][int]$Height=900
)
$ErrorActionPreference='Stop'
function Get-RecoveryJarHash([string]$File) {
    $digest = [Security.Cryptography.SHA256]::Create()
    try {
        $stream = [IO.File]::OpenRead($File)
        try { return [BitConverter]::ToString($digest.ComputeHash($stream)).Replace('-','') }
        finally { $stream.Dispose() }
    } finally { $digest.Dispose() }
}
if (!$Lib) {
    $Lib=Join-Path $PSScriptRoot '..\..\CUTLINE\app'
    if(!(Test-Path -LiteralPath $Lib)){$Lib=Join-Path $PSScriptRoot '..\..\..\release\CUTLINE\app'}
    if(!(Test-Path -LiteralPath $Lib)){throw 'Specify -Lib with the path to the app directory in the Windows package.'}
}
$libPath = (Resolve-Path -LiteralPath $Lib).Path
if (!(Test-Path -LiteralPath "$libPath/workshop-1.0.0.jar")) {throw 'Use the app directory containing the workshop.'}
$challenges=Join-Path (Split-Path -Parent $libPath) 'Challenges'
if(!$Baseline -and !(Test-Path -LiteralPath "$challenges/01-Keyhole.maze")){
    throw 'Keep the Challenges folder next to the app folder in the Windows package.'
}
if (!$Jdk) {$bin=Split-Path -Parent (Get-Command javac.exe -CommandType Application|Select-Object -First 1).Source}
else {
    $bin=(Resolve-Path -LiteralPath $Jdk).Path
    if(Test-Path -LiteralPath "$bin/bin/javac.exe"){$bin=Join-Path $bin 'bin'}
}
$java=(Resolve-Path -LiteralPath "$bin/java.exe").Path
$javac=(Resolve-Path -LiteralPath "$bin/javac.exe").Path
$cp="$libPath/workshop-1.0.0.jar;$libPath/*"
$source=@('RecoverUI.java')
if(!$Baseline){$source+=@('interop/Interop.java','interop/SharingMatrix.java','interop/Fixes.java','interop/Recovery.java','interop/AfterClass.java')}
if (!$Output) { $Output='drawing-'+[guid]::NewGuid().ToString('N').Substring(0,10) }
if (Test-Path -LiteralPath $Output) { throw 'Use an unused output folder.' }
$dest=(New-Item -ItemType Directory -Path $Output).FullName
$prior=@($env:TEMP,$env:TMP)
$env:TEMP=$env:TMP=$dest
$classes=Join-Path $dest 'classes'
Push-Location -LiteralPath $PSScriptRoot
try{
    foreach($name in 'cutline-1.0.0.jar','workshop-1.0.0.jar'){
        $hash=Get-RecoveryJarHash "$libPath/$name"
        "$hash  $name" |Add-Content -Encoding ascii -LiteralPath "$dest/inputs.sha256"
    }
    & $javac "-J-Duser.home=$dest" "-J-Djava.io.tmpdir=$dest" -proc:none --release 17 -encoding UTF-8 -cp $cp -d $classes @source
    if($LASTEXITCODE -ne 0){throw 'Compile failed'}
    $tests=@('RecoverUI')
    if(!$Baseline){$tests+=@('AfterClass','Interop','SharingMatrix','Fixes','Recovery')}
    foreach($test in $tests){
        $log=Join-Path $dest "$test.log"
        # A simulated write failure prints an expected warning to stderr. Windows
        # PowerShell reports native stderr as an error even on successful exit.
        try {
            $ErrorActionPreference='Continue'
            & $java "-Duser.home=$dest" "-Djava.io.tmpdir=$dest" "-Dtest.challenges=$challenges" '-Djava.awt.headless=true' -Xmx256m -cp "$classes;$cp" "bell.$test" "$dest/ui" $Width $Height *> $log
            $code=$LASTEXITCODE
        } finally {
            $ErrorActionPreference='Stop'
        }
        if($code-ne 0){
            Get-Content -LiteralPath $log -Tail 18
            throw "$test failed in $dest"
        }
        if($test -eq 'RecoverUI'){
            if(!$Baseline){
                $ok=@(Select-String -LiteralPath $log -Pattern 'equal=true seals=2 gate=%|unchanged deviations=0 seals=2 gate=%|unrecovered=0/6')
                if($ok.Count-ne 5){throw "Changed marker or lost drawing. See $log"}
            }
            Get-Content -LiteralPath $log |Select-String -Pattern '^move ' |ForEach-Object{$_.Line}
        }
        Get-Content -LiteralPath $log -Tail 1
    }
    Write-Output "Proof files in $dest"
} finally {
    Pop-Location
    $env:TEMP,$env:TMP=$prior
}
