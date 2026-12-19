# Changelog

## Unreleased
- **Busy LIVE fixes (ChunkChange 2.6.33, perf audit 2026-12-19).** (1) Every RCON command gets its own reply: vanilla shared one reply buffer between all RCON connections, so with the launcher's parallel chat votes 13-19% of replies at 50-100 events/s named another viewer or carried another command's error (valid gifts were logged as failed, and a reply with someone else's "No player was found" made the launcher hold and resend a gift). Now 0 wrong replies at up to 1000 events/s. (2) A gift a viewer paid for is never dropped from the event queue for waiting too long or a full queue (it waited out a 2-minute pause or the death screen and vanished; in a gift storm the queue passed 200 and the rest were dropped); it still keeps the 8/s pace. (3) Chat that is not a block is not a vote: "make it rain" voted Brain Coral Block (a word inside another word), "blocks"/"/blocks" voted Note Block, and "/pearl" voted Pearlescent Froglight (chat commands only vote with an exact block name).
- **Black holes in the End and the Nether are removed by /l and /L (WorldRegen 1.1.10).** `blackhole kill` only clears the dimension it runs in, and the fresh round ran it in the Overworld only, so a hole opened while the streamer was in the End (or Nether) stayed in the new world. The fresh round now runs it in every dimension. Tested on a real server: holes in all three dimensions, then `/l`, `/L`, `/l` from the End and `/L` from the Nether: none left (1.1.9 kept every End and Nether hole).
- **Firefly bush is blacklisted (ChunkChange 2.6.32).** A chunk filled with firefly bushes crashed the server and every player. `minecraft:firefly_bush` is now on the default blacklist, can never be typed into a chunk whatever the config says, and is added once to every existing server config (configVersion 5).
- **Black Hole 2.2.0: the new black hole in every game that has one (AnyChunk, Mob Spawn Legends, ANYCHUNK: RANDOM VOTE).** The owner's new build replaces 2.1.2: it tears blocks off the world around the hole within a per-tick time budget, and the pull now beats sneaking at a ledge. The 2.1.2 safety caps are built in (a hole is at most 96 blocks and collapses 15 minutes after it feeds) and the tuned config is unchanged. Tested on a real server with ChunkChange: the wheel hook loads, a saved 2.7-billion-block End hole loads at 96, and a fed hole collapses on time.
- **Black Hole 2.1.2: an old black hole can no longer kill everyone in a whole dimension.** After it fed, a hole kept growing with no limit ("limit": 0), doubling about every 6 minutes. A few hours later it covered its whole dimension, so a player who teleported into the End (where the hole had been spawned earlier) died on arrival, every time. Now a hole is never more than 96 blocks in radius (`maxSize`, used when `limit` is 0), and a hole that has fed or lost its target collapses after 15 minutes (`dormantSeconds`: 900). Holes saved in a world from before are loaded with the same rules, so an affected world fixes itself on the next start. Tested on a real server: a saved End hole 2.7 billion blocks wide loaded at 96 and started its countdown; a fed hole collapsed on time.
- **WorldRegen 1.1.9: the whole End is new after /l and /L, not just the main island.** 1.1.8 rebuilt only the main island (chunks -8..8); outer islands, End cities, ships, exit gateways and anything built or broken out there carried over to the next run. Now every saved outer End chunk (blocks and entities) is deleted from the save as soon as it unloads, so it generates untouched the next time someone goes there: new loot, elytra, shulkers and chorus. Chunks a player is standing in are skipped that run. Tested on a live server: markers on the island, the spawn platform, at 300,300 and at 1100,0 were all gone after /l (2,729 outer chunks deleted in 16 s), the outer islands came back with End cities, and no errors.
- **Blacklisted blocks can never be typed into a chunk (2.6.31).** The owner's 72-block blacklist (air types, lava, cobweb, barrier, portals, powder snow, chorus, TNT, kelp, vines, glow lichen, sculk vein, every fence and fence gate, iron/copper bars, glass panes, lightning rods, walls) is now the default on every server, and older configs get it merged in once (configVersion 4; a streamer's own entries stay). Every wall, bar, pane, fence and lightning rod variant and the hard list are also refused in code, whatever the config says. The check covers chat votes, `/chunkchange manual`, the dashboard swap, `swap_chunk` and the Floor Is Lava block.
- **WorldRegen 1.1.8: every /l run is a clean start, and a hard regen can never half-delete a world.** Tested end to end on AnyChunk and Mob Spawn (12 runs in a row, /l spam, 3 hard regens). A run now also ends Goku (`goku stop`) and every Wither Storm (`witherstorm kill`), not only black holes, before anyone is moved: before, Goku rebuilt next to the player at the new spawn and kept them in his cutscene (spectator) camera, so every gift after the run was skipped and players were flung or fell out of the world. Games now hear about every new run first (Fabric entrypoint `worldregen_fresh_run`, used by ChunkChange 2.6.30 and Mob Spawn 2.0.29): they end their cinematics, disasters and event mobs and forget saved camera views, so a nuke camera that ends after /l can no longer teleport a player back to the old crater in the old game mode (queued gifts stay queued and play in the new run). Each player also gets survival mode (the server default), their own camera, no leftover launch speed, gravity on and no invulnerability. The spawn is picked on solid ground with two free blocks above it, ignoring leaves and plants (no more spawning on a tree top), for /l and for the start spawn. A hard regen moves the old world aside in one rename before anything is deleted: a locked file now keeps the whole world and its seed instead of leaving half of it, and leftovers are cleared at the next start. Removed: the fresh-spawn and pending markers, `/worldregen schedule confirm` and `/worldregen cancel` (every start is a new seed anyway), and unused copy/scan code. `restart hard` after a `restart keep` now really gives a new seed. Fixed: `/worldregen restart hard` and `restart keep` could kick everyone and then never stop the server (the kick loop threw ConcurrentModificationException), so no new world came and the launcher never restarted it.
- **WorldRegen 1.1.7: instant new world again, now with a brand-new End.** `/l`, `/L`, the new-world gift and the End exit portal start the next round instantly with no server restart (1.1.6 had turned them into a full restart, which also broke the exit portal). Each round regenerates the End island, builds new pillar heights and cages, starts a new dragon fight (no lit exit portal or egg) and removes all black holes. The exit portal still starts the next run instead of the credits.
- **Removed Disaster Roulette** entirely: the `roulette` event, its feature switch, weights, auto-spin timer, alert card, the Galaxy gift mapping and the RNG "RANDOM DISASTER" outcome.
- **Removed the chaos meter** entirely: the meter, its feature switch, all `chaos*` settings, per-mapping `chaos` points, the `chunkchange chaos add|reset` command, the dashboard meter, reset button and warning, and the `chaosMeterAlerts` alert option. Nothing fires in its place.

## 2.3.0+1.21.10 — Universal paid-gift username alerts
- **Every paid action credits the real viewer on screen.** A holographic card shows the username, the action ("NOAH JUST NUKED YOU!"), an item icon, an event-specific animation and, optionally, the gift ("sent Galaxy x5 • 5000 ◆"). It is drawn as a HUD element after the RNG reel; it moves away from the reel, the vote panel and the crosshair, and it fits the 9:16 crop.
- **Central attribution system**: each real TikTok event is recorded once (id, username, nickname, gift, count, diamond value, message id) in a bounded ledger and an append-only log. The id travels with the event through the queue, sequences, apocalypse steps, roulette, combos and RNG effects, so a newer donor is never credited for an older event. Future events are covered automatically (fallback template).
- **Never invented**: the username only comes from the event. A real event with no sender shows **VIEWER** and logs a warning. Input is sanitised: Unicode normalised; § colour codes, control, format and private-use characters removed; length limited; leading @ stripped. Internal keys can't be injected through commands.
- **Event animations**: Nuke (red nuclear), God Kit (gold legendary), Clear Inventory (glitch), Remove/Clear Chunk (crack and collapse), Lava Chunk (fire), Teleport to End (purple portal), Wardens (dark-blue sonic). Every other event has its own template, and anything new uses the default.
- **Queue**: alerts play one after another (2 on screen by default). Same sender + same action within 4 s → one card with "x3". Priority ordering, with high-value gifts first. "+N MORE INCOMING" counter. Display time shortens automatically when busy. Bounded waiting list: overflow goes to the compact feed and the log, never silently dropped. Failed actions show as failed. Alerts from the last 8 s are replayed to a client that reconnects; alerts are cleared on disconnect.
- **Gift commands**: `chunkchange run <event> {username} [gift= count= value=]`, `rng spin {username} [gift= value=]`, `chunkchange trigger gift {username} {count} {giftname} [value=]`. A missing sender is no longer silently renamed to "viewer".
- **Dashboard → USERNAME ALERTS**:
  - who gets alerts (paid on by default; free events off by default) and every look, timing and queue setting;
  - one sound per animation style, and a per-event message/style/colour/icon/priority editor;
  - an animated preview that uses clearly labelled **SAMPLE** names only, plus "Test in game (SAMPLE)" and "Clear screen";
  - a recent-alerts list with ok/failed status.
  The RNG preview also now says "SAMPLE_VIEWER (sample)".
- **Commands**: `/chunkchange alert test [n] | clear | on | off | reload`.
- **Fixed: infinite combo loop.** The apocalypse sequence completed the "Doomsday" combo, which started another apocalypse, endlessly. Events from sequences and combos no longer count toward combos, each combo now has a cooldown (60 s default), and combo results inherit the original viewer instead of being credited to "combo".

## 2.2.0+1.21.10 — LEGENDARY RNG on-screen overlay
- **LEGENDARY RNG**: animated slot-machine reel drawn as a HUD overlay in the Minecraft client (Fabric `HudElementRegistry`, real 1.21.10 `GuiGraphics`). No world build, no teleport, no input or camera changes.
  - The server picks the outcome **before** the animation (weighted, `SecureRandom`) and sends the whole reel; clients only animate it, so the reel always stops on the real result.
  - The effect fires **exactly once**, `fireDelaySeconds` into the reveal. It goes through a priority path that cooldowns, rate limits and expiry can't drop. If it still can't run (e.g. no living target), the failure is shown in the dashboard, the feed and streamer chat. It's never swapped for another result.
  - Bounded spin queue (consecutive gifts each get their own spin, one after another), global and per-viewer cooldowns, its own on/off switch and emergency stop. The main emergency stop also stops RNG.
  - Preview mode (`/rng preview [outcome]`, dashboard Preview) animates without running anything.
  - 22 default outcomes, 70% chaos / 30% helpful, with item icons; red = danger, green = helpful, gold = rare.
  - Visuals: fast start then smooth stop (4 selectable curves), center indicator, viewer name, chance %, reveal pulse, particles, flash, screen shake, tick/start/reveal sounds (vanilla sound ids, configurable). Position, scale, opacity, speed, cell count and size, and colours are all adjustable. It stays inside the TikTok 9:16 crop and moves away from the vote panel.
- **New helpful events**: `heal`, `give_item` (any item), `effect` (any potion effect), `invincibility`, `regeneration`, `protection`, `diamond_gear`, `clear_mobs`; plus `rng_spin` so any TikTok trigger mapping can start a spin.
- **Commands**: `/rng spin [viewer]`, `/rng preview [outcome]`, `/rng stop`, `/rng list` (exact %), `/rng enable|disable|reload`.
- **Dashboard**: LEGENDARY RNG card with live status and history (ok/failed with reason), Spin/Preview/Stop, outcome editor with **exact live probabilities** and the chaos/helpful split, add/remove outcomes, every look/timing/sound setting, and a local animated preview.
- **Vote HUD**: block icons for the leader and the top 5, share bars, countdown bar. It reports its position so the RNG overlay never overlaps it. Still off by default (`/chunkchange config hudenabled true`).

## 2.1.0+1.21.10 — Interactive game expansion
- **39 events**: 13 chunk events (clear, 3×3 clear, lava, water, TNT, cobweb, bedrock, random block, swap, shuffle, restore/undo, temporary prison, jail), 17 player events (inventory clear/kit/shuffle/drops, launch, lightning, blindness/slowness/levitation, Nether/End/random safe teleport, kill, hostile mobs, wardens, withers), 7 multi-tick disasters (meteor shower, creeper avalanche, mob tornado, gravity chaos, TNT rain, anvil rain, Fabric-side nuke), plus roulette and the apocalypse sequence.
- **TikTok triggers**: configurable gift / gift streak / like milestone / follow / share / chat / !command / join / subscribe mappings (no hard-coded gifts or prices); `chunkchange trigger` for RCON; optional direct event socket (removed in 2.6.18).
- **Chaos meter, weighted disaster roulette (manual or automatic), event combos, timed sequences, survival tracking** (deaths, streaks, survived disasters, challenges). Each has its own on/off switch.
- **Performance**: thread-safe bounded inbox → bounded pending queue; global events-per-second and per-tick limits; per-event cooldowns; at most one disaster at a time (configurable); disasters spread their spawns over ticks; all world edits on the server thread inside the existing per-tick budget; tracked event entities with lifetime and cap; crash-recovery journal for jails and prisons; no unexpected chunk generation.
- **Private dashboard v2**: dark UI, live push updates (Server-Sent Events), countdown, leading block, tallies, Start/Stop/Pause/Resume/Skip/Cancel, 4–30 s slider, manual block override, last chunk change, active disaster with progress, chaos meter, upcoming threats, live feed, gift and queue status, TPS/MSPT, per-event toggles, feature switches, trigger-mapping editor with a test simulator, JSON settings editor, configurable hotkeys, one-click emergency stop. Token-protected POST API with Host/Origin checks.
- **Voting**: default round is now **15 s**; pause/resume added. The **in-game vote HUD is off by default**.
- **Windows**: `START_CHUNKCHANGE.bat` (one click) and `OPEN_DASHBOARD.ps1` (bottom-left of the secondary monitor as an app window).

## 2.0.0+1.21.10 — Port from 26.2 to Minecraft Java 1.21.10

### Migration (build and API)
- **Target**: Minecraft 1.21.10, Java 21 (`options.release = 21`), `fabric.mod.json` now requires exactly `minecraft 1.21.10` and `java >=21`. Requiring an exact version is deliberate: 1.21.11 renamed core classes and would crash this jar.
- **Loom**: `net.fabricmc.fabric-loom` (non-remapping, for unobfuscated 26.x) → `net.fabricmc.fabric-loom-remap` 1.15-SNAPSHOT, because 1.21.10 is still obfuscated. Added `mappings loom.officialMojangMappings()` so the source keeps the same Mojang names the 26.2 code used.
- **Dependencies**: `implementation` → `modImplementation` (remapped). Fabric API `0.161.0+26.2` → `0.138.4+1.21.10`. Loader 0.18.4.
- **Renamed APIs fixed in source**:
  - `net.minecraft.resources.Identifier` → `ResourceLocation` (Mojang renamed it to Identifier in 1.21.11; 1.21.10 still uses ResourceLocation)
  - `GuiGraphicsExtractor` / `g.text(...)` → `GuiGraphics` / `g.drawString(...)` (HUD)
  - `PayloadTypeRegistry.clientboundPlay()` → `PayloadTypeRegistry.playS2C()`
  - `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)` → `source.hasPermission(2)` (1.21.10 uses integer permission levels)
  - `ServerGamePacketListenerImpl.teleport(...)` → `Entity.teleportTo(x, y, z)` (stable across versions)
- No mixins, access wideners or custom registries were involved, so there was nothing to remap there.
- **Gradle tests**: JUnit 5 unit tests now run as part of `gradlew build`.
- **Setup**: new `SETUP_SERVER.ps1` finds a real JDK (or downloads a portable Temurin 21), fixing the 26.2 kit's "full JDK 25 may be required" failure. It no longer hard-codes the Lunar Client JRE path.

### Streamer privacy (new)
- The vote panel is **streamer-only by default** (`panelMode: STREAMER_ONLY`). Non-streamers receive no vote data at all.
- Panel position is configurable with 6 anchors plus offsets. The default is the left side, vertically centred, so it stays clear of the chat box and hotbar.
- Local hide/show without affecting voting: `/ccpanel hide|show|toggle` (client-side), F1 also hides it.
- **Private dashboard**: a token-protected web page on 127.0.0.1 with the live tally and Start/Stop/Skip/Cancel/Reset buttons, for a monitor OBS doesn't capture.
- Public winner announcement is now opt-in (`announceWinner`, default off). TTS is unchanged and can be turned off per PC with `/cctts off`.
- Vanilla clients can join: packets are only sent to clients that have the mod (`ServerPlayNetworking.canSend`).

### Voting
- Round logic moved into a tested state machine (`VoteRound`). It guarantees no overlapping rounds (`start` is refused while running), one vote per viewer per round (case-insensitive), deterministic ties (first-voted option wins), and a timer that always resolves.
- Vote duration is **4–30 s**, validated in both config and command (was 1–3600). Default is 10 s; existing configs with 5 s keep working.
- New commands: `skip` (apply now), `cancel` (discard votes, restart timer), `status`, `votew` (weighted gift votes, capped by `maxVoteWeight`).
- Optional break between rounds (`intermissionSeconds`, 0–30, default 0 = original behaviour).
- If the winner can't be applied (target offline, dead or spectating, protected chunk, full queue), the round result is logged and skipped instead of failing.

### Safety and performance
- Chunk job queue is capped (`maxQueuedJobs`). Requests are refused when it's full instead of growing without limit. A newer request for the same chunk replaces the pending one.
- Per-tick block budget is configurable (`jobBudgetMs`, default 10 ms; was a fixed 20 ms).
- Chunk jobs never force-load or generate chunks. A job for an unloaded chunk is cancelled.
- Every player standing in a chunk being swapped keeps their feet and head space (before, only the target's position at queue time was kept).
- Dimension allow-list, world-border check, and protected zones (`/chunkchange protect add <radius>`).
- `manual` refuses air (use `clear9`), so a typo can't wipe a chunk down through bedrock.
- Jail never overwrites block entities (chest contents can't be restored), is capped at `maxJailSeconds`, nobody can break a cage, and the cage is removed immediately if the jailed player dies. The target is dismounted before being caged.
- Per-event cooldowns and on/off switches (`event`, `cooldown` commands).
- `reset` emergency command: stops voting, cancels all chunk jobs, frees all jails.
- Every tick subsystem is isolated. An exception is logged and that job or round is dropped instead of crashing the server.
- All state is fully reset on server start and stop, so no stale timers or jobs carry across singleplayer world switches.
- Config is validated and auto-repaired on load. Saves are atomic, and an invalid file is backed up as `.broken`.

### Permissions and logging
- Gameplay commands need level 2. Config, reset, streamer, protect, event, cooldown, reload and blacklist clear need level 3. RCON (the launcher) is level 4.
- Command feedback is never broadcast to other ops' chat.
- Start/stop/skip/cancel/reset, round results, manual swaps, clear9, jails, config changes and errors are written to the server log with who triggered them.
- TikTok names used in jail messages are sanitised (control and formatting characters stripped, 32 characters max).

### Unchanged
- Fuzzy block matcher (aliases, typo tolerance, noise filter) and the votable block pool rules.
- Chunk swap behaviour: the whole column is replaced, end portals are kept, lava and cobwebs are kept for swaps, iron cage jail, clear9 keeps the bedrock floor outside the End.
- TTS via the OS voice (sanitised, max 3 queued).
- All original commands and config keys.
