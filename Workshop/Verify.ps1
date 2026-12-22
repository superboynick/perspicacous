[CmdletBinding()]
param(
    [string]$Project = '.',
    [string]$Lib,
    [string]$Output = ('CUTLINE-check-' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff')),
    [string]$Jdk
)
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path -LiteralPath $Project).Path
if (!$Lib) {
    $Lib = Join-Path $PSScriptRoot '..\..\CUTLINE\app'
    if (!(Test-Path -LiteralPath $Lib)) { $Lib = Join-Path $repo 'release\CUTLINE\app' }
}
$library = (Resolve-Path -LiteralPath $Lib).Path
$core = Join-Path $library 'cutline-1.0.0.jar'
if (!(Test-Path -LiteralPath $core -PathType Leaf)) { throw 'Point -Lib at the CUTLINE app directory with cutline-1.0.0.jar.' }
$root = (Resolve-Path -LiteralPath (Join-Path $repo 'workshop\src')).Path
$source = Join-Path $root 'main\java\bell'
$resources = Join-Path $root 'main\resources'
$tests = Join-Path $root 'test\java\bell\workshop'
$checks = Join-Path $PSScriptRoot 'checks'
$reference = Join-Path $PSScriptRoot 'reference'
if (!(Test-Path -LiteralPath "$resources\challenges\01-Keyhole.maze")) { throw 'Missing workshop resources under -Project.' }
if ($Jdk) {
    $bin = (Resolve-Path -LiteralPath $Jdk).Path
    if (Test-Path -LiteralPath "$bin\bin\javac.exe") { $bin = Join-Path $bin 'bin' }
} else {
    $bin = Split-Path -Parent (Get-Command javac.exe -CommandType Application | Select-Object -First 1).Path
}
$javac = (Resolve-Path -LiteralPath "$bin\javac.exe").Path
$java = (Resolve-Path -LiteralPath "$bin\java.exe").Path
if (Test-Path -LiteralPath $Output) { throw 'Choose an unused -Output directory.' }
$dest = (New-Item -ItemType Directory -Path $Output).FullName
$classes = (New-Item -ItemType Directory -Path "$dest\classes").FullName
$temp = (New-Item -ItemType Directory -Path "$dest\tmp").FullName
$homeDir = (New-Item -ItemType Directory -Path "$dest\home").FullName
$report = Join-Path $dest 'report.txt'
$utf8 = New-Object System.Text.UTF8Encoding($false)
function Write-CutlineResult([string]$Line) {
    [System.IO.File]::AppendAllText($report, $Line + [Environment]::NewLine, $utf8)
    Write-Output $Line
}
# Always put fresh compilation and the matching resources ahead of all installed JARs.
$classpath = "$classes;$resources;$library\*"
$probes = @('DraftChecks', 'RouteChecks', 'PilotChecks', 'ReplayChecks', 'ChallengeChecks')
$files = @("$source\ChallengeProgress.java", "$source\WorkshopMaps.java", "$source\WorkshopRace.java", "$source\WorkshopReview.java")
$files += @(Get-ChildItem -LiteralPath "$source\workshop" -Filter '*.java' -File | Sort-Object Name | ForEach-Object { $_.FullName })
$files += @($probes | ForEach-Object { Join-Path $tests "$_.java" })
$files += @(Get-ChildItem -LiteralPath $checks -Filter '*.java' -File | Sort-Object Name | ForEach-Object { $_.FullName })
$hash = (Get-FileHash -LiteralPath $core -Algorithm SHA256).Hash
Write-CutlineResult "CUTLINE Workshop / core SHA-256 $hash"
if ($hash -ne '7BA22864B66A43B4245E3A9392D2CB5FCE89CD4C14436E4379A0B2E5DFDEA6BE') {
    Write-CutlineResult 'Warning: the game JAR differs from the reference build.'
}
& $javac "-J-Djava.io.tmpdir=$temp" "-J-Duser.home=$homeDir" '-J-Djava.awt.headless=true' '-proc:none' --release 17 -encoding UTF-8 -cp $classpath -d $classes @files
if ($LASTEXITCODE -ne 0) { throw 'Workshop verification did not compile.' }
function Invoke-CutlineCheck([string]$Class,[string[]]$Inputs) {
    Write-Output "Checking $Class"
    $lines = & $java "-Duser.home=$homeDir" "-Djava.io.tmpdir=$temp" '-Djava.awt.headless=true' '-Duser.language=en' '-Duser.country=US' -Xmx192m -cp $classpath $Class @Inputs
    if ($LASTEXITCODE -ne 0) { throw "$Class failed." }
    foreach ($line in $lines) { Write-CutlineResult $line }
}
Invoke-CutlineCheck bell.Origins @($classes, $resources, $core)
foreach ($probe in $probes) { Invoke-CutlineCheck "bell.workshop.$probe" }
Invoke-CutlineCheck bell.Integration @("$dest\demo")
Invoke-CutlineCheck bell.ChallengeRuns @("$dest\practice", "$resources\challenges")
Invoke-CutlineCheck bell.KeysReplay @("$dest\recorded", "512")
$expected = @(Get-ChildItem -LiteralPath $reference -File)
if ($expected.Count -ne 25 -or @(Get-ChildItem -LiteralPath "$dest\recorded" -File).Count -ne 25) {
    throw 'Expected 25 generated files and 25 reference files.'
}
foreach ($file in $expected) {
    $saved = Join-Path "$dest\recorded" $file.Name
    if ((Get-FileHash -LiteralPath $saved).Hash -ne (Get-FileHash -LiteralPath $file.FullName).Hash) {
        throw "Mismatch in $($file.Name)"
    }
}
Write-CutlineResult 'All 25 starter files match the reference byte for byte.'
Invoke-CutlineCheck bell.workshop.Stress @("512")
Invoke-CutlineCheck bell.workshop.Mutations @("$dest\examples", "1024")
Write-CutlineResult 'PASS - Workshop verification completed.'
