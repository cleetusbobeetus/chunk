@echo off
rem Starts the TikTok Live reader: streamer's gifts -> ChunkChange commands over the server's RCON. No TikFinity.
title TikTok Live -> ChunkChange
cd /d "%~dp0tools\tiktok-live" || (echo Could not open the TikTok folder. & pause & exit /b 1)
where node >nul 2>nul
if errorlevel 1 (
  echo Node.js 20+ is needed for TikTok Live. Install the LTS version from https://nodejs.org and run this again.
  pause
  exit /b 1
)
if not exist node_modules\tiktok-live-connector (
  echo Installing the TikTok Live connector the first time...
  call npm install --no-audit --no-fund
  if errorlevel 1 (echo npm install failed. & pause & exit /b 1)
)
node index.js
echo.
echo TikTok reader stopped.
pause
