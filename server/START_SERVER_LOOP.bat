@echo off
rem Auto-restart launcher. Use this one instead of START_SERVER.bat.
rem /worldregen restart (in game, op only) writes restart.flag and stops the server;
rem this window then starts it again. A normal "stop" or a crash closes the window.
title ChunkChange 1.21.10 Fabric Server (auto-restart)
cd /d "%~dp0"
findstr /i "eula=true" eula.txt >nul || (echo Read https://aka.ms/MinecraftEULA then set eula=true in eula.txt & pause & exit /b 1)

:run
if exist restart.flag del restart.flag
"C:\Users\Zane\Downloads\New folder\anychunk\tools\jdk21\jdk-21.0.13+9\bin\java.exe" -Xms2G -Xmx4G -jar fabric-server-launch.jar nogui
if exist restart.flag (
  echo.
  echo Restart requested in game. Starting again in 5 seconds...
  timeout /t 5 /nobreak >nul
  goto run
)
echo.
echo Server stopped. Press any key to close this window.
pause
