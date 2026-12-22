# Bootstrap the in-process VERSUS tests with only the app JARs and a JDK.
[CmdletBinding(DefaultParameterSetName='App')]
param(
    [Parameter(Mandatory,ParameterSetName='App',Position=0)]
    [string]$App,
    [Parameter(Mandatory,ParameterSetName='Classpath')]
    [string]$Classpath,
    [string]$Jdk,
    [string]$Output,
    [switch]$Capture,
    [ValidateSet('en','zh')][string]$Language='zh',
    [switch]$CleanShots
)

$ErrorActionPreference='Stop'
Set-StrictMode -Version Latest
if ($PSCmdlet.ParameterSetName -eq 'App') {
    $folder=(Get-Item -LiteralPath $App).FullName
    if (-not (Test-Path -LiteralPath $folder -PathType Container)) {
        throw 'Specify the VERSUS app directory.'
    }
    # The desktop launcher gives VERSUS first pick of the Chinese font and
    # keyboard resources. Do not rely on the JVM's wildcard ordering.
    $game=@(Get-ChildItem -LiteralPath $folder -Filter 'versus-*.jar' -File)
    if ($game.Count -ne 1) {
        throw 'Expected one versus-*.jar in the app directory. A custom build can use -Classpath.'
    }
    $Classpath=$game[0].FullName+[IO.Path]::PathSeparator+(Join-Path $folder '*')
}
if ($Jdk) {
    $java=Join-Path $Jdk 'bin/java.exe'
    $javac=Join-Path $Jdk 'bin/javac.exe'
    if (!(Test-Path -LiteralPath $java -PathType Leaf) -or !(Test-Path -LiteralPath $javac -PathType Leaf)) {
        throw 'Pass the JDK installation folder to -Jdk.'
    }
} else {
    $java=(Get-Command java -CommandType Application | Select-Object -First 1).Source
    $javac=(Get-Command javac -CommandType Application | Select-Object -First 1).Source
}

if (!$Output) {
    $Output=Join-Path ([IO.Path]::GetTempPath()) ('CUTLINE-RelayPlay-'+[Guid]::NewGuid().ToString('N'))
}
$Output=$ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Output)
if (Test-Path -LiteralPath $Output) { throw "Choose a new output directory. Already exists $Output" }
$classes=Join-Path $Output 'classes'
$profile=Join-Path $Output 'profile'
$cache=Join-Path $Output 'cache'
$null=New-Item -ItemType Directory -Path $Output
$null=New-Item -ItemType Directory -Path $classes,$profile,$cache
Write-Host "Output   $Output"

$src=Join-Path $PSScriptRoot 'src/bell'
$files=@(Get-ChildItem -LiteralPath $src -Filter '*.java' -File | Select-Object -ExpandProperty FullName)
& $javac -encoding UTF-8 --release 17 -cp $Classpath -d $classes @files
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed. Check the JDK and the classpath for the matching VERSUS build.' }

$cp=$classes+[IO.Path]::PathSeparator+$Classpath
$vm=@('-Xmx384m','-Dfile.encoding=UTF-8',"-Djava.io.tmpdir=$cache","-Duser.home=$profile",'-cp',$cp)
& $java @vm bell.VerifyRelay $PSScriptRoot $Output
if ($LASTEXITCODE -ne 0) { throw 'Simulation check failed.' }
if ($Capture -or $CleanShots) {
    $destination=Join-Path $Output 'Shots'
    $scenes=Join-Path $PSScriptRoot 'Scenes.tsv'
    $mode=if ($CleanShots) { 'clean' } else { 'standard' }
    & $java @vm bell.Spotlights $destination $scenes $Language $mode
    if ($LASTEXITCODE -ne 0) { throw 'WATCH navigation or hidden OpenGL check failed.' }
}
Write-Host "RelayPlay passed   $Output"
