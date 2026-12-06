@echo off
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0SETUP_SERVER.ps1"
if errorlevel 1 echo Setup failed. Check setup-error.txt and the messages above.
pause
