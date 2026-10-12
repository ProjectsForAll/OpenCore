@echo off
setlocal EnableExtensions

cd /d "%~dp0"

echo Stopping Gradle daemons...
if exist "gradlew.bat" (
   call gradlew.bat --stop >nul 2>&1
) else (
   echo Warning: gradlew.bat not found; skipping daemon stop.
)

ping -n 3 127.0.0.1 >nul

set "FAILED="
for %%D in (build common\build simple\build essentials\build lobby\build libs\build) do call :remove "%%~D"

if defined FAILED (
   echo.
   echo Close any terminal or IDE whose working directory is under a build\ folder,
   echo stop running Gradle/Java tasks for this project, then run this script again.
   exit /b 1
)

echo Successfully removed build directories.
exit /b 0

:remove
if not exist "%~1" exit /b 0

echo Removing %~1 ...

attrib -R "%~1\*" /S /D >nul 2>&1
rmdir /S /Q "%~1" 2>nul

if not exist "%~1" exit /b 0

echo Direct delete failed; trying robocopy mirror trick...
set "EMPTY=%TEMP%\opendonut-empty-%RANDOM%"
mkdir "%EMPTY%" 2>nul
robocopy "%EMPTY%" "%~1" /MIR /R:1 /W:1 /NFL /NDL /NJH /NJS >nul
rmdir /S /Q "%EMPTY%" 2>nul
attrib -R "%~1\*" /S /D >nul 2>&1
rmdir /S /Q "%~1" 2>nul

if exist "%~1" (
   echo FAILED: Could not delete %~1.
   set "FAILED=1"
)
exit /b 0
