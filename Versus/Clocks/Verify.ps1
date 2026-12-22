[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string] $App,
    [Parameter(Mandatory=$true)][string] $Output,
    [string] $Jdk,
    [string] $Game,
    [switch] $Waveforms,
    [string] $Python = "python"
)
$ErrorActionPreference = "Stop"
if (Test-Path -LiteralPath $Output) { throw "Choose a fresh output directory" }
$root = (Resolve-Path -LiteralPath $App).Path
if (Test-Path -LiteralPath "$root/app" -PathType Container) { $root = Join-Path $root "app" }
if (!(Get-ChildItem -LiteralPath $root -File -Filter 'cutline*.jar')) { throw "Expected the game app folder" }
if (!$Jdk) { $Jdk = Split-Path -Parent (Split-Path -Parent (Get-Command javac.exe).Source) }
if (Test-Path -LiteralPath "$Jdk/javac.exe") { $Jdk = Split-Path -Parent $Jdk }
$java = (Resolve-Path -LiteralPath "$Jdk/bin/java.exe").Path
$javac = (Resolve-Path -LiteralPath "$Jdk/bin/javac.exe").Path
$tests = @("$PSScriptRoot/CheckAllPairs.java", "$PSScriptRoot/GhostLab.java", "$PSScriptRoot/BenchMix.java")
$libs = "$root/*"
if ($Game) {
    $versus = (Resolve-Path -LiteralPath "$Game/versus/src/main").Path
    foreach ($name in "TwinSet", "TwinRace", "TwinGhost", "TwinAudio", "TwinResult") {
        $tests += "$versus/java/bell/$name.java"
    }
    $libs = "$versus/resources;$libs"
} elseif (!(Get-ChildItem -LiteralPath $root -File -Filter 'versus*.jar')) {
    throw "Expected VERSUS in the app folder. To compile from the repository instead, supply -Game."
}
$directory = (New-Item -ItemType Directory -Path $Output).FullName
$classes = (New-Item -ItemType Directory -Path "$directory/classes").FullName
& $javac --release 17 -encoding UTF-8 -cp $libs -d $classes $tests
if ($LASTEXITCODE -ne 0) { throw "Compilation failed" }

foreach ($test in "CheckAllPairs", "GhostLab", "BenchMix") {
    $out = if ($test -eq "BenchMix") { "$directory/capture" } else { "$directory/$test.csv" }
    $log = "$directory/$test.log"
    & $java "-Djava.io.tmpdir=$directory" "-Djava.awt.headless=true" -ea -Xmx192m -cp "$classes;$libs" "bell.$test" $out *> $log
    if ($LASTEXITCODE -ne 0) { Get-Content -LiteralPath $log -Tail 20; throw "$test failed" }
    Get-Content -LiteralPath $log -Tail 1
}
if ($Waveforms) {
    $log = "$directory/stereo.log"
    & $Python -B -X utf8 "$PSScriptRoot/stereo.py" "$directory/capture" *> $log
    if ($LASTEXITCODE -ne 0) { Get-Content -LiteralPath $log -Tail 20; throw "Offline stereo test failed" }
    Get-Content -LiteralPath $log -Tail 4
}
