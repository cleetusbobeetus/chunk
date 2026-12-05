# Legendary Ups — ChunkChange for Minecraft Java 1.21.10 (Fabric)

TikTok LIVE interactive Minecraft: chat votes on chunk swaps, and gifts, likes, follows, shares and chat commands trigger 48 events (chunk events, player events, helpful RNG rewards, large disasters and meta events), a chaos meter, disaster roulette, combos and survival tracking. Everything is controlled from a **private streamer dashboard** that stays off your stream.

**New in 2.2: LEGENDARY RNG.** An animated slot-machine reel appears on screen when a gift triggers it (`rng spin {username}`) and lands on a weighted random outcome (default 70% chaos / 30% helpful). The outcome runs exactly once after the reveal. The overlay is HUD-only: no teleport, no world build, no frozen controls. Outcomes, chances, look, timing and sounds are all set in the dashboard. **The overlay is drawn by the client mod, so put the new jar from `CLIENT_MODS` in your Minecraft client too.**

This is a port of the 26.2 project to **Minecraft 1.21.10**. The original 26.2 kit is untouched.

| | |
|---|---|
| Minecraft | 1.21.10 (Java Edition) |
| Fabric Loader | 0.18.4 (any ≥ 0.17.0 works) |
| Fabric API | 0.138.4+1.21.10 |
| Java | 21 to compile and run (newer JDKs also work) |
| Gradle / Loom | Gradle 9.8.2 wrapper, `net.fabricmc.fabric-loom-remap` 1.15-SNAPSHOT, official Mojang mappings |

**New in 2.3:** every paying viewer's real TikTok username appears on screen with an animated alert for what they did (`chunkchange run nuke {username}`, `rng spin {username}`). See [docs/TIKFINITY_COMMANDS.md](docs/TIKFINITY_COMMANDS.md#username-alerts-v23-who-paid-shows-up-on-screen).

## Quick start (Windows)

1. Double-click **`SETUP_SERVER.bat`**. It needs internet access and will:
   - find a Java 21+ **JDK** (or download a portable Temurin 21 JDK into `tools\`). This fixes the old "full JDK 25 may be required" failure.
   - build the mod and run the unit tests (`gradlew.bat clean build --no-daemon`)
   - install a Fabric 1.21.10 server into `server\` with Fabric API
   - put ChunkChange, GokuSummon Fabric and WitherStorm Fabric into `server\mods` and `CLIENT_MODS\` (old versions of those mods are replaced)
   - set game port **25567** and RCON **25577** (with a random password) so it can run next to your Paper servers
2. Read the Minecraft EULA (https://aka.ms/MinecraftEULA) and set `eula=true` in `server\eula.txt` only if you agree.
3. Run `server\START_SERVER.bat`. In the console: `whitelist add YOURNAME` and `op YOURNAME`.
4. In your **1.21.10 Fabric client**, copy all four jars from `CLIENT_MODS\` into the `mods` folder. Connect to `localhost:25567`.
5. Next time, just double-click **`START_CHUNKCHANGE.bat`**: it starts the server and opens the private dashboard at the bottom-left of your second monitor (`OPEN_DASHBOARD.ps1` sets the position and size).
6. In game: `/chunkchange selftest` (every line should say PASS). Then press **Start** on the dashboard.

Only rebuilding? Run `BUILD_MOD.bat` (needs `JAVA_HOME` pointing at a JDK 21+).

Viewers and other players **do not need the mods to join**. They can use a vanilla 1.21.10 client. Install the jars from `CLIENT_MODS\` on clients that need the Goku custom model and bundled mod assets.

## Fabric server mods

- `/goku summon <player> [viewer]`, `/goku mui <player>`, `/goku juggle`, `/goku arena`, `/goku stop`, `/goku reload`
- `/witherstorm summon [player] [viewer]`, `grow`, `final`, `abduct [player]`, `beam [count]`, `size <multiplier>`, `kill [newest|oldest]`, `damage`, `heal`, `status`, `music`, `pack`, `reload`
- Fabric configs are created in `server\config\gokusummon.properties` and `server\config\witherstorm.properties` on first start.
- The original Goku and Wither Storm pack assets are bundled into their Fabric jars. Both replacements run on Minecraft 1.21.10 with Fabric API.

## Streamer privacy: how the panel works

**The default is private.** Voting details are **not drawn in Minecraft** unless you turn the in-game panel on (`/chunkchange config hudenabled true`). Use the dashboard instead. If you do enable the in-game panel, it (leading block, tallies, timer) is sent **only to streamers**: either players listed with `/chunkchange streamer add <name>`, or every operator if that list is empty. Everyone else gets no vote data at all, not just a hidden panel.

**Important:** if OBS captures your Minecraft window or your whole screen, **anything drawn in your game, including the private panel, is on stream.** A HUD can't hide from screen capture. Pick one of these setups:

| Goal | Setup |
|---|---|
| Viewers never see the vote tally (recommended) | `/ccpanel hide` on your PC, and use the **private dashboard** in a browser on a monitor OBS does not capture |
| You see it in game and don't mind viewers seeing it | Keep the panel on (left side, centred by default) |
| Quick hide while live | Press **F1** (hides all GUI), or `/ccpanel hide` / `/ccpanel show` |
| Turn the in-game panel off for everyone | `/chunkchange config panelmode off` (the dashboard still works) |

Voting keeps running when the panel is hidden. Hiding only affects drawing.

`/ccpanel` and `/cctts` are **client-side** commands. They never reach the server or chat history. Opening the chat box to type them is still visible on capture for a moment, though, so run them before going live or from a scene where the game is covered.

### Private dashboard (separate window)

When the server starts, the console prints a line like this:

```
[ChunkChange] Private streamer dashboard (open on THIS PC only): http://127.0.0.1:8765/?t=<token>
```

The same URL is saved in `server\config\chunkchange-dashboard-url.txt`. Open it in a browser on the PC running the server, on a monitor or window OBS doesn't capture. It shows the live timer, leading block and top votes, plus Start / Stop / Skip / Cancel / Emergency reset buttons.

- It only listens on `127.0.0.1`, so other computers can't reach it.
- It needs the secret token. Don't show the URL on stream. `/chunkchange dashboard` deliberately does **not** print the URL in chat.
- Disable it with `"dashboardEnabled": false` in the config.

## Documentation

- `docs/CONFIG.md`: every config key, its range and default
- `docs/TIKFINITY_COMMANDS.md`: exact TikFinity actions and all commands
- `docs/TEST_PLAN_AND_RESULTS.md`: what was tested, how, and what still needs in-game testing
- `CHANGELOG.md`: what changed from 26.2
