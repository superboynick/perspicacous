[CmdletBinding()]
param(
    [string]$Lib=(Join-Path $PSScriptRoot '..\..\CUTLINE\app'),
    [ValidateSet(17,21)] [int]$Version=21,
    [string]$Jdk,
    [switch]$Installed,
    [switch]$Full,
    [int]$Width=720,
    [int]$Height=405,
    [string]$PointerSource,
    [string]$Output
)
$ErrorActionPreference='Stop'
if(!$Jdk){$Jdk=Split-Path -Parent (Split-Path -Parent (Get-Command javac.exe).Source)}
$libDir=(Resolve-Path -LiteralPath $Lib).Path
if(!$Output){$Output="$PSScriptRoot/run-$Version-$([Guid]::NewGuid().ToString('N').Substring(0,9))"}
if(Test-Path -LiteralPath $Output){throw 'Choose an unused output directory.'}
$run=(New-Item -ItemType Directory -Path $Output).FullName
"Output: $run"
$orig=$env:TEMP,$env:TMP
$java=Join-Path $Jdk 'bin/java.exe'
$javac=Join-Path $Jdk 'bin/javac.exe'
if(!(Test-Path -LiteralPath $javac -PathType Leaf)){throw 'Pass -Jdk with a JDK installation directory.'}
& $javac -version
try{
    $env:TEMP=$env:TMP=(New-Item -ItemType Directory -Path "$run/temp").FullName
    $dirs=if($Installed){@('candidate')}else{@('base','candidate')}
    foreach($label in $dirs){
        $wd=(New-Item -ItemType Directory -Path "$run/$label").FullName
        $classes=(New-Item -ItemType Directory -Path "$wd/classes").FullName
        $files=@()
        if($label -eq 'candidate' -and !$Installed){
            $files+=Get-ChildItem -LiteralPath "$PSScriptRoot/candidate" -Recurse -Filter '*.java' | ForEach-Object FullName
        }
        $src=[IO.File]::ReadAllText("$PSScriptRoot/AimMatrix.java")
        if($label-eq'candidate'){$src=$src.Replace('/* BEFORE_STEP */','device.beforeTick(s.player,device.input);')}
        [IO.File]::WriteAllText("$wd/AimMatrix.java",$src,[Text.UTF8Encoding]::new($false))
        $files+="$wd/AimMatrix.java"
        $files+="$PSScriptRoot/AimJourney.java"
        $argsCompile=@("-J-Duser.home=$wd","-J-Djava.io.tmpdir=$env:TEMP",'-proc:none','--release','17','-encoding','UTF-8','-classpath',"$libDir/*",'-d',$classes)
        & $javac @argsCompile @files
        if($LASTEXITCODE-ne 0){throw "compile $label"}
        $argsRun=@("-Duser.home=$wd","-Djava.io.tmpdir=$env:TEMP",'-Djava.awt.headless=true','-Xmx256m','-cp',"$classes;$libDir/*")
        & $java @argsRun bell.AimMatrix $label $wd | Tee-Object -FilePath "$wd/log.txt"
        if($LASTEXITCODE-ne 0){throw "matrix $label"}
        if($label -eq 'candidate') {
            $opts=if($Full){@('full')}else{@()}
            & $java @argsRun bell.AimJourney "$wd/game" $Width $Height @opts | Tee-Object -FilePath "$wd/route-log.txt"
            if($LASTEXITCODE-ne 0){throw "journey $label"}
            $probe=(New-Item -ItemType Directory -Path "$wd/probe").FullName
            $source=if($PointerSource){$PointerSource}else{"$PSScriptRoot/candidate/src/main/java/bell/Controls.java"}
            $body=[IO.File]::ReadAllText($source)
            $body=$body.Replace('import static org.lwjgl.glfw.GLFW.*;','import static bell.PointerProbe.*;')
            $body=$body.Replace('return ((Lwjgl3Graphics)Gdx.graphics).getWindow().getWindowHandle();','return 42L;')
            if($body.Contains('org.lwjgl') -or $body.Contains('Gdx.graphics') -or !$body.Contains('import static bell.PointerProbe.*;')){throw 'Native pointer mock did not apply cleanly'}
            [IO.File]::WriteAllText("$probe/Controls.java",$body,[Text.UTF8Encoding]::new($false))
            $argsCompile[-1]=$probe
            & $javac @argsCompile "$probe/Controls.java" "$PSScriptRoot/PointerProbe.java"
            if($LASTEXITCODE-ne 0){throw "probe compile $label"}
            $argsRun[-1]="$probe;$classes;$libDir/*"
            & $java @argsRun bell.PointerProbe | Tee-Object -FilePath "$wd/pointer-log.txt"
            if($LASTEXITCODE-ne 0){throw "probe $label"}
        }
    }
} finally { $env:TEMP,$env:TMP=$orig }
