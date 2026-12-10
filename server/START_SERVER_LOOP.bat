@echo off
rem Auto-restart launcher for the ChunkChange server. START_CHUNKCHANGE.bat and START_SERVER.bat both use this file.
rem /worldregen restart (in game, op only) writes restart.flag and stops the server;
rem this window then starts it again. A normal "stop" or a crash closes the window.
title ChunkChange 1.21.10 Fabric Server (auto-restart)
cd /d "%~dp0"
findstr /i "eula=true" eula.txt >nul || (echo Read https://aka.ms/MinecraftEULA then set eula=true in eula.txt & pause & exit /b 1)

rem Java 21 is found on every PC: the JDK SETUP_SERVER verified (java-path.txt), else any JDK 21 under tools\jdk21.
rem Nothing here is tied to one PC's folder names.
set "JAVA="
if exist java-path.txt set /p JAVA=<java-path.txt
if defined JAVA if not exist "%JAVA%" set "JAVA="
if not defined JAVA for /d %%D in ("%~dp0..\tools\jdk21\*") do if exist "%%~fD\bin\java.exe" set "JAVA=%%~fD\bin\java.exe"
if not defined JAVA (
  echo No Java 21 found. Run SETUP_SERVER.bat first, then start the server again.
  pause
  exit /b 1
)

:run
if exist restart.flag del restart.flag
"%JAVA%" -Xms2G -Xmx4G -jar fabric-server-launch.jar nogui
if exist restart.flag (
  echo.
  echo Restart requested in game. Starting again in 5 seconds...
  timeout /t 5 /nobreak >nul
  goto run
)
echo.
echo Server stopped. Press any key to close this window.
pause
