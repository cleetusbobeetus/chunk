@echo off
REM One click: start the ChunkChange server, then open the private dashboard when it is ready.
cd /d "%~dp0"
rem Set up when the server files or the verified Java are missing (a fresh clone has neither).
if not exist "server\server.jar" goto setup
if not exist "server\libraries" goto setup
if not exist "server\java-path.txt" goto setup
if not exist "server\mods\worldregen-*.jar" goto setup
goto ready
:setup
echo The server is not set up yet. Running SETUP_SERVER first...
call "%~dp0SETUP_SERVER.bat"
if not exist "server\java-path.txt" exit /b 1
:ready
findstr /i "eula=true" "server\eula.txt" >nul 2>&1 || (
  echo Read https://aka.ms/MinecraftEULA and set eula=true in server\eula.txt, then run this again.
  pause
  exit /b 1
)
if exist "server\config\chunkchange-dashboard-url.txt" del "server\config\chunkchange-dashboard-url.txt"
rem Auto-restart launcher: /worldregen restart brings the server straight back.
start "ChunkChange Server" cmd /c "server\START_SERVER_LOOP.bat"
rem TikFinity bridge (TikTok Live only, optional): start it unless one is already listening on 4567.
rem Without Node.js, or without TikTok Live, the server still runs and can be played and tested.
where node >nul 2>&1
if errorlevel 1 (
  echo Node.js not found: skipping the TikFinity bridge. The server still runs without TikTok Live.
) else (
  netstat -ano | findstr /r /c:":4567 .*LISTENING" >nul 2>&1
  if errorlevel 1 (
    start "TikFinity Bridge" cmd /c "START-BRIDGE.bat"
  ) else (
    echo TikFinity bridge is already running on port 4567.
  )
)
echo Waiting for the server to start (up to 3 minutes)...
for /l %%i in (1,1,90) do (
  if exist "server\config\chunkchange-dashboard-url.txt" goto open
  timeout /t 2 /nobreak >nul
)
echo Server did not report the dashboard URL in time. Check the server window.
pause
exit /b 1
:open
call "%~dp0OPEN_DASHBOARD.bat"
