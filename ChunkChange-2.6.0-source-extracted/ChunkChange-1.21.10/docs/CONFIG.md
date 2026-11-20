# Configuration reference: `server/config/chunkchange.json`

The file is created on first start. Every value is **validated on load and on every change**. Anything out of range is clamped, and the correction is logged as `config corrected: ...`. If the file is not valid JSON, it's saved as `chunkchange.json.broken` and defaults are used, so the server still starts.

Change values in game with `/chunkchange config ...` (saved immediately), or edit the file and run `/chunkchange reload`.

A 26.2 config file loads fine. Old keys keep working. Note that `hudX`/`hudY` are now offsets from `panelAnchor`.

## Voting

| Key | Default | Range | Command | Meaning |
|---|---|---|---|---|
| `voteDuration` | 10 | 4–30 | `config voteduration <s>` | Seconds per voting round. Applies from the next round. |
| `intermissionSeconds` | 0 | 0–30 | `config intermission <s>` | Break between rounds. 0 = next round starts immediately (original behaviour). |
| `maxVoteWeight` | 10 | 1–1000 | `config maxvoteweight <n>` | Cap for weighted (gift) votes from `votew`. |
| `target` | `""` | name | `config target <name>` / `none` | Whose chunk changes. Empty = first online player. |

## Jail

| Key | Default | Range | Command | Meaning |
|---|---|---|---|---|
| `jailDuration` | 10 | 1–`maxJailSeconds` | `config jailduration <s>` | Seconds added per jail command. |
| `maxJailSeconds` | 120 | 10–600 | `config maxjail <s>` | Total jail time can never go above this, however many gifts arrive. |
| `jailPopupEnabled` | true | | `config jailpopup <bool>` | "JAILED BY x" popup on the jailed player's screen. |

## Streamer panel

| Key | Default | Values | Command | Meaning |
|---|---|---|---|---|
| `hudEnabled` | true | | `config hudenabled <bool>` | Master switch for the in-game vote panel. |
| `panelMode` | `STREAMER_ONLY` | `STREAMER_ONLY`, `EVERYONE`, `OFF` | `config panelmode <mode>` | Who receives vote data. |
| `streamers` | `[]` | names | `streamer add/remove/list` | Who counts as a streamer. Empty = every operator (permission level 2+). |
| `panelAnchor` | `LEFT_CENTER` | `TOP_LEFT`, `LEFT_CENTER`, `BOTTOM_LEFT`, `TOP_RIGHT`, `RIGHT_CENTER`, `BOTTOM_RIGHT` | `config panelanchor <a>` | Screen position. `BOTTOM_LEFT` overlaps the chat box. |
| `hudX`, `hudY` | 6, 0 | −4000…4000 | `config hudx/hudy <n>` | Offset from the anchor edge (GUI pixels). |
| `hudScale` | 1.0 | 0.25–8 | `config hudscale <f>` | Panel size. |
| `jailHudX`, `jailHudY` | 0, 0 | −4000…4000 | `config jailhudx/jailhudy` | Jail popup offset from screen centre. |

Per-PC client settings live in `config/chunkchange-client.json` (`panelShown`, `ttsEnabled`) and are changed with `/ccpanel show|hide|toggle` and `/cctts on|off`.

## Announcements

| Key | Default | Command | Meaning |
|---|---|---|---|
| `ttsEnabled` | true | `config ttsenabled <bool>` | Clients with the mod speak the winning block name (Windows voice). |
| `announceWinner` | **false** | `config announcewinner <bool>` | Public action-bar message "Chunk -> X" for everyone. Off by default for privacy. |

## Events and cooldowns

```json
"events":    { "vote": true, "manual": true, "jail": true, "clear9": true },
"cooldowns": { "manual": 3, "jail": 5, "clear9": 30 }
```

- `/chunkchange event <vote|manual|jail|clear9> <true|false>` turns an event on or off. A disabled event is refused with a message.
- `/chunkchange cooldown <event> <seconds>` (0–3600). Cooldowns are **global per event**: if two gifts trigger `clear9` within 30 s, the second is refused, not queued.
- Votes have no cooldown. Each viewer gets one vote per round.

## Performance and world protection

| Key | Default | Range | Meaning |
|---|---|---|---|
| `maxQueuedJobs` | 18 | 1–81 | Max pending chunk jobs. One swap = 1 job, `clear9` = up to 9. Requests are **refused** when full, never queued forever. |
| `jobBudgetMs` | 10 | 1–40 | Milliseconds of block editing per server tick (a tick is 50 ms). Lower = smoother TPS but slower swaps. Original was 20. |
| `allowedDimensions` | overworld, nether, end | ids | Chunk swaps, clear9 and jail only run in these dimensions. |
| `protectedZones` | `[]` | `"dim,x,z,radius"` | Chunks touching this circle are never edited. Add one where you stand with `/chunkchange protect add <radius>`. |

Always protected, with no setting needed: end portal frames and end portals, everything outside the world border, block entities (chests, signs, spawners...) under a jail cage, every player's feet and head block in a chunk being swapped, jail cages during swaps, and unloaded chunks (a job for a chunk that unloaded is cancelled, never force-loaded).

## Private dashboard

| Key | Default | Meaning |
|---|---|---|
| `dashboardEnabled` | true | Serve the private web dashboard on 127.0.0.1. |
| `dashboardPort` | 8765 | Port (1024–65535). |
| `dashboardToken` | random | Secret in the URL. To change it, delete the value and run `/chunkchange reload` (a new one is generated). Changing `dashboardPort` needs a server restart. |

## Blacklist

`blacklist` is a list of block ids that can never win a vote, e.g. `"minecraft:tnt"`. Ids are lower-cased and missing `minecraft:` prefixes are added automatically. The vote pool already excludes liquids (except water), falling blocks, beds, doors, block entities, portals, bedrock and anything that pops or chain-reacts.

## Interactive events: `server/config/chunkchange-events.json`

Edited from the dashboard (Settings → mappings / Advanced JSON), or edit the file and run `/chunkchange events reload`. Everything is validated, and invalid entries are dropped with a log line.

| Key | Default | Meaning |
|---|---|---|
| `triggersEnabled`, `chaosEnabled`, `rouletteEnabled`, `combosEnabled`, `survivalTracking`, `publicDisasterWarnings` | true | Feature switches |
| `enabled` | all true | Per-event on/off |
| `params` | `{}` | Per-event parameter overrides, e.g. `"lava_chunk": {"below": "10"}` |
| `cooldownSeconds` | `{}` | Per-event minimum gap; extra requests during the cooldown are dropped |
| `mappings` | Rose→hostiles, Finger Heart→lightning, Galaxy→roulette, 500 likes→launch, follow→blindness, share→levitation | TikTok triggers (see TIKFINITY_COMMANDS.md) |
| `inboxCapacity` / `pendingCapacity` | 2000 / 200 | Queue bounds |
| `maxEventsPerTick` / `maxEventsPerSecond` | 4 / 8 | Rate limits |
| `maxWaitSeconds` | 120 | Waiting events older than this are dropped |
| `maxConcurrentDisasters` | 1 | Prevents overlapping disasters |
| `maxTempEntities` / `tempEntityLifetimeSeconds` | 150 / 120 | Event mobs and projectiles are removed when old or over the cap |
| `maxWithers` / `maxWardens` | 2 / 3 | Boss caps |
| `restoreSnapshotChunks` | 18 | Chunks remembered for `chunk_restore` (up to about 0.8 MB each) |
| `chaosMax`, `chaosDecayPerSecond`, `chaosCooldownSeconds`, `chaosEvent`, `chaosPerTrigger` | 100, 0.5, 30, roulette, gift 4 / like 0.02 / follow 2 / share 3 / chat 0.1 / sub 10 | Chaos meter |
| `roulette` | weights per disaster | Disaster roulette |
| `autoRouletteSeconds` | 0 (off) | Spin automatically every N seconds |
| `combos` | Storm Front, Creeper Party, Doomsday | "A then B within N s ⇒ C" |
| `sequences` | `apocalypse` | Timed steps `{event, delaySeconds, params}` |
| `tikfinityEnabled`, `tikfinityUrl` | false, `ws://127.0.0.1:21213/` | Direct socket (local addresses only) |

## LEGENDARY RNG: `server/config/chunkchange-rng.json`

Edit everything from the dashboard (LEGENDARY RNG card), or edit the file and run `/rng reload`. Values are validated and clamped.

| Key | Default | Meaning |
|---|---|---|
| `enabled` | true | RNG on/off (previews still work when off) |
| `viewers` | EVERYONE | Who sees the overlay: EVERYONE (with the mod) or STREAMERS |
| `spinSeconds` / `revealSeconds` | 5 / 2.5 | Animation length (2–15 / 1–10) |
| `fireDelaySeconds` | 0.6 | Effect runs this long into the reveal |
| `queueCapacity` | 10 | Waiting spins; extra gifts are refused and counted |
| `cooldownSeconds` / `perViewerCooldownSeconds` | 0 / 0 | Gap between spins / per viewer |
| `reelLength` | 48 | Cells per spin (with `style.speed`) |
| `outcomes[]` | 22 entries, 70/30 | `id, name, kind (DANGER/HELPFUL/RARE), helpful, icon (item id), event, params, weight, color` |
| `style.*` | | `title, anchor, offsetX/Y, scale, opacity, verticalSafeArea, avoidVotePanel, visibleCells, cellSize, easing (QUINT/QUART/EXPO/CUBIC), speed, colours, particles/particleCount, flash/flashStrength, shake/shakeStrength, sounds/volume/tickSound, sound ids, showViewer, showChance, showWhenHudHidden` |

Probability of an outcome = its weight ÷ the total weight of enabled outcomes. The dashboard and `/rng list` show the exact value.

## Username alerts: `server/config/chunkchange-alerts.json`

Everything here is also on the dashboard under **USERNAME ALERTS**. Invalid values are corrected on load, and the corrections are logged.

| Key | Default | Meaning |
|---|---|---|
| `enabled` | true | Master switch |
| `paidAlerts` | true | Alerts for gifts and subscriptions |
| `freeAlerts` | false | Alerts for likes, follows, shares, chat and joins that trigger an event |
| `commandEventsArePaid` | true | `chunkchange run … {username}` / `rng spin {username}` count as paid |
| `showFailed` | true | Show "NOAH'S NUKE COULD NOT RUN" instead of hiding failures |
| `announceRngOutcome` | false | Extra alert for the RNG result (the reel already shows the spinner) |
| `chaosMeterAlerts` | true | Alert "CHAOS METER …" when the crowd fills the meter |
| `useDisplayName` | false | false = @uniqueId, true = TikTok nickname |
| `viewers` | EVERYONE | EVERYONE (every client with the mod) or STREAMERS |
| `displaySeconds` / `minDisplaySeconds` | 4 / 1.5 | Time on screen; shortened toward the minimum when many alerts are waiting |
| `maxVisible` | 2 | Cards on screen at once (1–5) |
| `maxPending` | 40 | Waiting alerts. Beyond this, alerts go straight to the compact feed and are still recorded |
| `groupWindowSeconds` | 4 | Same sender + same action within this window → one card "x3" |
| `highValueDiamonds` | 100 | Gifts worth this many diamonds or more get +2 priority |
| `resendOnJoinSeconds` | 8 | A client that reconnects gets the alerts from the last N seconds |
| `anchor`, `offsetX`, `offsetY` | TOP_CENTER, 0, 4 | TOP_CENTER/LEFT/RIGHT or BOTTOM_CENTER/LEFT/RIGHT |
| `scale`, `nameScale` | 1.0, 1.6 | Card size; username font size |
| `opacity`, `intensity`, `particles` | 0.85, 1.0, true | Background opacity; strength of the animation effects |
| `avoidRng` | true | Move away from the RNG reel and the vote panel |
| `verticalSafeArea` | true | Stay inside the TikTok 9:16 crop |
| `maxScreenHeight` | 0.38 | Fraction of the screen height alerts may use. The crosshair is always kept clear |
| `nameColor`, `showGiftLine` | #FFFFFF, true | |
| `feedVisible`, `feedSize` | true, 4 | Compact list of recent paid actions under the cards |
| `sounds`, `volume`, `styleSounds` | true, 0.8 | One vanilla sound id per animation style |
| `templates.<event>` | per event | `text` (placeholders `{USER} {user} {EVENT} {AMOUNT} {S} {GIFT} {GIFTCOUNT}`), `style`, `color`, `icon` (item id), `priority` 0–3 |
| `fallback` | HOLO | Used for any event without a template, including future ones |

Animation styles: `HOLO` (default cyan scanline), `NUCLEAR` (red pulse, hazard stripes, shockwave), `LEGENDARY` (gold shimmer, sparkles), `GLITCH` (RGB split, jitter), `CRACK` (crack lines, drops away on exit), `FIRE` (embers), `PORTAL` (purple orbit), `SONIC` (dark-blue rings), `STORM` (lightning flicker), `HEAL` (green plus particles).

Every attribution is also appended to `config/chunkchange-gift-log.jsonl`, one JSON line per real event. The file rotates at 5 MB. This keeps a record of who paid for what even when the screen was too busy to show every card.
