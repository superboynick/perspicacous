[CmdletBinding(DefaultParameterSetName='seconds')]
param(
    [Parameter(Mandatory=$true)][string]$App,
    [Parameter(Mandatory=$true)][string]$Output,
    [Parameter(ParameterSetName='seconds')][ValidateRange(1,2147483647)][int]$Seconds=90,
    [Parameter(ParameterSetName='minutes',Mandatory=$true)][ValidateRange(1,35791394)][int]$Minutes,
    [ValidateSet(4,5)][int]$Fps=5,
    [string]$VersusJar,
    [string]$Jdk
)
$ErrorActionPreference='Stop'
if ($PSCmdlet.ParameterSetName -eq 'minutes') { $Seconds=$Minutes*60 }
if (!$Jdk) { $Jdk=Split-Path -Parent (Split-Path -Parent (Get-Command javac.exe).Source) }
$javac=(Resolve-Path -LiteralPath "$Jdk/bin/javac.exe").Path
$java=(Resolve-Path -LiteralPath "$Jdk/bin/java.exe").Path
$source=(Resolve-Path -LiteralPath "$PSScriptRoot/Shift.java").Path
$jarRoot=(Resolve-Path -LiteralPath $App).Path
if (Test-Path -LiteralPath "$jarRoot/app" -PathType Container) { $jarRoot=Join-Path $jarRoot 'app' }
$jars=@(Get-ChildItem -LiteralPath $jarRoot -File -Filter '*.jar' | Where-Object Name -NotLike 'versus*.jar')
if (!($jars | Where-Object Name -Like 'cutline*.jar')) { throw 'Missing the game in -App' }
if (!$VersusJar) {
    $candidate=@(Get-ChildItem -LiteralPath $jarRoot -File -Filter 'versus*.jar')
    if ($candidate.Length -ne 1) { throw 'Expected exactly one versus JAR. Specify -VersusJar for a separate build.' }
    $VersusJar=$candidate[0].FullName
}
$entry=(Get-Item -LiteralPath $VersusJar)
if ($entry.Name -notlike 'versus*.jar') { throw 'Expected versus*.jar' }
if (Test-Path -LiteralPath $Output) { throw 'Choose a fresh output directory.' }
$root=(New-Item -ItemType Directory -Path $Output).FullName
if ($root.Contains(';')) { throw 'The Java class path cannot contain semicolons in the directory name' }
foreach ($name in 'app','classes','home','tmp','profile') {
    New-Item -ItemType Directory -Path "$root/$name" | Out-Null
}
# Take a private snapshot before starting the JVM so Windows never locks a release file overnight.
foreach ($jar in @($entry)+$jars) {
    Copy-Item -LiteralPath $jar.FullName -Destination "$root/app" -ErrorAction Stop
}
Get-ChildItem -LiteralPath "$root/app" -File -Filter '*.jar' | Sort-Object Name | ForEach-Object {
    "$( (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash )  $($_.Name)"
} | Set-Content -LiteralPath "$root/jars.sha256" -Encoding Ascii
Copy-Item -LiteralPath $source -Destination "$root/Shift.java"
$cp="$root/app/$($entry.Name);$root/app/*"
Write-Output "Shift $Seconds s / $Fps fps. Output $root"
Write-Output "Create $root/STOP to stop at the next frame."
Push-Location -LiteralPath $root
try {
    & $javac '-J-XX:-UsePerfData' "-J-Duser.home=$root/home" "-J-Djava.io.tmpdir=$root/tmp" --release 17 -encoding UTF-8 -cp $cp -d "$root/classes" "$root/Shift.java" > compile.log 2> compile.err
    if ($LASTEXITCODE -ne 0) { Get-Content -LiteralPath compile.err -Tail 25; throw "Compile failed: $LASTEXITCODE" }
    & $java '-XX:-UsePerfData' '-XX:ErrorFile=hs_err_pid%p.log' '-Xmx384m' '-Djava.awt.headless=true' "-Djava.io.tmpdir=$root/tmp" "-Duser.home=$root/home" "-Dorg.lwjgl.system.SharedLibraryExtractPath=$root/tmp/lwjgl" -ea -cp "$root/classes;$cp" bell.Shift $root $Seconds $Fps > run.log 2> run.err
    if ($LASTEXITCODE -ne 0) { Get-Content -LiteralPath run.err -Tail 25; throw "Shift failed: $LASTEXITCODE" }
    if (!(Test-Path -LiteralPath 'summary.txt' -PathType Leaf)) { throw 'Missing clean-exit record' }
    Get-Content -LiteralPath 'summary.txt'
} finally {
    Pop-Location
}
