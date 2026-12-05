# GIFT MOMENT STRATEGY — ChunkChange

Every gift, free action and on-stream button the mod exposes, with its effect and what has been verified. Coin values are
set in TikTok/TikFinity and are **not stored in this repo**, so they are marked "not in repo" rather than guessed.
"Unit-tested" means the trigger and catalog logic has tests; "in-game" means a real client has run it (none recorded yet).

## Defaults (EventsConfig.defaultMappings and defaultChaosPerTrigger)

| Trigger | Coin value | Gameplay effect | Visual / audio | Ideal moment | Streamer impact | Cooldown / stacking | Verification |
|---|---|---|---|---|---|---|---|
| Gift: Rose | not in repo | `spawn_hostiles` (5 hostiles, radius 6) | Mob spawn; alert card | Calm build moment that needs a small threat | Mild, short | Per gift (streak counts applied by TriggerEngine; not separately tested) | Unit-tested; in-game not run |
| Gift: Finger Heart | not in repo | `lightning` (1 strike on target) | Lightning bolt, alert card | Streamer is building near a tall structure | Single strike; severity depends on the target's position | Per gift | Unit-tested; in-game not run |
| Gift: Galaxy | not in repo | `roulette` (weighted disaster roulette) | Roulette wheel / alert | Peak tension, after a near-victory | High variance, can be large | Per gift; roulette runs one disaster at a time | Unit-tested (40k-spin weights); in-game not run |
| Like (every 500 likes) | free | `launch` (2.5 power) on target | Launch arc | Milestone celebration for the whole stream | Brief, safe | Fires every 500 likes, no repeat | Trigger tested; in-game not run |
| Follow | free | `blindness` 8 s | Darkness effect, alert | New-viewer welcome (see note) | Streamer loses sight for 8 s | 10 s cooldown | Trigger tested; in-game not run |
| Share | free | `levitation` 4 s | Floating effect | Celebration after a share spike | Harmless | 10 s cooldown | Trigger tested; in-game not run |
| Chat `!lava` | free | `lava_chunk` (disabled by default) | Lava chunk | Opt-in only | Destructive | 60 s | Disabled by default; not run |
| Subscribe | not in repo | chaos meter +10 (no default event) | Chaos meter only | Chaos build-up | None directly | — | Chaos meter tested |

**Note on Follow:** a free follow currently blinds the streamer for 8 s. That is the only default effect that punishes the
streamer for a free action taken by a viewer, and it lands on the most welcoming action a new viewer can take. The owner
should decide whether it stays (chaos) or becomes a welcome effect (for example a short speed buff for the streamer).

## On-stream TikFinity buttons (docs/TIKFINITY_ACTIONS.md)

| Button | Command event | Coin value | Gameplay effect | Visual / audio | Ideal moment | Streamer impact | Cooldown / stacking | Verification |
|---|---|---|---|---|---|---|---|---|
| NUKE | `nuke` | not in repo | Countdown then 4-ring blast at streamer (power 6) | Nuke cinematic, red NUCLEAR card | Dramatic, after a long build (streamer reset moment) | Destroys area; protected zones refuse | Queued, one at a time, 3 s gap | Unit-tested catalog; in-game not run |
| GOD KIT | `god_kit` | not in repo | Gives a god kit | Item card | Streamer is stuck and needs tools | Positive | Per action | Not run in game |
| DELETE INVENTORY | `clear_inventory` | not in repo | Clears inventory | Card | — | Negative | Per action | **Duplicate of CLEAR INVENTORY** (owner decision open) |
| CLEAR INVENTORY | `clear_inventory` | not in repo | Clears inventory | Card | — | Negative | Per action | Same as above |
| AIR CHUNK | `clear_chunk` | not in repo | Clears the streamer's chunk | Chunk clear | Mid-build reset | Destructive; protected zones refuse | Per action | Not run in game |
| LAVA CHUNK | `lava_chunk` | not in repo | Lava fills chunk (6 below, 0 above) | Lava | Near a finished structure is a good tension moment | Destructive; `chunk_restore` undoes it in memory | Per action | Not run in game |
| TP TO END | `tp_end` | not in repo | Teleports streamer to the End | Portal-like arrival | Mid-run change of scene | Loads destination chunk | Per action | Not run in game |
| RANDOM WHEEL | `roulette` | not in repo | Disaster roulette | Wheel | Peak tension | High variance | One disaster at a time | Not run in game |
| **BLACK HOLE** | `black_hole` | not in repo | **Not implemented** — event does not exist | None: command returns "Unknown event" | — | — | — | **BROKEN** (see FINAL_PRODUCTION_AUDIT.md §5) |
| JAIL | `jail` | not in repo | Jails the streamer in a chunk prison | Prison walls | Comeback setup (viewers chat their way out, if designed) | Restricts movement while jailed | Duration per jail config | Crash-recovery checklist item; not run |
| COBWEB CHUNK | `cobweb_chunk` | not in repo | Cobwebs the area (density 0.35) | Cobweb | Slow-down moment | Harmless to inventory | Per action | Not run in game |

## RNG reel (LEGENDARY RNG)

| Trigger | Coin value | Effect | Visual / audio | Ideal moment | Streamer impact | Cooldown / stacking | Verification |
|---|---|---|---|---|---|---|---|
| `rng spin {username}` | not in repo | Weighted outcome, default 70% chaos / 30% helpful, runs once after the reveal | Reel, particles, flash, shake, sound | Any moment; it is the one mechanic that always shows the viewer's name | Depends on outcome, never a different effect than shown | Each gift in a combo = one queued spin (max queue 10) | 12 unit tests; overlay not run in game |

## Recommended improvements (ranked by stream value)

1. **Fix BLACK HOLE** (broken button): owner picks implement or remove. Highest priority because a paying viewer currently gets nothing.
2. **Resolve DELETE vs CLEAR INVENTORY**: two buttons, one effect, confusing on stream.
3. **Reconsider Follow → blindness**: a welcome effect would suit a free action better.
4. **Prime moments to build on:** NUKE after a long build, LAVA CHUNK near a finished structure, and the RNG reveal
   at near-victory. These use existing events and need no new objective system; a true near-victory detector needs
   an objective system the mod does not have.
5. **Record coin values** in the repo (a table in `docs/TIKFINITY_ACTIONS.md`) so the price-to-effect hierarchy can be audited.

## Gift hierarchy (current state)

- **Free:** likes, follows, shares, chat commands (chaos meter and default effects).
- **Small:** Rose (hostiles), Finger Heart (lightning).
- **Medium:** Galaxy (roulette), COBWEB, JAIL, TP TO END, RANDOM WHEEL.
- **Large:** NUKE, LAVA CHUNK, clearing a chunk.
- **Ultimate:** none defined; BLACK HOLE was meant to fill this slot and is broken.
- **Gap:** no mid-tier positive gift (the only positive effects are the RNG outcomes and GOD KIT).
