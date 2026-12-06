# Opens the private ChunkChange dashboard as its own app window at the bottom-left of a monitor.
# Change these to taste:
$Monitor = 'secondary'   # 'secondary' (falls back to primary if you only have one) or 'primary'
$Width   = 470
$Height  = 900
$Margin  = 8

$ErrorActionPreference = 'Stop'
$base = Split-Path -Parent $MyInvocation.MyCommand.Path
$urlFile = Join-Path $base 'server\config\chunkchange-dashboard-url.txt'
if (-not (Test-Path $urlFile)) { Write-Host 'Dashboard URL not found yet. Start the server first (server\START_SERVER.bat).' -ForegroundColor Yellow; exit 1 }
$url = (Get-Content $urlFile | Select-Object -First 1).Trim()

Add-Type -AssemblyName System.Windows.Forms
$screens = [System.Windows.Forms.Screen]::AllScreens
$screen = $screens | Where-Object { -not $_.Primary } | Select-Object -First 1
if ($Monitor -eq 'primary' -or -not $screen) { $screen = [System.Windows.Forms.Screen]::PrimaryScreen }
$wa = $screen.WorkingArea
$h = [Math]::Min($Height, $wa.Height - 2 * $Margin)
$x = $wa.Left + $Margin
$y = $wa.Bottom - $h - $Margin

$browsers = @(
  "${env:ProgramFiles(x86)}\Microsoft\Edge\Application\msedge.exe",
  "$env:ProgramFiles\Microsoft\Edge\Application\msedge.exe",
  "$env:ProgramFiles\Google\Chrome\Application\chrome.exe",
  "${env:ProgramFiles(x86)}\Google\Chrome\Application\chrome.exe",
  "$env:LOCALAPPDATA\Google\Chrome\Application\chrome.exe")
$exe = $browsers | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
if (-not $exe) { Start-Process $url; exit 0 }   # fallback: default browser tab

# separate profile = the window position flags are honoured and hotkey settings persist
$profileDir = Join-Path $base 'tools\dashboard-profile'
New-Item -ItemType Directory -Force -Path $profileDir | Out-Null
Start-Process $exe -ArgumentList @("--app=$url", "--window-position=$x,$y", "--window-size=$Width,$h",
  "--user-data-dir=$profileDir", '--no-first-run', '--no-default-browser-check')
Write-Host "Dashboard opened on $($screen.DeviceName) at $x,$y"
