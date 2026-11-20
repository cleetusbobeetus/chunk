# Test results

## Fabric server mods — 2026-11-17

| Check | Result |
|---|---|
| Root `gradlew build` builds ChunkChange, GokuSummon Fabric and WitherStorm Fabric | ✅ successful; all 86 ChunkChange unit tests passed |
| Fabric 1.21.10 dedicated-server startup in an isolated temporary directory | ✅ Loader 0.18.4 loaded ChunkChange 2.5.0, Fabric API 0.138.4, GokuSummon Fabric 1.22.2 and WitherStorm Fabric 1.0.0; server reached `Done` |
| In-game command and visual checks with a connected player | ⏳ not run; the startup smoke check had no player connected |

The GokuSummon and WitherStorm Paper jars in `build/libs` were used as references for the Fabric implementations and bundled assets. The Paper camera cutscenes and every original tuning option have not been ported; see the current command/config behavior in the root README and the mod source under `mods/`.

## v2.3.0 (username alerts) — status
| Check | Result |
|---|---|
| Full mod source (143 classes) compiled against the **real Minecraft 1.21.10 classes** (Mojang-named merged jar from your Loom cache + real Fabric Loader). Only Fabric API was stubbed. | ✅ in the build workspace |
| Pure unit tests (JUnit shim) | ✅ 85/85, including 17 attribution/queue tests and 6 command-format tests |
| Dashboard page: JS syntax check + headless Chrome render of USERNAME ALERTS (settings, template editor, SAMPLE preview animation) | ✅ no page errors |
| **Real Gradle build on your PC** (`SETUP_SERVER.bat`) | ✅ `gradlew build` completed on 2026-11-17; 86/86 tests passed |
| In-game check of the alert overlay | ⏳ not run yet (checklist below) |

Scenarios covered by unit tests (AlertCoreTest, CommandArgsTest):
- one paid event → one alert with the right name;
- simultaneous gifts from different viewers → shown one after another, each with its own name;
- repeated gifts from one viewer → grouped "x N";
- older event never re-credited to a newer donor;
- high-value gift jumps the queue;
- 200 alerts → bounded queue, every name still in the feed, overflow counted;
- failed event shown as failed and not merged into a success;
- missing sender → VIEWER (flagged);
- malicious names (§ codes, control and format characters, very long names, @);
- duplicate msgId ignored;
- TikFinity nickname/diamonds parsed;
- command formats with gift data;
- internal keys can't be injected;
- combo loop regression.

### In-game alert checklist
1. `chunkchange alert test`: 4 SAMPLE cards play in turn, each labelled SAMPLE, with no effects. The feed and "+N MORE INCOMING" appear.
2. `chunkchange run nuke TestViewer gift=Galaxy value=1000`: the red NUCLEAR card "TESTVIEWER JUST NUKED YOU!" shows with "sent Galaxy • 1000 ◆", and the nuke runs.
3. `rng spin TestViewer` while `chunkchange alert test` is playing: the cards move away from the reel; the reel shows TestViewer.
4. Run `chunkchange run heal Alice` 3 times quickly → one card "x3".
5. Run `chunkchange run nuke Bob` inside a protected zone → a grey "BOB'S NUKE COULD NOT RUN" card with a FAILED badge.
6. `chunkchange run apocalypse Carol` → the log shows the combo firing at most once per 60 s (no loop).
7. Disconnect and reconnect within 8 s of an alert → the alert is replayed.
8. Resize the window to a 9:16 shape → cards stay inside it and above the crosshair.


## v2.2.0 (LEGENDARY RNG) — status

| Check | Result |
|---|---|
| **v2.1 real build on your PC** | ✅ Gradle built `chunkchange-2.1.0+1.21.10.jar` against real Minecraft 1.21.10 + Fabric API 0.138.4; **48/48 tests passed in Gradle**; dedicated server started cleanly; 594 votable blocks; dashboard used live (start voting at 4 s, jail, chunk prison, water chunk, clear9, randomize inventory ×2, kill player, two manual swaps), all logged OK, no errors |
| v2.2 compile against **real Minecraft 1.21.10 classes** | ✅ All 92 classes (server + client overlay) compiled against the real Mojang-named Minecraft 1.21.10 jar (client + server) from your project's Loom cache, the real Fabric Loader and Minecraft's libraries. Fabric API classes were stand-ins, but v2.2 uses only Fabric API calls already proven by the v2.1 real build (payload registry, client/server networking, HUD element registry, command registration) |
| Unit tests | ✅ **62/62**, including 12 new RNG tests: the reel always stops on the pre-chosen winner (2,000 spins); weighted pick matches exact probabilities (400k picks, ±0.4%); defaults are exactly 70/30; the effect fires exactly once and at the right tick; previews never fire; stop cancels without firing; queued gifts run one after another; cooldowns; validation; animation lands exactly on the stop cell, never runs backwards and starts fast |
| Dashboard RNG section | ✅ Rendered in headless Chrome: outcome editor with live exact %, settings form, local animated preview (spin and reveal screenshots); no script errors |
| **Real Gradle build of v2.2 + in-game overlay** | ❌ **Not run yet.** Run `SETUP_SERVER.bat` (it rebuilds the mod and runs the tests), then copy the new jar from `CLIENT_MODS` into your client |

### RNG in-game checklist
- [ ] `/rng preview`: overlay appears top-center, reel starts fast and slows, lands on the highlighted cell, reveal with particles, flash, shake and sound, then disappears. Nothing happens to you or the world
- [ ] `/rng preview nuke`: lands on NUKE, still nothing happens
- [ ] `/rng spin TestViewer`: shows "spun by @TestViewer", and the effect shown runs once just after the reveal
- [ ] Spam `rng spin x` 15 times over RCON: 10 queued spins play one after another, 5 refused (dashboard: "refused")
- [ ] `/rng stop` mid-spin: overlay fades out, **no** effect runs
- [ ] Dashboard: change scale, anchor, colours and spin seconds → Save + preview in game → the overlay reflects them
- [ ] Enable the vote panel (`/chunkchange config hudenabled true`), start voting, spin: the RNG overlay never covers the vote panel
- [ ] OBS 9:16 crop: the overlay stays inside the center strip
- [ ] Target dead or in spectator → spin result shows **failed** with the reason in the dashboard and streamer chat (never a different effect)

---

## v2.1.0 details

## What has actually been verified

| Check | Result | Details |
|---|---|---|
| Unit tests (`src/test`) | ✅ **48/48 passed**, 3 repeat runs | Vote rounds at 4/10/20/30 s; 150 back-to-back **4 s rounds**; pause/resume; overlap/duplicate/tie/cancel; config validation; trigger engine with real TikFinity JSON shapes (gift streaks, like milestones, dedupe, cooldowns, `!commands`); chaos meter; roulette weights (40k spins); combos; survival stats; event catalog consistency |
| Load test | ✅ | 8 threads × 25,000 submissions (200,000 events) against the bounded queue while polling: pending never above its cap of 200, every event executed, pending or counted as dropped, about 100–160 ms total |
| Dashboard HTTP server (runtime) | ✅ **27/27 checks** | The real `PrivateDashboard` code running: token required, wrong token 403, token-in-URL POST rejected (CSRF), foreign Origin rejected, foreign Host rejected (DNS rebinding), malformed JSON rejected, start/second-start refused/pause/resume/duration clamp 4–30/run/toggle/feature/config save/emergency stop/resume, SSE live stream |
| Dashboard UI | ✅ | Rendered in headless Chrome at 460 px wide with sample data. No script errors; JavaScript syntax checked with Node |
| Whole mod compiles (server + client, 72 classes) | ⚠️ **partly real** | Compiled with javac 21 against the **real** Brigadier, DataFixerUpper, JOML and SLF4J jars from your Paper 1.21.10 server. Minecraft and Fabric API classes were **hand-written stand-ins**, so this proves the mod's own code is consistent, **not** that every 1.21.10 method name is right |
| Real `gradlew build` against Minecraft 1.21.10 + Fabric | ❌ **not run** | This build machine has no access to Fabric/Mojang servers, and your PC was offline. The 29 MB `paper-1.21.10.jar` (real Mojang-named classes) timed out over the file bridge |
| Server start, in-game events, real TikFinity | ❌ **not run** | Needs the real build first. Use the checklist below |

### API calls most likely to need a one-line fix if the real build complains
These were chosen from 1.21.2–1.21.10 changes, and each has an equivalent if wrong:
`MobEffects.SLOWNESS` (was `MOVEMENT_SLOWDOWN` before 1.21.5), `EntityType.spawn(level, pos, EntitySpawnReason)`, `EntityType.create(level, EntitySpawnReason)`, `Entity.teleportTo(ServerLevel, x, y, z, Set<Relative>, yRot, xRot, boolean)`, `Entity.kill(ServerLevel)`, `Registry.getOptional(ResourceLocation)`, `FallingBlockEntity.fall`, `ServerPlayer.drop(ItemStack, boolean, boolean)`.
If `SETUP_SERVER.bat` fails, send the first `error:` lines.

## In-game checklist (run after `SETUP_SERVER.bat` succeeds)

**Startup and dashboard**
- [ ] Console: `Votable block pool`, `Private streamer dashboard ... 127.0.0.1:8765`, `[ChunkChange] Ready.`
- [ ] `START_CHUNKCHANGE.bat` opens the dashboard at the bottom-left of monitor 2; the header shows `live` and TPS
- [ ] `/chunkchange selftest`: all PASS
- [ ] No vote information visible in Minecraft (in-game panel off by default)

**Voting at the minimum interval**
- [ ] Dashboard slider to 4 s → Start → send `chunkchange vote a dirt`, `chunkchange vote b dirt` via RCON every round for 2 minutes; the chunk swaps every 4 s, TPS stays ≥ 19
- [ ] Pause freezes the countdown; Resume continues; Skip applies now; Cancel clears tallies; Override chunk swaps immediately
- [ ] "Last change" updates after each swap

**Events** (dashboard Events tab, click each): chunk (13), player (17), disasters (7), roulette, apocalypse
- [ ] Each one does what its name says and shows in the live feed
- [ ] Destructive events refused inside a protected zone (`/chunkchange protect add 32`)
- [ ] `chunk_restore` after `lava_chunk` puts the terrain back
- [ ] Two disasters queued: the second waits until the first ends ("Upcoming threats")

**Queue and limits**
- [ ] RCON spam: `chunkchange run lightning x` 500 times quickly; the queue caps out, drops are counted, no lag spike
- [ ] Emergency stop: disasters end, event mobs disappear, queue empties, voting stops; Resume works

**TikFinity**
- [ ] TikFinity action `chunkchange trigger gift {username} 1 Rose` → mapping fires (feed shows it)
- [ ] Optional: enable "Direct TikFinity socket" with TikFinity Desktop running → header shows `connected`

**Restart and recovery**
- [ ] Stop the server during a chunk prison → restart → prison blocks restored
- [ ] Kill the java process (simulated crash) during a jail → restart → console says `Crash recovery: restored N blocks`
- [ ] Dashboard settings and mappings survive a restart; survival stats persist in `config/chunkchange-stats.json`

## Known limitations
- `chunk_restore` is an undo held in memory (lost on restart, capped by `restoreSnapshotChunks`), not worldgen regeneration.
- Teleports to the Nether/End load the destination chunk, as a portal would. Everything else never force-loads chunks.
- The Fabric `nuke` is separate from your Paper NukeStrike plugin, which wasn't available to read. Paper plugins can't run on Fabric.
- Dashboard hotkeys only work while the dashboard window is focused (browser limitation); there are no system-wide hotkeys.
- The direct TikFinity socket uses the same endpoint and payload fields as your v0.5 connector, but hasn't been tested against a live TikFinity session.
