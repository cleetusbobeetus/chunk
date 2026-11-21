@echo off
rem Auto-restart launcher. Use this one instead of START_SERVER.bat.
rem /worldregen restart (in game, op only) kicks players, writes restart.flag and stops the server.
rem This window then restarts the TikFinity bridge and starts the server again (about 15 seconds).
rem A normal "stop" or a crash closes the window.
title ChunkChange 1.21.10 Fabric Server (auto-restart)
cd /d "%~dp0"
findstr /i "eula=true" eula.txt >nul || (echo Read https://aka.ms/MinecraftEULA then set eula=true in eula.txt & pause & exit /b 1)

:run
if exist restart.flag del restart.flag
"C:\Users\Zane\Downloads\New folder\anychunk\tools\jdk21\jdk-21.0.13+9\bin\java.exe" -Xms2G -Xmx4G -jar fabric-server-launch.jar nogui
if exist restart.flag (
  echo.
  echo Restart requested in game. Restarting the bridge and server in 2 seconds...
  timeout /t 2 /nobreak >nul
  rem Close the old bridge window (exact title, so no other window is touched), then start a fresh one.
  taskkill /FI "WINDOWTITLE eq TikFinity RCON Bridge" /T /F >nul 2>&1
  start "TikFinity Bridge" cmd /c "%~dp0..\START-BRIDGE.bat"
  goto run
)
echo.
echo Server stopped. Press any key to close this window.
pause
