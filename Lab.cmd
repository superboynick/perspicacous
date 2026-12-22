@echo off
setlocal EnableExtensions DisableDelayedExpansion
cd /d "%~dp0" || exit /b 1
if /i "%~1"=="maze" goto maze
if /i "%~1"=="test" goto test

javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath src/main/java -d out src/main/java/bell/Launcher.java
if errorlevel 1 exit /b 1
java -cp "out;src/main/resources;lib/*" bell.Launcher %*
exit /b %errorlevel%

:maze
javac --release 17 -encoding UTF-8 -cp src/main/java -sourcepath src/main/java -d out MazeLab.java
if errorlevel 1 exit /b 1
java -cp "out;src/main/resources" MazeLab
exit /b %errorlevel%

:test
javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath "src/main/java;src/test/java" -d out src/test/java/bell/GameChecks.java
if errorlevel 1 exit /b 1
java -cp "out;src/main/resources;src/test/resources;lib/*" bell.GameChecks
exit /b %errorlevel%
