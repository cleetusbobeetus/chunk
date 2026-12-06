@echo off
title ChunkChange 1.21.10 Fabric Server
cd /d "%~dp0"
findstr /i "eula=true" eula.txt >nul || (echo Read https://aka.ms/MinecraftEULA then set eula=true in eula.txt & pause & exit /b 1)
"C:\Users\Zane\Downloads\New folder\anychunk\tools\jdk21\jdk-21.0.13+9\bin\java.exe" -Xms2G -Xmx4G -jar fabric-server-launch.jar nogui
echo.
echo Server stopped. Review any errors above.
pause
