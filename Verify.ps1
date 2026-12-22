[CmdletBinding()]
param(
    [string]$App=(Join-Path $PSScriptRoot '..\CUTLINE\app'),
    [string]$Output,
    [string]$Jdk,
    [ValidateSet('Timing','SecondThrow','Preview','All')][string]$Suite='All',
    [switch]$Full,
    [ValidateRange(0,1440)][int]$Minutes=0,
    [ValidateRange(720,3840)][int]$Width=960,
    [ValidateRange(405,2160)][int]$Height=540
)
$ErrorActionPreference='Stop'
Set-StrictMode -Version Latest
$lib=(Resolve-Path -LiteralPath $App).Path
foreach($jar in 'cutline-1.0.0.jar','workshop-1.0.0.jar'){
    if (!(Test-Path -LiteralPath (Join-Path $lib $jar))) { throw "Missing $jar. Provide the app directory of the Windows game." }
}
$bin=if($Jdk){(Resolve-Path -LiteralPath (Join-Path $Jdk 'bin')).Path}else{Split-Path -Parent (Get-Command javac.exe).Source}
if(!$Output){$Output='checks-'+[guid]::NewGuid().ToString('N').Substring(0,10)}
if(Test-Path -LiteralPath $Output){throw 'Use a new directory for output.'}
$dir=(New-Item -ItemType Directory -Path $Output).FullName
$selected=if($Suite -eq 'All'){@('Timing','SecondThrow','Preview')}else{@($Suite)}
$src=foreach($group in $selected){(Get-ChildItem -LiteralPath "$PSScriptRoot/$group" -File -Filter '*.java').FullName}
$libCP="$lib/workshop-1.0.0.jar;$lib/*"
& "$bin/javac.exe" "-J-Djava.io.tmpdir=$dir" "-J-Duser.home=$dir" --release 17 -proc:none -encoding UTF-8 -cp $libCP -d "$dir/bin" $src
if($LASTEXITCODE){throw 'Cannot compile the probes. Use a JDK 17 or 21.'}
function Invoke-CutlineVerificationProbe {
    param([string]$Label,[string]$Type,[scriptblock]$Parameters,[string[]]$Properties=@())
    $stage=(New-Item -ItemType Directory -Path "$dir/$Label").FullName
    $opts=@("-Duser.home=$stage","-Djava.io.tmpdir=$stage",'-Dfile.encoding=UTF-8','-Duser.language=en',
        '-Duser.country=US','-Xms48m','-Xmx256m','-XX:MaxDirectMemorySize=320m','-XX:ActiveProcessorCount=4')
    $extra=@(& $Parameters $stage)
    $stdout=Join-Path $stage 'result.txt'
    & "$bin/java.exe" @opts @Properties -cp "$dir/bin;$libCP" $Type @extra > $stdout
    if($LASTEXITCODE){Get-Content -LiteralPath $stdout -Tail 12;throw "$Type failed. See $stage"}
    if($Label -ne 'grid'){Get-Content -LiteralPath $stdout -Tail 3}
}
function Compare-CutlineEvidence {
    param([string]$Reference,[string]$Actual)
    $a=[IO.File]::ReadAllText($Reference).Replace("`r",'').TrimEnd()
    $b=[IO.File]::ReadAllText($Actual).Replace("`r",'').TrimEnd()
    if($a -cne $b){throw "Different output. Compare $Actual and $Reference"}
}
if ($selected -contains 'Timing') {
    $ghosts=Join-Path $PSScriptRoot 'Timing/ghosts'
    $mode=if($Full){'full'}else{'snapshots'}
    Invoke-CutlineVerificationProbe review bell.VisitSplits {param($homeDir) $homeDir,$ghosts,$Width,$Height,$mode}
    Compare-CutlineEvidence "$PSScriptRoot/Timing/results/trace.csv" "$dir/review/trace.csv"
    Invoke-CutlineVerificationProbe races bell.RaceNight {param($homeDir) $homeDir,$ghosts,$Width,$Height}
    Compare-CutlineEvidence "$PSScriptRoot/Timing/results/races.csv" "$dir/races/races.csv"
    Write-Output 'Replay destinations and race times agree with the reference tables.'
}
if ($selected -contains 'SecondThrow') {
    Invoke-CutlineVerificationProbe grid bell.whiteout.ProbeGrid {}
    Compare-CutlineEvidence "$PSScriptRoot/SecondThrow/damage.csv" "$dir/grid/result.txt"
    Invoke-CutlineVerificationProbe aim bell.BridgeJourney {param($homeDir) "$homeDir/scene",$Width,$Height}
    Write-Output 'Second throw and reticle checks passed.'
}
if ($selected -contains 'Preview') {
    Invoke-CutlineVerificationProbe strokes bell.BrushBench {param($homeDir) $homeDir,6}
    $rows=Import-Csv -LiteralPath "$dir/strokes/frames.csv"
    if($rows.Count -ne 252 -or @($rows|Where-Object {$_.newRenderer -ne 0}).Count){throw 'Unexpected renderer replacement.'}
    if($Full){
        Invoke-CutlineVerificationProbe cold bell.Dense {param($homeDir) $homeDir} @('-Ddense.cold=true')
        Invoke-CutlineVerificationProbe edits bell.Dense {param($homeDir) $homeDir} @('-Ddense.cold=false')
    }
    $impactFile=Join-Path $PSScriptRoot 'Preview/Slot5Impact.txt'
    Invoke-CutlineVerificationProbe impact bell.WorkshopShift {param($homeDir) $homeDir,0,$impactFile}
    Invoke-CutlineVerificationProbe shift bell.WorkshopShift {param($homeDir) $homeDir,$Minutes}
    Write-Output 'Preview geometry, exercises and release of tracked native buffers verified.'
}
Write-Output "Completed $Suite in $dir"
