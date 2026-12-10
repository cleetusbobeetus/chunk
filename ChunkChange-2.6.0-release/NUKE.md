# ChunkChange 2.6.0 — Cinematic Nuke (native Fabric)

NukeStrike 1.2.0 rebuilt as part of ChunkChange. Everything runs on the server; players only need vanilla
Minecraft 1.21.10 (or the normal ChunkChange client for the HUD/RNG overlay).

## Install (server)
1. **Stop the server and make a backup of the world folder** (copy it somewhere safe).
2. In `server/mods/`, delete the old `chunkchange-2.5.0+1.21.10.jar` (only one ChunkChange jar may be in the folder).
3. Copy `chunkchange-2.6.0+1.21.10.jar` into `server/mods/`. Fabric API 0.138.4+1.21.10 must also be there (it already is for 2.5.0).
4. Do **not** put `NukeStrike-1.2.0.jar` (a Paper plugin) into `mods/`. It doesn't work on Fabric and isn't needed.
5. Start the server. It creates `config/chunkchange-effects.json`.
6. Singleplayer / streaming PC client: replace the ChunkChange jar in `.minecraft/mods` the same way.

## Commands
| Command | Who | What |
|---|---|---|
| `/nuke` | op 2 | Nuke the block you're looking at; your camera follows it down |
| `/nuke test [player]` | op 2 | Full cinematic, sounds and blast visuals, **no block changes, no damage, no cooldown** |
| `/nuke <player> [radius] [label]` | op 2 / console | Nuke a player. From the console or the launcher, the target's camera follows (`consoleFollowsTarget`) |
| `/nuke status` | op 2 | Running effects, cooldowns, backups on disk |
| `/nuke cancel` | op 3 | Stop everything now, restore all cameras |
| `/nuke reload` | op 3 | Reload `chunkchange-effects.json` |
| `/nuke undo [strike]` | op 3 | Put back every block the last (or given) strike changed |

The levels come from `global.permissionLevel` / `global.adminPermissionLevel`. Console and command blocks always pass.

**From TikTok gifts:** the launcher runs `nuke <YourMinecraftName> 40 {nickname}` (target = you, label = the viewer).
**LEGENDARY RNG:** the existing NUKE outcome (LEGENDARY, weight 20) now fires the cinematic nuke. Nothing to change.
**Dashboard event "nuke":** `radius` 0 = use `nuke.radius` from the config.

## Config — `config/chunkchange-effects.json`
Bad values are clamped and reported in the log. Main keys:
- `global.maxBlocksPerTick` (6000) and `global.tickBudgetMs` (18): hard limit per tick across all effects.
- `global.maxActiveEffects` (2), `nuke.cooldownSeconds` (30).
- `global.backupBeforeDestroy` (true), `global.keepBackups` (10), `global.maxBackupFolderMb` (512).
- `global.skipUnloadedChunks` (true), `global.respectChunkChangeProtection` (true).
- `global.particleDensity` (1.0; lower it for weak PCs).
- `nuke.radius` (40, max `nuke.maxRadius` 150), `nuke.blocksPerTick` (5000), `nuke.destroyBlocks`, `nuke.preserveBlockEntities` (true), `nuke.damageEntities`, `nuke.maxDamage` (400), `nuke.debrisCount`, `nuke.scorch`, `nuke.fire`, `nuke.lavaCore`, `nuke.cloudDurationTicks`, `nuke.soundVolume`.
- Missile: `missileScale`, `fallHeight` (130), `startSpeed`, `acceleration`, `maxSpeed`.
- `nuke.camera`: `enabled`, `consoleFollowsTarget`, `distance`, `height`, `releaseHeight` (2.8 ≈ 1 block over the head), `allowExit`, `safeRestore`.

## Backups and recovery
- Before each block changes, its original state goes to `config/chunkchange-effects/backups/strike-<id>.ccfx.gz`. The file is flushed every tick, so a crash loses at most one tick.
- `/nuke undo` restores the newest strike; `/nuke undo 12` restores strike #12. An undone file is renamed `.undone`.
- Not covered by undo: fire spreading **outside** the crater, water/lava flowing in later, mobs killed, items in a container that was destroyed (by default containers are never destroyed).
- Camera safety: before the camera is taken over, the player's gamemode, position and flight are saved to `config/chunkchange-effects/camera-state.json`. After quit, crash, death or kick, they're restored on the next join/respawn.
- Missile/debris entities left by a crash are removed automatically when their chunk loads.
- Emergency stop (dashboard) also cancels nukes and restores cameras.

## Camera: what the server can and can't do
The chase view uses vanilla spectator mode locked to an invisible entity, so it works with any vanilla client.
The server **can't** do screen shake, camera roll, FOV zoom or letterbox bars. Those would need a client mod
(the ChunkChange client could get them later). During the fall the player is briefly in spectator, which is how
vanilla camera locking works.

## Build
- Normal (your PC): `BUILD_MOD.bat` / `gradlew build` → `build/libs/chunkchange-2.6.0+1.21.10.jar`. The access widener is applied by Loom automatically.
- Offline (no internet): `tools/offline-build` does the same steps from jars copied out of a Gradle cache (see the header of its `build.gradle`).
