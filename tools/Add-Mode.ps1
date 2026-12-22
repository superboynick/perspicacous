# Stage an additional game launcher without changing an existing Windows image.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet("Workshop","Versus")][string]$Mode,
    [Parameter(Mandatory)][string]$Player,
    [Parameter(Mandatory)][string]$Jar,
    [Parameter(Mandatory)][string]$Output
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

function Get-CutlineModeHash([string]$File) {
    $hash = [Security.Cryptography.SHA256]::Create()
    try {
        $stream = [IO.File]::OpenRead($File)
        try { return [BitConverter]::ToString($hash.ComputeHash($stream)) }
        finally { $stream.Dispose() }
    } finally { $hash.Dispose() }
}

function Get-CutlineModeInventory([string]$Folder) {
    $files = @{}
    foreach ($item in Get-ChildItem -LiteralPath $Folder -Recurse -Force) {
        if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) {
            throw "A portable app must contain ordinary files and folders. Check $($item.FullName)"
        }
        if (!$item.PSIsContainer) {
            $relative = $item.FullName.Substring($Folder.Length + 1)
            $files[$relative] = Get-CutlineModeHash $item.FullName
        }
    }
    return $files
}

function Test-CutlineModeInventory([string]$Folder, [hashtable]$Expected) {
    $found = Get-CutlineModeInventory $Folder
    if ($found.Count -ne $Expected.Count) { throw "Unexpected file count in $Folder" }
    foreach ($name in $Expected.Keys) {
        if ($found[$name] -ne $Expected[$name]) { throw "File verification failed for $name" }
    }
}

function Test-CutlineModeLaunch([string]$Folder, [string]$Name) {
    $exe = Join-Path $Folder $Name
    $working = [Management.Automation.WildcardPattern]::Escape($Folder)
    $child = Start-Process -FilePath $exe -WorkingDirectory $working -WindowStyle Hidden -ArgumentList '--check' -PassThru
    try {
        if (!$child.WaitForExit(120000)) {
            $child.Kill()
            [void]$child.WaitForExit(5000)
            throw "$Name timed out during its desktop check."
        }
        if ($child.ExitCode -ne 0) { throw "$Name failed its desktop check with exit code $($child.ExitCode)." }
        Write-Output "$Name --check passed"
    } finally {
        $child.Dispose()
    }
}

$source = (Resolve-Path -LiteralPath $Player).ProviderPath.TrimEnd('\')
$modeJar = (Resolve-Path -LiteralPath $Jar).ProviderPath
$target = [IO.Path]::GetFullPath($ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Output)).TrimEnd('\')
if (Test-Path -LiteralPath $target) { throw 'Choose an output directory that does not already exist.' }
if ($target.StartsWith($source + '\', [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Choose an output directory outside the original player.'
}
if (![Environment]::Is64BitOperatingSystem -or [Environment]::OSVersion.Platform -ne [PlatformID]::Win32NT) {
    throw 'Use Windows x64.'
}
$jdk = (Get-Command jpackage.exe -CommandType Application).Source
$version = & $jdk -J-XX:-UsePerfData --version
if ($LASTEXITCODE -ne 0 -or $version -notmatch '^21\.') { throw 'Use jpackage from a Windows x64 JDK 21.' }
$title = if ($Mode -eq 'Versus') { 'Versus' } else { 'Workshop' }
$caption = if ($Mode -eq 'Versus') { 'Versus' } else { 'Maze Workshop' }
$slug = $title.ToLowerInvariant()
$jarName = "$slug-1.0.0.jar"
$iconFile = if ($title -eq 'Workshop') { 'CUTLINE.ico' } else { '..\versus\Versus.ico' }
$icon = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot $iconFile)).ProviderPath
$additions = @("$title.exe", "app\$title.cfg", "app\$jarName")
$original = Get-CutlineModeInventory $source
foreach ($name in $additions) {
    if (Test-Path -LiteralPath (Join-Path $source $name)) { throw "Player already contains $name" }
}
foreach ($name in 'CUTLINE.exe','app\CUTLINE.cfg','app\cutline-1.0.0.jar','runtime\bin\server\jvm.dll','runtime\release') {
    if (!$original.ContainsKey($name)) { throw "Missing $name in the player." }
}
$jarHash = Get-CutlineModeHash $modeJar
$mainConfig = Get-Content -LiteralPath (Join-Path $source 'app\CUTLINE.cfg') -Encoding UTF8
$classpath = @($mainConfig -clike 'app.classpath=*')
if ($mainConfig -cnotcontains 'app.mainclass=bell.Launcher' -or $classpath.Count -ne 21 -or
        $classpath[0] -cne 'app.classpath=$APPDIR\cutline-1.0.0.jar' -or ($mainConfig -match '(workshop|versus)-1\.0\.0\.jar')) {
    throw 'Expected the original CUTLINE 1.0.0 launcher and twenty dependencies.'
}

# Stage on the same volume. The final directory only appears after both checks.
$parent = [IO.Directory]::CreateDirectory((Split-Path -Parent $target)).FullName
$token = '.cutline-' + [guid]::NewGuid().ToString('N')
$scratch = (New-Item -ItemType Directory -Path (Join-Path $parent $token)).FullName
$bundle = Join-Path $scratch 'player'
$savedTemp, $savedTmp, $savedOptions = $env:TEMP, $env:TMP, $env:JAVA_TOOL_OPTIONS
try {
    $check = [IO.Directory]::CreateDirectory((Join-Path $scratch 'check')).FullName
    $env:TEMP = $env:TMP = $check
    $listing = & (Join-Path (Split-Path -Parent $jdk) 'jar.exe') --list --file $modeJar
    if ($LASTEXITCODE -ne 0 -or $listing -cnotcontains "bell/$title.class") {
        throw "The $title JAR must contain bell.$title."
    }

    # Only JARs go into jpackage's input. Let the JDK create both the native
    # executable and the classpath. Never edit the campaign configuration.
    $app = [IO.Directory]::CreateDirectory((Join-Path $bundle 'app')).FullName
    # Another optional module can already be present. Give the new launcher
    # only its own module and the unmodified libraries listed by CUTLINE.
    $jars = @()
    foreach ($entry in $classpath) {
        if ($entry -cnotmatch '^app\.classpath=\$APPDIR\\([a-zA-Z0-9._-]+\.jar)$') {
            throw "Invalid entry in the campaign classpath."
        }
        $name = 'app\' + $Matches[1]
        if (!$original.ContainsKey($name) -or $jars -contains $name) { throw "Missing or duplicate dependency." }
        $jars += $name
    }
    foreach ($name in $jars) {
        [IO.File]::Copy((Join-Path $source $name), (Join-Path $bundle $name), $false)
    }
    [IO.File]::Copy($modeJar, (Join-Path $bundle $additions[2]), $false)
    $parameters = @(
        '--type', 'app-image', '--name', $title, '--app-version', '1.0.0',
        '--input', $app, '--dest', $scratch, '--runtime-image', (Join-Path $source 'runtime'),
        '--main-jar', $jarName, '--main-class', "bell.$title",
        '--icon', $icon, '--description', "CUTLINE - $caption",
        '--java-options', '-Dfile.encoding=UTF-8'
    )
    & $jdk @parameters
    if ($LASTEXITCODE -ne 0) { throw "jpackage failed to build $title." }
    $launch = Join-Path $scratch $title
    $config = Get-Content -LiteralPath (Join-Path $launch $additions[1]) -Encoding UTF8
    $expected = @('app.classpath=$APPDIR\' + $jarName) + $classpath
    if ($config -cnotcontains "app.mainclass=bell.$title" -or
            (($config -clike 'app.classpath=*') -join "|") -cne ($expected -join "|")) {
        throw "The JDK did not place $title first on the original classpath."
    }

    # Keep every player file, including hidden jpackage metadata and licenses.
    foreach ($name in $original.Keys) {
        if ($jars -contains $name) { continue }
        $to = Join-Path $bundle $name
        [void][IO.Directory]::CreateDirectory((Split-Path -Parent $to))
        [IO.File]::Copy((Join-Path $source $name), $to, $false)
    }
    $result = $original.Clone()
    $result[$additions[2]] = $jarHash
    foreach ($name in $additions[0..1]) {
        $from = Join-Path $launch $name
        [IO.File]::Copy($from, (Join-Path $bundle $name), $false)
        $result[$name] = Get-CutlineModeHash $from
    }
    $env:JAVA_TOOL_OPTIONS = '-Duser.home="' + $check + '" -XX:-UsePerfData'
    Test-CutlineModeLaunch $bundle 'CUTLINE.exe'
    Test-CutlineModeLaunch $bundle $additions[0]
    Test-CutlineModeInventory $source $original
    Test-CutlineModeInventory $bundle $result

    if ((Resolve-Path -LiteralPath $bundle).ProviderPath -ne (Join-Path $scratch 'player') -or
            (Split-Path -Parent $target) -ne $parent -or (Test-Path -LiteralPath $target)) {
        throw 'Output path changed during packaging.'
    }
    [IO.Directory]::Move($bundle, $target)
    Write-Output "Verified $($original.Count) original files and three $title additions in $target"
} finally {
    $env:TEMP, $env:TMP, $env:JAVA_TOOL_OPTIONS = $savedTemp, $savedTmp, $savedOptions
    # The only disposable tree is the unique staging folder created above.
    $resolved = (Resolve-Path -LiteralPath $scratch).ProviderPath
    if ($resolved -eq (Join-Path $parent $token) -and (Split-Path -Leaf $resolved) -eq $token -and
            !((Get-Item -LiteralPath $resolved -Force).Attributes -band [IO.FileAttributes]::ReparsePoint)) {
        Remove-Item -LiteralPath $resolved -Recurse -Force
    }
}
