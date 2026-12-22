[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$Lib,
    [string]$Jdk,
    [string]$Output = ('four-routes-' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff')),
    [switch]$Graphics,
    [switch]$Screens,
    [ValidateRange(720, 3840)][int]$Width = 1280,
    [ValidateRange(405, 2160)][int]$Height = 720
)
$ErrorActionPreference = 'Stop'
$library = (Resolve-Path -LiteralPath $Lib).Path
foreach ($name in 'cutline-1.0.0.jar','workshop-1.0.0.jar') {
    if (!(Test-Path -LiteralPath "$library\$name" -PathType Leaf)) {
        throw "Provide the app folder containing $name via -Lib."
    }
}
if ($Jdk) {
    $bin = (Resolve-Path -LiteralPath $Jdk).Path
    if (Test-Path -LiteralPath "$bin\bin\javac.exe") { $bin = Join-Path $bin 'bin' }
} else {
    $bin = Split-Path -Parent (Get-Command javac.exe -CommandType Application | Select-Object -First 1).Path
}
$javac = (Resolve-Path -LiteralPath "$bin\javac.exe").Path
$java = (Resolve-Path -LiteralPath "$bin\java.exe").Path
if (Test-Path -LiteralPath $Output) { throw 'Please choose a fresh output directory.' }
$run = (New-Item -ItemType Directory -Path $Output).FullName
$tmp = (New-Item -ItemType Directory -Path "$run\tmp").FullName
$profileDir = (New-Item -ItemType Directory -Path "$run\profile").FullName
$binDir = (New-Item -ItemType Directory -Path "$run\classes").FullName
$cp = "$binDir;$library\workshop-1.0.0.jar;$library\*"
$files = @('Closed.java','Runners.java','InputProof.java','CheckUI.java') | ForEach-Object { "$PSScriptRoot\checks\$_" }
& $javac "-J-Djava.io.tmpdir=$tmp" "-J-Duser.home=$profileDir" '-proc:none' --release 17 -encoding UTF-8 -cp $cp -d $binDir @files
if ($LASTEXITCODE -ne 0) { throw 'Could not compile the route checks.' }
$saveScreens = if ($Screens) { 'true' } else { 'false' }
function Invoke-FourRoutesCheck([string]$Class, [string[]]$Arguments) {
    $lines = & $java "-Duser.home=$profileDir" "-Djava.io.tmpdir=$tmp" '-Djava.awt.headless=true' "-Dcapture=$saveScreens" '-XX:ActiveProcessorCount=2' -Xmx224m -cp $cp $Class @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Check failed in $Class." }
    foreach ($line in $lines) {
        [System.IO.File]::AppendAllText("$run\result.txt",$line + [Environment]::NewLine)
        Write-Output $line
    }
}
Invoke-FourRoutesCheck 'bell.workshop.Closed' @("$run\maps")
Invoke-FourRoutesCheck 'bell.Runners' @("$run\runs")
Invoke-FourRoutesCheck 'bell.InputProof' @("$run\fresh", "$run\runs", "$PSScriptRoot\runs", "$run\maps")
if ($Graphics -or $Screens) {
    Invoke-FourRoutesCheck 'bell.CheckUI' @("$run\ui","$run\runs","$Width","$Height")
}
Write-Output 'PASS Four original layouts, 16 input trials and 14 one-cell alternatives verified.'
