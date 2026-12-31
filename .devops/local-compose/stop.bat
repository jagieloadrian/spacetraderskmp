@echo off
cd /d "%~dp0"
docker compose down
if errorlevel 1 (
  echo The game was not stopped. Is Docker Desktop running?
) else (
  echo The game is stopped. Your ships and credits are kept.
)
pause
