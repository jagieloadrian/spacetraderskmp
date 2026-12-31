@echo off
setlocal
cd /d "%~dp0"
if "%PORT%"=="" set PORT=8080
if not exist compose.yaml goto packed
where docker >nul 2>nul
if errorlevel 1 goto missing
docker info >nul 2>nul
if errorlevel 1 goto silent
echo Starting the game. The first start downloads several hundred MB.
docker compose up -d --wait
if errorlevel 1 goto failed
echo The game is ready: http://localhost:%PORT%
start "" "http://localhost:%PORT%"
exit /b 0

:packed
echo Extract the whole zip file to a folder first, then open start.bat there.
goto stopped
:missing
echo Docker is missing. Install Docker Desktop from https://docs.docker.com/get-started/get-docker/ and try again.
goto stopped
:silent
echo Docker does not answer. Start Docker Desktop, wait until it is ready and try again.
goto stopped
:failed
echo The game did not start. When port %PORT% is taken, type in this folder: set PORT=8090
echo and then: start.bat
:stopped
pause
exit /b 1
