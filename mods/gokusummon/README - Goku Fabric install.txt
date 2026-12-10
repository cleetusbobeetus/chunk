GOKU SUMMON - Fabric 1.21.10 server mod (1.22.6-fabric.8+1.21.10)

FOR THE SERVER OWNER
1. The server needs Fabric Loader 0.18 or newer and Fabric API for Minecraft 1.21.10
   (Fabric API: https://modrinth.com/mod/fabric-api - pick a 1.21.10 version).
2. Stop the server.
3. If the server already has another Goku mod in its mods folder (any jar with "GokuSummon" in the name),
   move it out of the mods folder. Only one Goku mod can be installed.
4. Copy the "mods" and "config" folders from this zip into the server folder, so you get:
     mods\GokuSummon-Fabric-1.22.6-fabric.8+1.21.10.jar
     config\GokuSummon\config.yml
5. Start the server. The console should say "Goku is ready".
   This is a server-side mod: players don't install the mod, only the resource pack.

RNG WHEEL (ChunkChange mod)
  The wheel hook is built into this jar. When the ChunkChange mod is on the server, the wheel's GOKU slot
  summons this Goku on the wheel's target (the viewer who triggered it is shown as the summoner) instead of
  ChunkChange's own Goku. Nothing else to set up, and the wheel config is not touched.
  Without ChunkChange the hook simply does nothing.
  - Make sure "goku" is enabled on the wheel (in config\chunkchange-rng.json; its weight sets how often it lands).
  - Test it:  /chunkchange run goku      (or /rng preview goku to see it land on the wheel)
  - Tested with ChunkChange 2.6.0 for 1.21.10. If another ChunkChange version changes its code,
    the GOKU slot falls back to ChunkChange's own Goku and /goku summon still works.

IF YOU USE THE LEVEL UP LEGENDS LAUNCHER
  The jar is named GokuSummon-Fabric-1.22.6-fabric.8+1.21.10.jar on purpose: that's the file name the
  launcher checks for, so pressing Start keeps this Goku instead of swapping in its own.
  The launcher also sets the server's resource pack to its old Goku pack. Turn that off: in server.properties
  empty these three lines (keep the "=" ) and restart:
     resource-pack=
     resource-pack-id=
     resource-pack-sha1=
  Otherwise players get the old Goku pack on top of this one.

FOR EVERY PLAYER
  Put GokuSummon-ResourcePack-1.21.10.zip in your resourcepacks folder and turn it on in
  Options > Resource Packs (put it above other packs). Without it Goku shows up as paper and has no sounds or glow.
  Close Minecraft before replacing the pack file with a newer one, or the sounds break.

COMMANDS (op level 2, or the server console without the slash)
  /goku summon <player> [viewer name]   summon Goku on a player
  /goku mui <player>                    start him at Ultra Instinct (quick test)
  /goku juggle [player]                 make a fighting Goku do the air juggle now
  /goku stop                            remove every Goku
  /goku reload                          reload config\GokuSummon\config.yml

TikFinity: action "Exec Minecraft Command" (no slash):  goku summon <player> {nickname}
Every setting is explained in config\GokuSummon\config.yml.
