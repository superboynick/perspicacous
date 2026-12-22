@echo off
setlocal
cd /d "%~dp0"
call gradlew.bat --quiet installDist
if errorlevel 1 goto failed
call "%~dp0build\install\cutline\bin\cutline.bat" %*
if not errorlevel 1 exit /b 0
:failed
echo.
echo CUTLINE could not start. This source launcher needs JDK 17 or 21.
echo The portable Windows package includes its own Java runtime.
pause
exit /b 1
