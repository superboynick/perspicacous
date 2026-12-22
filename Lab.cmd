@echo off
setlocal EnableExtensions DisableDelayedExpansion
cd /d "%~dp0" || exit /b 1
set "profile=-Duser.home=%CD%\classroom-data"
set "worksrc=workshop/src/main/java;src/main/java"
set "workres=workshop/src/main/resources;src/main/resources"
set "vssrc=versus/src/main/java;src/main/java"
set "vsres=versus/src/main/resources;src/main/resources"
if /i "%~1"=="maze" goto maze
if /i "%~1"=="test" goto test
if /i "%~1"=="paths" goto paths
if /i "%~1"=="split" goto split
if /i "%~1"=="versus" goto versus
if /i "%~1"=="versus-check" goto versus
if /i "%~1"=="workshop" goto workshop
if /i "%~1"=="workshop-check" goto workshop

javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath src/main/java -d out/game src/main/java/bell/Launcher.java
if errorlevel 1 exit /b 1
java "%profile%" -cp "out/game;src/main/resources;lib/*" bell.Launcher %*
exit /b %errorlevel%

:maze
javac --release 17 -encoding UTF-8 -cp src/main/java -sourcepath src/main/java -d out/maze MazeLab.java
if errorlevel 1 exit /b 1
java "%profile%" -cp "out/maze;src/main/resources" MazeLab
exit /b %errorlevel%

:test
javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath "src/main/java;src/test/java" -d out/test src/test/java/bell/GameChecks.java
if errorlevel 1 exit /b 1
java "%profile%" -cp "out/test;src/main/resources;src/test/resources;lib/*" bell.GameChecks
exit /b %errorlevel%

:paths
javac --release 17 -encoding UTF-8 -cp "%worksrc%" -sourcepath "%worksrc%" -d out/paths WorkshopLab.java
if errorlevel 1 exit /b 1
java "%profile%" -cp "out/paths;%workres%" WorkshopLab
exit /b %errorlevel%

:workshop
javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath "%worksrc%" -d out/workshop workshop/src/main/java/bell/Workshop.java
if errorlevel 1 exit /b 1
set "workcp=out/workshop;%workres%;lib/*"
if /i "%~1"=="workshop-check" goto check
java "%profile%" -cp "%workcp%" bell.Workshop %2 %3 %4 %5 %6 %7 %8 %9
exit /b %errorlevel%

:check
java "%profile%" -cp "%workcp%" bell.Workshop --check
exit /b %errorlevel%

:split
javac --release 17 -encoding UTF-8 -cp . -d out/split VersusLab.java
if errorlevel 1 exit /b 1
java "%profile%" -cp out/split VersusLab
exit /b %errorlevel%

:versus
javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath "%vssrc%" -d out/versus versus/src/main/java/bell/Versus.java
if errorlevel 1 exit /b 1
set "vscp=out/versus;%vsres%;lib/*"
if /i "%~1"=="versus-check" goto versuscheck
java "%profile%" -cp "%vscp%" bell.Versus %2 %3 %4 %5 %6 %7 %8 %9
exit /b %errorlevel%

:versuscheck
java "%profile%" -cp "%vscp%" bell.Versus --check
exit /b %errorlevel%
