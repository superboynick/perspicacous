# Run from a Windows x64 checkout with JDK 21. No installer or administrator rights needed.
[CmdletBinding()]
param([switch]$Offline, [switch]$CampaignOnly)

$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest
# A PowerShell 7 host can pass its module search path to powershell.exe.
# Use the Windows versions of hashing and ZIP tools inside this script.
if ($PSVersionTable.PSEdition -eq "Desktop") {
    foreach ($module in "Microsoft.PowerShell.Utility", "Microsoft.PowerShell.Archive") {
        Import-Module -Name "$PSHOME\Modules\$module\$module.psd1" -Scope Local
    }
}
$repo = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "..")).Path
$version = "1.0.0"

function Test-CutlineApplication([string]$Path, [string]$Name = "CUTLINE.exe") {
    $executable = (Resolve-Path -LiteralPath (Join-Path $Path $Name)).Path
    $folder = [Management.Automation.WildcardPattern]::Escape($Path)
    $process = Start-Process -FilePath $executable -WorkingDirectory $folder -WindowStyle Hidden -PassThru -ArgumentList "--check"
    try {
        if (!$process.WaitForExit(90000)) {
            $process.Kill()
            throw "$Name failed to finish its desktop check in 90 seconds."
        }
        if ($process.ExitCode -ne 0) { throw "$Name exited with code $($process.ExitCode)." }
    } finally {
        $process.Dispose()
    }
}

Push-Location -LiteralPath $repo
try {
    $jdk = (Get-Command jpackage.exe -ErrorAction Stop).Source
    $jdkVersion = (& $jdk --version | Select-Object -Last 1)
    if ($jdkVersion -notmatch '^21\.') { throw "Packaging requires the JDK 21 jpackage utility." }
    if (![Environment]::Is64BitOperatingSystem) { throw "A Windows x64 host is required." }
    $gradle = @("--console", "plain", "check", "installDist")
    if (!$CampaignOnly) {
        $gradle += @("workshopJar", "checkWorkshop", "verifyWorkshop", "versusJar", "checkVersus", "verifyVersus")
    }
    if ($Offline) { $gradle += "--offline" }
    & .\gradlew.bat @gradle
    if ($LASTEXITCODE -ne 0) { throw "Gradle verification failed." }

    $destination = Join-Path $repo "release"
    $build = Join-Path $repo "build"
    $id = [Guid]::NewGuid().ToString("N")
    $temp = Join-Path $build ("windows-" + $id)
    $lib = Join-Path $temp "lib"
    $app = Join-Path $temp "CUTLINE"
    $output = "CUTLINE-Windows-x64.zip"
    $staged = Join-Path $temp $output
    $archive = Join-Path $destination $output
    New-Item -ItemType Directory -Path $lib | Out-Null
    New-Item -ItemType Directory -Path $destination -Force | Out-Null

    $installed = Join-Path $repo "build\install\cutline\lib"
    Get-ChildItem -LiteralPath $installed -File -Filter "*.jar" |
        Where-Object { $_.Name -notmatch "natives-(macos|linux|windows-x86)" } |
        Copy-Item -Destination $lib
    $inventory = Get-Content -LiteralPath "notices\windows-x64.sha256"
    foreach ($entry in $inventory) {
        $parts = $entry -split '\s+',2
        $jar = Join-Path $lib $parts[1]
        if ((Get-FileHash -LiteralPath $jar -Algorithm SHA256).Hash -ne $parts[0]) {
            throw "The release inventory does not match $jar."
        }
    }
    if ((Get-ChildItem -LiteralPath $lib -Filter "*.jar" -File).Count -ne ($inventory.Count + 1)) {
        throw "Update the notices and Windows dependency inventory before packaging."
    }

    $parameters = @(
        "--type", "app-image", "--name", "CUTLINE", "--app-version", $version,
        "--input", $lib, "--dest", $temp, "--main-jar", "cutline-$version.jar",
        "--main-class", "bell.Launcher", "--icon", (Join-Path $repo "tools\CUTLINE.ico"),
        "--description", "CUTLINE - Three races against time",
        "--add-modules", "java.base,java.desktop,java.logging,java.management,java.naming,java.prefs,jdk.unsupported,jdk.crypto.ec,jdk.localedata",
        "--jlink-options", "--strip-debug --no-header-files --no-man-pages --strip-native-commands --include-locales=en,zh --compress=zip-6",
        "--java-options", "-Dfile.encoding=UTF-8"
    )
    & $jdk @parameters
    if ($LASTEXITCODE -ne 0) { throw "jpackage failed." }
    Copy-Item -LiteralPath "notices" -Destination (Join-Path $app "notices") -Recurse
    # Preserve the original Windows text files when packaging either a
    # GitHub source ZIP or a checkout with a different core.autocrlf.
    $utf8 = [Text.UTF8Encoding]::new($false, $true)
    foreach ($notice in Get-ChildItem -LiteralPath (Join-Path $app "notices") -File -Recurse) {
        if ($notice.Extension -in '.txt', '.md', '.sha256') {
            $content = [IO.File]::ReadAllText($notice.FullName, $utf8)
            [IO.File]::WriteAllText($notice.FullName, ($content -replace '\r?\n', "`r`n"), $utf8)
        }
    }
    Copy-Item -LiteralPath "docs\PLAY.txt" -Destination $app
    Test-CutlineApplication -Path $app
    if (!$CampaignOnly) {
        $combined = Join-Path $temp "combined\CUTLINE"
        & .\workshop\Add-Workshop.ps1 -Player $app -Jar ".\build\libs\workshop-$version.jar" -Output $combined
        $app = Join-Path $temp "players\CUTLINE"
        & .\tools\Add-Mode.ps1 -Mode Versus -Player $combined -Jar ".\build\libs\versus-$version.jar" -Output $app
        Copy-Item -LiteralPath "workshop\src\main\resources\challenges" -Destination (Join-Path $app "Challenges") -Recurse
        Copy-Item -LiteralPath "docs\VERSUS.txt" -Destination $app
    }
    Compress-Archive -LiteralPath $app -DestinationPath $staged -CompressionLevel Optimal

    # Verify what the player receives, including a path with spaces and Chinese characters.
    $testPath = Join-Path $temp ("Test " + [char]0x8BD5 + [char]0x73A9)
    Expand-Archive -LiteralPath $staged -DestinationPath $testPath
    $unpacked = Join-Path $testPath "CUTLINE"
    Test-CutlineApplication -Path $unpacked
    if (!$CampaignOnly) {
        Test-CutlineApplication -Path $unpacked -Name "Workshop.exe"
        Test-CutlineApplication -Path $unpacked -Name "Versus.exe"
    }
    foreach ($item in Get-ChildItem -LiteralPath $app -Recurse -Force -File) {
        $relative = $item.FullName.Substring($app.Length + 1)
        $received = Join-Path $unpacked $relative
        if ((Get-FileHash -LiteralPath $received).Hash -ne (Get-FileHash -LiteralPath $item.FullName).Hash) {
            throw "Extraction changed $relative."
        }
    }
    if (!(Test-Path -LiteralPath (Join-Path $unpacked "notices\README.md"))) {
        throw "The archive is missing the third-party notice index."
    }
    if (!(Test-Path -LiteralPath (Join-Path $unpacked "runtime\legal\java.base\LICENSE"))) {
        throw "The archive is missing runtime notices."
    }
    Copy-Item -LiteralPath $staged -Destination $archive -Force
    $checksum = (Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash.ToLowerInvariant()
    Set-Content -LiteralPath "$archive.sha256" -Encoding ASCII -Value "$checksum  $output"
    Write-Output ("Verified " + $archive)
    Write-Output ("SHA-256 " + $checksum)

    # The only removal is the newly generated, unique staging directory under build.
    $actual = (Resolve-Path -LiteralPath $temp).Path
    $parent = (Split-Path -Parent $actual)
    $expected = Join-Path $repo "build"
    if ($actual -eq $temp -and $parent -eq $expected -and (Split-Path -Leaf $actual) -eq ("windows-" + $id)) {
        Remove-Item -LiteralPath $actual -Recurse -Force
    }
} finally {
    Pop-Location
}
