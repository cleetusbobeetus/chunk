# TikFinity / TikTok LIVE setup

There are three ways to drive ChunkChange. Use **one** per TikTok event, so gifts don't fire twice.

| Method | How | When to use |
|---|---|---|
| **A. TikFinity actions → RCON** (recommended, tested path) | In TikFinity, make an action that sends a Minecraft command over RCON `127.0.0.1:25577` (password in `server/server.properties`) | You already map gifts in TikFinity |
| **B. Trigger mappings in ChunkChange** | TikFinity sends `chunkchange trigger ...`, and ChunkChange decides which event runs (dashboard → Settings → TikTok trigger mappings) | You want to change mappings live from the dashboard |
| **C. Direct TikFinity socket** (optional) | Dashboard → Settings → "Direct TikFinity socket". The mod connects to TikFinity Desktop's local WebSocket `ws://127.0.0.1:21213/`, the same one your Legendary Ups v0.5 app uses | No RCON. **Not yet verified against a live TikFinity session.** |

Commands go in TikFinity **without** the `/`. `{username}` and `{comment}` are TikFinity placeholders.

## Most useful commands

| Purpose | Command |
|---|---|
| Chat vote for the chunk | `chunkchange vote {username} {comment}` |
| Run any event | `chunkchange run <event> {username}`, e.g. `chunkchange run meteor_shower {username}` |
| Run with parameters | `chunkchange run lava_chunk {username} below=10` · `chunkchange run spawn_hostiles {username} count=8` · `chunkchange run blindness {username} who=all seconds=5` |
| Feed a gift into the mappings (method B) | `chunkchange trigger gift {username} 1 Rose` (count, then gift name) |
| Feed a like / follow / share | `chunkchange trigger like {username} 15` · `chunkchange trigger follow {username} 1` · `chunkchange trigger share {username} 1` |
| Feed a chat message / !command | `chunkchange trigger chat {username} 1 {comment}` |
| Add chaos points | `chunkchange chaos add 10` |
| **LEGENDARY RNG spin** | `rng spin {username}` (each gift in a combo = one queued spin, up to the queue size) |
| RNG preview / stop | `rng preview` · `rng preview nuke` · `rng stop` |
| Emergency stop / resume | `chunkchange stopall` · `chunkchange resumeevents` |

## Username alerts (v2.3): who paid shows up on screen

Every paid action shows the viewer's **real TikTok username** on screen: name, action, icon, animation and optionally the gift. The name comes **only** from the TikTok event, through TikFinity's `{username}` or the gift data on the direct socket. ChunkChange never invents one. If a real event arrives with no sender, it shows **VIEWER** and logs a warning.

**Always put `{username}` right after the event id**, so the right person is credited:

| What | TikFinity command |
|---|---|
| Any event, credited | `chunkchange run nuke {username}` |
| With gift info (shown as "sent Galaxy x5") | `chunkchange run nuke {username} gift=Galaxy count=5 value=1000` |
| Effect parameters still work | `chunkchange run spawn_wardens {username} count=3 gift=Rose` |
| RNG spin (name shown on the reel the whole spin) | `rng spin {username}` · `rng spin {username} gift=Galaxy value=1000` |
| Through the trigger mappings | `chunkchange trigger gift {username} {repeatcount} {giftname}`, plus optional `value=<diamonds>` |

- Use `_` for spaces in gift names: `gift=Rose_Bud` shows "Rose Bud".
- `value=` is the gift's diamond value. Gifts at or above **High-value gift** (default 100 ◆) jump the alert queue.
- `count` is both the effect amount and the gift count. To set them separately, use `giftcount=`.
- The direct TikFinity socket (method C) fills in the username, nickname, gift, count, diamonds and message id automatically.
- A command typed by you in game or in the console **without** a username runs the event without an alert. A command that arrives over RCON without a username is treated as a real event with missing sender data, so it shows **VIEWER**.

Test without TikTok: `chunkchange alert test` shows 4 **SAMPLE** alerts (SAMPLE_NOAH, …) that run no effects. `chunkchange alert clear` empties the screen; `chunkchange alert on|off|reload` control the feature.

## Event ids (`chunkchange run <id>`)

**Chunk** (the target's chunk; respects protected zones):
`clear_chunk`, `clear9`, `lava_chunk` (whole chunk by default: below=-1, above=-1 → every solid block in the column), `water_chunk` (below=6), `tnt_chunk` (below=2, ignite=false), `cobweb_chunk` (whole chunk by default: below=-1, above=-1, density=1 → every air block in the column becomes cobweb), `bedrock_chunk` (below=4), `random_chunk`, `swap_chunk` (block=minecraft:...), `chunk_shuffle` (below=8, above=8), `chunk_restore`, `chunk_prison` (seconds=20, height=6), `jail`

**Player** (`who=target|all|random|<name>`):
`clear_inventory`, `god_kit`, `randomize_inventory`, `drop_held`, `drop_inventory`, `launch` (power=2.5), `lightning` (count=1), `blindness`, `slowness`, `levitation` (seconds, level), `tp_nether`, `tp_end`, `tp_random` (radius=48), `kill_player`, `spawn_hostiles` (count=5), `spawn_wardens` (count=1), `spawn_withers` (count=1)

**Disasters** (one at a time by default; extra ones wait in the queue):
`meteor_shower`, `creeper_avalanche`, `mob_tornado`, `gravity_chaos`, `tnt_rain`, `anvil_rain` (seconds, count, radius), `nuke` (countdown=5, power=6, rings=4, spacing=8)

**Helpful**: `heal`, `give_item` (item=minecraft:totem_of_undying count=1), `effect` (effect=minecraft:speed seconds=20 level=1), `invincibility` (seconds=20), `regeneration`, `protection`, `diamond_gear`, `clear_mobs` (radius=48)

**Specials**: `rng_spin` (map any gift to an RNG spin), `roulette` (weighted random disaster), `apocalypse` (runs the timed "apocalypse" sequence: blindness → lightning → meteors → mobs → creepers → TNT rain → nuke)

What some events do:
- `chunk_restore` puts back what the chunk looked like before ChunkChange first edited it. It's an undo held in memory (`restoreSnapshotChunks`), not real world regeneration.
- `nuke` is a Fabric-side equivalent. Your Paper **NukeStrike** plugin can't run on Fabric and wasn't changed.

## Trigger mapping fields (dashboard or `config/chunkchange-events.json`)

| Field | Meaning |
|---|---|
| `type` | `gift`, `gift_streak`, `like`, `follow`, `share`, `chat`, `command`, `join`, `subscribe` |
| `match` | Gift name **or gift id**, chat keyword (contained), or command name (viewer types `!lava`). Empty or `*` = any |
| `event` + `params` | Event id and its parameters |
| `repeat`, `maxRepeat` | Gift combo of 5 Roses fires 5 times (capped) |
| `minCount` | `gift_streak`: streak must be at least this big |
| `everyN` | `like`: fire every N likes (crossing several milestones at once fires several times, max 20) |
| `cooldownSeconds`, `chaos` | Per-mapping cooldown; extra chaos points |

Gift streaks are counted once, when the streak **ends** (TikFinity's `repeatEnd`). Duplicate messages are ignored. These rules match your v0.5 connector.

## Admin commands (level 3)
`reset`, `events reload`, `events enable <event> <true|false>`, `config ...`, `streamer ...`, `protect ...`, `cooldown ...`, `blacklist clear`, `reload`, `dashboard`, `selftest`. Voting: `start`, `stop`, `pause`, `resume`, `skip`, `cancel`, `status`. Queue: `queue pause|resume`.
