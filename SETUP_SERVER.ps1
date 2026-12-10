# ==========================================================
#  LEGENDARY UPS - ChunkChange 1.21.10  (Fabric)
#  Builds the mod (with tests) and sets up a 1.21.10 Fabric test server.
#  Safe to re-run: it rebuilds the mod and replaces old ChunkChange jars.
# ==========================================================
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'   # makes Invoke-WebRequest much faster on PowerShell 5.1
Add-Type -AssemblyName System.IO.Compression.FileSystem

$McVersion        = '1.21.10'
$LoaderVersion    = '0.18.4'
$FabricApiVersion = '0.138.4+1.21.10'
$ServerPort       = 25567    # Paper/other servers keep 25565 / 25566
$RconPort         = 25577

$base    = Split-Path -Parent $MyInvocation.MyCommand.Path
$server  = Join-Path $base 'server'
$mods    = Join-Path $server 'mods'
$tools   = Join-Path $base 'tools'
$client  = Join-Path $base 'CLIENT_MODS'
$clientPacks = Join-Path $base 'CLIENT_RESOURCEPACKS'
$log     = Join-Path $base 'setup-error.txt'

function Step($n, $text) { Write-Host ''; Write-Host "[$n/7] $text" -ForegroundColor Yellow }

function Get-JavaMajor([string]$javaExe) {
    $out = (& cmd.exe /d /c "`"$javaExe`" -version 2>&1" | Out-String)
    $m = [regex]::Match($out, 'version\s+"(\d+)')
    if ($m.Success) { return [int]$m.Groups[1].Value }
    return 0
}

function Get-FabricModVersion([string]$jarPath) {
    $zip = [IO.Compression.ZipFile]::OpenRead($jarPath)
    try {
        $entry = $zip.GetEntry('fabric.mod.json')
        if (-not $entry) { return [version]'0.0' }
        $reader = New-Object IO.StreamReader($entry.Open())
        try { $metadata = $reader.ReadToEnd() | ConvertFrom-Json } finally { $reader.Dispose() }
        $match = [regex]::Match([string]$metadata.version, '^\d+(?:\.\d+){1,3}')
        if (-not $match.Success) { return [version]'0.0' }
        return [version]$match.Value
    } finally { $zip.Dispose() }
}

# Returns a JDK home (folder containing bin\javac.exe) with exactly Java 21, or $null.
function Find-Jdk {
    $candidates = New-Object System.Collections.Generic.List[string]
    if ($env:JAVA_HOME) { $candidates.Add($env:JAVA_HOME) }
    $local = Join-Path $tools 'jdk21'
    if (Test-Path $local) { Get-ChildItem $local -Directory | ForEach-Object { $candidates.Add($_.FullName) } }
    foreach ($root in @('C:\Program Files\Eclipse Adoptium', 'C:\Program Files\Java', 'C:\Program Files\Microsoft',
                        'C:\Program Files\Zulu', 'C:\Program Files\BellSoft', 'C:\Program Files\Amazon Corretto',
                        "$env:USERPROFILE\.jdks")) {
        if (Test-Path $root) { Get-ChildItem $root -Directory -ErrorAction SilentlyContinue | ForEach-Object { $candidates.Add($_.FullName) } }
    }
    $onPath = (Get-Command javac.exe -ErrorAction SilentlyContinue)
    if ($onPath) { $candidates.Add((Split-Path (Split-Path $onPath.Source -Parent) -Parent)) }

    $best = $null; $bestVer = 0
    foreach ($jdkHome in $candidates) {
        $javac = Join-Path $jdkHome 'bin\javac.exe'
        $java  = Join-Path $jdkHome 'bin\java.exe'
        if ((Test-Path $javac) -and (Test-Path $java)) {
            $v = Get-JavaMajor $java
            # The mods pin a Java 21 toolchain, so only a 21 JDK counts (Java 22+ fails Gradle).
            # When none is found, step 1 downloads a portable Temurin 21 into tools\jdk21.
            if ($v -eq 21) { return $jdkHome }
        }
    }
    return $best
}

try {
    Write-Host ''
    Write-Host '==============================================' -ForegroundColor Cyan
    Write-Host ' LEGENDARY UPS - CHUNKCHANGE 1.21.10 SETUP' -ForegroundColor Cyan
    Write-Host '==============================================' -ForegroundColor Cyan

    # ---------------------------------------------------------------- 1. JDK
    Step 1 'Finding a Java 21+ JDK (javac is required to build)...'
    $jdk = Find-Jdk
    if (-not $jdk) {
        Write-Host 'No JDK found. Downloading a portable Eclipse Temurin 21 JDK into .\tools (no installer, ~190 MB)...'
        New-Item -ItemType Directory -Force -Path $tools | Out-Null
        $zip = Join-Path $tools 'temurin21.zip'
        Invoke-WebRequest -Uri 'https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse' -OutFile $zip
        $dest = Join-Path $tools 'jdk21'
        if (Test-Path $dest) { Remove-Item $dest -Recurse -Force }
        Expand-Archive -Path $zip -DestinationPath $dest -Force
        Remove-Item $zip -Force
        $jdk = Find-Jdk
        if (-not $jdk) { throw 'Downloaded JDK could not be found after extraction.' }
    }
    $javaExe = Join-Path $jdk 'bin\java.exe'
    $env:JAVA_HOME = $jdk
    $env:PATH = "$(Join-Path $jdk 'bin');$env:PATH"
    Write-Host "Using JDK: $jdk (Java $(Get-JavaMajor $javaExe))" -ForegroundColor Green

    # ---------------------------------------------------------------- 2. BUILD
    Step 2 'Building ChunkChange and WorldRegen...'
    # The ChunkChange source lives in its own folder with its own Gradle build.
    $chunkSrc = Join-Path $base 'ChunkChange-2.6.0-source-extracted\ChunkChange-2.6.0-no-roulette'
    Push-Location $chunkSrc
    try {
        & (Join-Path $chunkSrc 'gradlew.bat') clean build --no-daemon
        if ($LASTEXITCODE -ne 0) { throw "Gradle build failed with exit code $LASTEXITCODE. Scroll up for the first error." }
    } finally { Pop-Location }

    $jar = Get-ChildItem (Join-Path $chunkSrc 'build\libs') -Filter 'chunkchange-*.jar' |
           Where-Object { $_.Name -notmatch '(sources|dev|javadoc)' } | Select-Object -First 1
    if (-not $jar) { throw 'Built ChunkChange jar not found in the ChunkChange build\libs.' }
    Write-Host "Built: $($jar.Name)" -ForegroundColor Green

    # WorldRegen (/worldregen) is a server-only mod with its own Gradle build.
    $worldRegenDir = Join-Path $base 'WorldRegen'
    Push-Location $worldRegenDir
    try {
        & (Join-Path $worldRegenDir 'gradlew.bat') clean build --no-daemon
        if ($LASTEXITCODE -ne 0) { throw "WorldRegen Gradle build failed with exit code $LASTEXITCODE. Scroll up for the first error." }
    } finally { Pop-Location }
    $worldJar = Get-ChildItem (Join-Path $worldRegenDir 'build\libs') -Filter 'WorldRegen-*.jar' |
                Where-Object { $_.Name -notmatch '(sources|dev|javadoc)' } | Select-Object -First 1
    if (-not $worldJar) { throw 'Built WorldRegen jar not found in WorldRegen\build\libs.' }
    Write-Host "Built: $($worldJar.Name)" -ForegroundColor Green

    # ---------------------------------------------------------------- 3. FABRIC SERVER
    Step 3 "Installing Fabric server for Minecraft $McVersion (loader $LoaderVersion)..."
    New-Item -ItemType Directory -Force -Path $server, $mods | Out-Null
    $launcher = Join-Path $server 'fabric-server-launch.jar'
    # The git repo has the launcher jar but not server.jar or libraries (gitignored), so a fresh clone must run the installer too.
    $serverReady = (Test-Path (Join-Path $server 'server.jar')) -and (Test-Path (Join-Path $server 'libraries'))
    if (-not ((Test-Path $launcher) -and $serverReady)) {
        $installers = Invoke-RestMethod -Uri 'https://meta.fabricmc.net/v2/versions/installer' -TimeoutSec 60
        $installer = @($installers | Where-Object { $_.stable }) | Select-Object -First 1
        if (-not $installer) { throw 'No stable Fabric installer found.' }
        $installerJar = Join-Path $server 'fabric-installer.jar'
        Invoke-WebRequest -Uri $installer.url -OutFile $installerJar
        Push-Location $server
        try {
            & $javaExe -jar $installerJar server -mcversion $McVersion -loader $LoaderVersion -downloadMinecraft
            if ($LASTEXITCODE -ne 0) { throw "Fabric installer failed with exit code $LASTEXITCODE." }
        } finally { Pop-Location }
        if (-not (Test-Path $launcher)) { throw 'fabric-server-launch.jar was not created.' }
    } else {
        Write-Host 'Fabric server already installed - keeping it.'
    }

    # ---------------------------------------------------------------- 4. FABRIC API
    Step 4 "Installing Fabric API $FabricApiVersion..."
    $apiName = "fabric-api-$FabricApiVersion.jar"
    if (-not (Test-Path (Join-Path $mods $apiName))) {
        Get-ChildItem $mods -Filter 'fabric-api-*.jar' -ErrorAction SilentlyContinue | Remove-Item -Force
        $versions = Invoke-RestMethod -Uri 'https://api.modrinth.com/v2/project/P7dR8mSH/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%221.21.10%22%5D' -Headers @{ 'User-Agent' = 'LegendaryUps-ChunkChange/2.0' } -TimeoutSec 60
        $v = @($versions | Where-Object { $_.version_number -eq $FabricApiVersion }) | Select-Object -First 1
        if (-not $v) { $v = @($versions) | Select-Object -First 1; Write-Host "Pinned version missing, using $($v.version_number)" -ForegroundColor Yellow }
        $file = @($v.files | Where-Object { $_.primary }) | Select-Object -First 1
        if (-not $file) { $file = @($v.files) | Select-Object -First 1 }
        Invoke-WebRequest -Uri $file.url -OutFile (Join-Path $mods $file.filename)
    }
    Write-Host 'Fabric API ready.' -ForegroundColor Green

    # ---------------------------------------------------------------- 5. MOD
    Step 5 'Installing ChunkChange, GokuSummon and WitherStorm Fabric mods and the Goku resource pack...'
    $chunkJarToInstall = $jar.FullName
    $builtChunkVersion = Get-FabricModVersion $chunkJarToInstall
    $installedChunkJars = @(
        Get-ChildItem $mods -Filter 'chunkchange-*.jar' -ErrorAction SilentlyContinue
        Get-ChildItem $client -Filter 'chunkchange-*.jar' -ErrorAction SilentlyContinue
    )
    foreach ($installedChunk in $installedChunkJars) {
        if ((Get-FabricModVersion $installedChunk.FullName) -gt $builtChunkVersion) {
            $chunkJarToInstall = $installedChunk.FullName
            $builtChunkVersion = Get-FabricModVersion $chunkJarToInstall
        }
    }
    $chunkInstallStage = Join-Path $tools (Split-Path $chunkJarToInstall -Leaf)
    Copy-Item $chunkJarToInstall $chunkInstallStage -Force
    Get-ChildItem $mods -Filter 'chunkchange-*.jar' -ErrorAction SilentlyContinue | Remove-Item -Force
    Get-ChildItem $mods -Filter 'GokuSummon-Fabric-*.jar' -ErrorAction SilentlyContinue | Remove-Item -Force
    Get-ChildItem $mods -Filter 'WitherStorm-Fabric-*.jar' -ErrorAction SilentlyContinue | Remove-Item -Force
    Copy-Item $chunkInstallStage $mods -Force
    # Prefer a jar built from source here (build\libs keeps older builds, so take the highest mod version). The Goku and
    # WitherStorm sources are not in git, so a fresh PC uses the prebuilt jars the repo ships (mods\gokusummon\mods, mods\witherstorm).
    $gokuJar = Get-ChildItem (Join-Path $base 'mods\gokusummon\build\libs') -Filter 'GokuSummon-Fabric-*.jar' -ErrorAction SilentlyContinue |
               Where-Object { $_.Name -notmatch '(sources|dev|javadoc)' } |
               Sort-Object @{ Expression = { Get-FabricModVersion $_.FullName } }, LastWriteTime -Descending | Select-Object -First 1
    if (-not $gokuJar) {
        $gokuJar = Get-ChildItem (Join-Path $base 'mods\gokusummon\mods') -Filter 'GokuSummon-Fabric-*.jar' -ErrorAction SilentlyContinue |
                   Sort-Object @{ Expression = { Get-FabricModVersion $_.FullName } }, LastWriteTime -Descending | Select-Object -First 1
    }
    $witherJar = Get-ChildItem (Join-Path $base 'mods\witherstorm\build\libs') -Filter 'WitherStorm-Fabric-*.jar' -ErrorAction SilentlyContinue |
                 Where-Object { $_.Name -notmatch '(sources|dev|javadoc)' } | Select-Object -First 1
    if (-not $witherJar) {
        $witherJar = Get-ChildItem (Join-Path $base 'mods\witherstorm') -Filter 'witherstorm-fabric-*.jar' -ErrorAction SilentlyContinue | Select-Object -First 1
    }
    if (-not $gokuJar) { throw 'GokuSummon Fabric jar not found (no build and no prebuilt jar in mods\gokusummon\mods).' }
    if (-not $witherJar) { throw 'WitherStorm Fabric jar not found (no build and no prebuilt jar in mods\witherstorm).' }
    Copy-Item $gokuJar.FullName $mods -Force
    Copy-Item $witherJar.FullName $mods -Force
    # WorldRegen: replace any older build so /worldregen is always the one this repo ships.
    Get-ChildItem $mods -Filter 'worldregen-*.jar' -ErrorAction SilentlyContinue | Remove-Item -Force
    Copy-Item $worldJar.FullName $mods -Force
    # client copy: put BOTH jars from this folder into your 1.21.10 Fabric client's mods folder
    New-Item -ItemType Directory -Force -Path $client | Out-Null
    Get-ChildItem $client -Filter '*.jar' -ErrorAction SilentlyContinue | Remove-Item -Force
    Copy-Item $chunkInstallStage $client -Force
    Copy-Item $gokuJar.FullName $client -Force
    Copy-Item $witherJar.FullName $client -Force
    Get-ChildItem $mods -Filter 'fabric-api-*.jar' | Copy-Item -Destination $client -Force

    # Goku resource pack (models, auras, sounds). Players put it in their resourcepacks folder and turn it on.
    # The server's resources folder keeps a copy too. Both copies are replaced on every run.
    $packZip = Join-Path $base 'mods\gokusummon\GokuSummon-ResourcePack-1.21.10.zip'
    if (-not (Test-Path $packZip)) { throw 'GokuSummon resource pack not found in mods\gokusummon.' }
    $serverResources = Join-Path $server 'resources'
    New-Item -ItemType Directory -Force -Path $serverResources, $clientPacks | Out-Null
    Get-ChildItem $serverResources, $clientPacks -Filter 'GokuSummon-ResourcePack-*.zip' -ErrorAction SilentlyContinue | Remove-Item -Force
    Copy-Item $packZip $serverResources -Force
    Copy-Item $packZip $clientPacks -Force

    # This PC's Minecraft: put the pack in .minecraft\resourcepacks and switch it on in options.txt (Options > Resource Packs).
    $mcDir = Join-Path $env:APPDATA '.minecraft'
    $packId = 'file/' + (Split-Path $packZip -Leaf)
    if (Test-Path $mcDir) {
        $mcPacks = Join-Path $mcDir 'resourcepacks'
        New-Item -ItemType Directory -Force -Path $mcPacks | Out-Null
        Get-ChildItem $mcPacks -Filter 'GokuSummon-ResourcePack-*.zip' -ErrorAction SilentlyContinue | Remove-Item -Force
        Copy-Item $packZip $mcPacks -Force
        # The player's client needs Fabric (loader and profile) and the same mods as the server, or the pack alone does nothing.
        $fabricVersionDir = Join-Path $mcDir ("versions\fabric-loader-$LoaderVersion-$McVersion")
        if (-not (Test-Path $fabricVersionDir)) {
            $clientInstaller = Join-Path $tools 'fabric-installer-client.jar'
            if (-not (Test-Path $clientInstaller)) {
                $fInstallers = Invoke-RestMethod -Uri 'https://meta.fabricmc.net/v2/versions/installer' -TimeoutSec 60
                $fInstaller = @($fInstallers | Where-Object { $_.stable }) | Select-Object -First 1
                Invoke-WebRequest -Uri $fInstaller.url -OutFile $clientInstaller
            }
            & $javaExe -jar $clientInstaller client -dir $mcDir -mcversion $McVersion -loader $LoaderVersion -noprofile
            if ($LASTEXITCODE -ne 0) { throw "Fabric client installer failed with exit code $LASTEXITCODE." }
        }
        Write-Host "Fabric $LoaderVersion for Minecraft $McVersion is in $mcDir (profile: fabric-loader-$LoaderVersion-$McVersion)." -ForegroundColor Green
        # Same mods as CLIENT_MODS. Only ChunkChange, GokuSummon, WitherStorm and Fabric API jars in .minecraft\mods are replaced; other mods stay.
        $mcMods = Join-Path $mcDir 'mods'
        New-Item -ItemType Directory -Force -Path $mcMods | Out-Null
        Get-ChildItem $mcMods -Filter '*.jar' -ErrorAction SilentlyContinue | Where-Object { $_.Name -match '^(chunkchange|GokuSummon-Fabric|WitherStorm-Fabric|fabric-api)-' } | Remove-Item -Force
        Get-ChildItem $client -Filter '*.jar' | Copy-Item -Destination $mcMods -Force
        Write-Host "Client mods copied to $mcMods." -ForegroundColor Green
        $options = Join-Path $mcDir 'options.txt'
        if (-not (Test-Path $options)) {
            Write-Host 'Minecraft has not been started on this PC yet: start it once, close it, then run setup again to switch the Goku pack on.' -ForegroundColor Yellow
        } else {
            if (Get-Process -Name javaw, Minecraft -ErrorAction SilentlyContinue) {
                Write-Host 'Minecraft is open: close it and run setup again. Minecraft rewrites options.txt when it closes and would drop the pack switch.' -ForegroundColor Yellow
            }
            if (-not (Test-Path "$($options).before-goku")) { Copy-Item $options "$($options).before-goku" }
            $lines = @(Get-Content $options)
            $idx = -1
            for ($i = 0; $i -lt $lines.Count; $i++) { if ($lines[$i] -match '^resourcePacks:') { $idx = $i } }
            $items = @()
            if ($idx -ge 0) {
                $inner = $lines[$idx] -replace '^resourcePacks:\[(.*)\]\s*$', '$1'
                $items = @($inner -split ',' | ForEach-Object { $_.Trim().Trim('"') } | Where-Object { $_ })
            }
            $items = @($items | Where-Object { $_ -notlike 'file/GokuSummon-ResourcePack-*' })
            $items += $packId
            $value = 'resourcePacks:[' + (($items | ForEach-Object { '"' + $_ + '"' }) -join ',') + ']'
            if ($idx -ge 0) { $lines[$idx] = $value } else { $lines += $value }
            [IO.File]::WriteAllLines($options, [string[]]$lines, (New-Object Text.UTF8Encoding $false))
            Write-Host "Goku pack switched on in $options (other packs kept; backup: options.txt.before-goku)." -ForegroundColor Green
        }
    } else {
        Write-Host 'No .minecraft folder on this PC: copy CLIENT_RESOURCEPACKS\GokuSummon-ResourcePack-1.21.10.zip into the resourcepacks folder of the Minecraft that plays AnyChunk.' -ForegroundColor Yellow
    }

    # ---------------------------------------------------------------- 6. SERVER CONFIG
    Step 6 'Configuring server.properties (port, RCON for the launcher)...'
    $props = Join-Path $server 'server.properties'
    $lines = @()
    if (Test-Path $props) { $lines = @(Get-Content $props) }
    function Set-Prop([string]$key, [string]$value, [bool]$onlyIfMissing = $false) {
        $idx = -1
        for ($i = 0; $i -lt $script:lines.Count; $i++) { if ($script:lines[$i] -match ('^' + [regex]::Escape($key) + '=')) { $idx = $i } }
        if ($idx -ge 0) { if (-not $onlyIfMissing) { $script:lines[$idx] = "$key=$value" } }
        else { $script:lines += "$key=$value" }
    }
    $rconPass = -join ((48..57) + (65..90) + (97..122) | Get-Random -Count 24 | ForEach-Object { [char]$_ })
    Set-Prop 'server-port' "$ServerPort"
    Set-Prop 'enable-rcon' 'true' $true
    Set-Prop 'rcon.port' "$RconPort" $true
    Set-Prop 'rcon.password' $rconPass $true
    Set-Prop 'motd' 'ChunkChange 1.21.10 Test Server' $true
    Set-Prop 'max-players' '10' $true
    Set-Prop 'white-list' 'true' $true
    Set-Prop 'view-distance' '8' $true
    Set-Prop 'simulation-distance' '6' $true
    Set-Content -Path $props -Value $lines -Encoding ASCII
    $eula = Join-Path $server 'eula.txt'
    if (-not (Test-Path $eula)) { Set-Content -Path $eula -Value 'eula=false' -Encoding ASCII }

    # ---------------------------------------------------------------- 7. START SCRIPT
    Step 7 'Writing the server start scripts...'
    # One launcher for every PC: START_SERVER.bat is the auto-restart loop (so /worldregen restart brings the server back).
    # It finds Java through server\java-path.txt, which is the JDK verified above.
    Copy-Item (Join-Path $server 'START_SERVER_LOOP.bat') (Join-Path $server 'START_SERVER.bat') -Force
    Set-Content -Path (Join-Path $server 'java-path.txt') -Value $javaExe -Encoding ASCII

    if (Test-Path $log) { Remove-Item $log -Force }
    $rconLine = ($lines | Where-Object { $_ -match '^rcon.password=' }) -replace '^rcon.password=', ''
    Write-Host ''
    Write-Host '==============================================' -ForegroundColor Green
    Write-Host ' SETUP COMPLETE' -ForegroundColor Green
    Write-Host '==============================================' -ForegroundColor Green
    Write-Host "ChunkChange  : $(Split-Path $chunkJarToInstall -Leaf)"
    Write-Host "WorldRegen   : $($worldJar.Name)  (/worldregen)"
    Write-Host "GokuSummon   : $($gokuJar.Name)"
    Write-Host "WitherStorm  : $($witherJar.Name)"
    Write-Host "Goku pack    : $(Split-Path $packZip -Leaf)  (server\resources and CLIENT_RESOURCEPACKS)"
    Write-Host "Game port    : $ServerPort   (connect to localhost:$ServerPort)"
    Write-Host "RCON         : 127.0.0.1:$RconPort  password in server\server.properties (the launcher sends TikTok gifts here)"
    Write-Host 'Client mods  : copy everything in CLIENT_MODS into each 1.21.10 Fabric client mods folder'
    Write-Host 'Client pack  : copied to .minecraft\resourcepacks and switched on for this PC (other players: copy CLIENT_RESOURCEPACKS zip in and turn it on)'
    Write-Host 'Next         : accept the EULA in server\eula.txt, then run server\START_SERVER.bat'
}
catch {
    $message = ($_ | Out-String)
    $message | Set-Content -Path $log
    Write-Host ''
    Write-Host "SETUP FAILED: $message" -ForegroundColor Red
    Write-Host "Error saved to $log" -ForegroundColor Yellow
    exit 1
}
