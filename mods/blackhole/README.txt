BLACK HOLE 2.2.0 - Fabric 1.21.10 mod
================================

IMPORTANT: this mod goes on the SERVER *and* in EVERY PLAYER'S GAME.
The server runs the black hole (growing, eating blocks, killing); each player's game does the pull you feel
and draws the black hole. A player without it won't be pulled or see it properly.

INSTALL ON THE SERVER
1. Stop the server.
2. Put both files from "mods" in the server's mods folder:
     blackhole-fabric-2.2.0+1.21.10.jar
     fabric-api-0.138.4+1.21.10.jar   (skip it if the server already has Fabric API for 1.21.10)
3. Put "config/blackhole.json" in the server's config folder (replace the old one if there is one).
4. Start the server.

INSTALL IN EACH PLAYER'S GAME (and for singleplayer)
1. Close Minecraft.
2. Put the same two jars in the Fabric 1.21.10 profile's mods folder
   (e.g. %APPDATA%\.minecraft\mods, or the profile's own game folder).
3. Put "config/blackhole.json" in that profile's config folder (keeps the game and server settings the same).

Needs Minecraft 1.21.10 with the Fabric loader (0.16 or newer) and Fabric API.

WHAT CHANGED IN 2.2.0
  The new Black Hole build (owner, 2026-12-17): blocks are torn off the world around the hole in a time-budgeted
  pass (BlackHoleBits), the pull beats sneaking at a ledge (PlayerEdgeMixin), and pull/eat bookkeeping per section.
  Our safety caps from 2.1.2 are kept (maxSize 96, dormantSeconds 900) and so is the tuned config.
  Source: mods/blackhole/source (decompiled from the owner's 2.0.0 build with Vineflower, intermediary names, so it
  builds with "mappings net.fabricmc:intermediary"). "gradlew build" (JDK 21) gives the shipped JAR byte for byte.

WHAT CHANGED IN 2.1.x
  The blocks you see flying into the hole are the real ones: the server takes each block out of the world the
  moment it starts flying (2.0.0 flew copies while the real block stayed put). Everything else (size, growth, pull
  radius, hunting, killing, the hole staying after it feeds) and the tuned config are exactly 2.0.0. Source: mods/blackhole/source (decompiled from 2.0.0, Mojang names; build with
  "gradlew build", JDK 21). Server and players need 2.1.x together (the launcher installs both).

RNG WHEEL (ChunkChange mod)
  When ChunkChange is on the server, its BLACK HOLE wheel outcome (event black_hole) spawns this mod's
  black hole 6 blocks above the target instead of ChunkChange's own. Nothing to set up.
  Test it:  /chunkchange run black_hole
  Without ChunkChange the mod works on its own with the commands below.

COMMANDS (ops / console, e.g. the launcher)
  /blackhole spawn [player] [viewer name]   spawn one at a player (each use adds another)
  /blackhole kill                           remove all black holes
  /blackhole pause | resume                 freeze / unfreeze them
  /blackhole grow <n>                       growth speed (n x default)
  /blackhole pull <n>                       pull strength (n x default)
  /blackhole follow <n>                     how fast it follows (n x default)
  /blackhole damage true|false              whether it hurts players

THE CONFIG (config/blackhole.json) - the tuned one
  killWithinSeconds: 15   it hunts its target down and kills them within about 15 seconds
  maxSize: 96             the biggest a hole can get (radius in blocks) when "limit" is 0 (2.1.2)
  dormantSeconds: 900     a hole that has fed (or lost its target) collapses after 15 minutes (2.1.2)
  grow / growSpeed        it slowly grows after a kill
  pull / pullSpeed        the pull towards it
  damage                  whether it hurts players
Change values with the commands above, or edit the file while the server and game are closed.
