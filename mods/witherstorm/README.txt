WITHER STORM - Fabric 1.21.10 mod
==================================

INSTALL ON A SERVER
1. Stop the server.
2. Upload everything in "mods" to the server's mods folder (REPLACE any older Wither Storm jar):
     witherstorm-fabric-1.0.0.jar     (the Wither Storm)
     fabric-api-0.138.4+1.21.10.jar   (required; skip it if the server already has Fabric API for 1.21.10)
   Delete any other Wither Storm jar in there (for example WitherStorm-Fabric-1.0.0-fabric.1+1.21.10.jar).
3. Upload "config/WitherStorm/config.yml" to the server's config/WitherStorm/ folder (create it if needed,
   replace the old one). This is the tuned config, see "WHAT'S IN THIS CONFIG" below.
4. Start the server. The console should say "Wither Storm ready".

INSTALL FOR SINGLEPLAYER
Same files, but into your game folder instead (the Fabric 1.21.10 profile's mods and config folders).
Close Minecraft first. Also put WitherStormPack.zip in that profile's resourcepacks folder and turn it on.

Server must run Minecraft 1.21.10 with the Fabric loader (0.17 or newer). Players need a 1.21.10 client;
on a server they don't need any mods.

WHAT'S NEW
- Works in singleplayer too (it used to load on servers only).
- Storms nobody is near go to sleep: when no player is within render distance, a storm stops doing
  anything and drops its flying/orbiting blocks, so far-away storms don't lag the game. It wakes up and
  carries on when someone comes back. (config: performance.sleep-when-far, performance.sleep-margin)
- The fate (the scripted kill) is cancelled for good if the target dies first or goes to the End.

WHAT'S IN THIS CONFIG
- The tractor beam can always be escaped (tractor-beam.escapes-until-caught: 0).
- Beam blasts do less to players in full diamond/netherite (beams.player-damage-full-armor: 8 = 4 hearts).
- Up to 5 storms at once (max-storms). 3 is easier on most PCs.
- Music volume: music.volume (or the Jukebox/Note Blocks sound slider).
After changing the config, run  /ws reload  in game or in the console.

RNG WHEEL (ChunkChange mod)
  The wheel hook is built in. When the ChunkChange mod is installed, the wheel's WITHER STORM slot summons this
  Wither Storm near the wheel's target instead of ChunkChange's own. Nothing to set up. Test it:
  /chunkchange run wither_storm
  Works next to the GokuSummon Fabric mod (and its GOKU slot hook).

RESOURCE PACK (models, beams and theme music) - IMPORTANT ON A HOSTED SERVER
By default the mod hosts the pack itself on port 8173. Server hosts usually don't open that port, so do this:
1. Upload WitherStormPack.zip (in this folder) to a site that gives a direct download link
   (for example mc-packs.net).
2. In server.properties set:
     resource-pack=<the direct download link>
     resource-pack-sha1=53d701dc94d9b2611c6c9886c02bc205fff61152
3. In config/WitherStorm/config.yml set:   mode: off      (under resource-pack:)
   so the mod doesn't also try to send its own copy.
   (Or keep the pack in the mod: set mode: url and url: "<the link>" instead of steps 2-3.)
If the pack is missing, the storm shows as plain blocks and there's no music.

COMMANDS (ops / console, e.g. the launcher):  /ws  /witherstorm  /wstorm
  ws summon [player]   ws grow   ws final   ws abduct [player]   ws beam [count]
  ws size <n>   ws kill   ws status   ws music   ws pack   ws reload

TIPS
- server.properties: entity-broadcast-range-percentage=160 so the storm stays visible from far away.
- Lag: lower max-storms, performance.max-flying-blocks and orbit-blocks in the config.
