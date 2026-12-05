# FINAL PRODUCTION AUDIT — ChunkChange (AnyChunk) Minecraft mod

Scope: the ChunkChange Fabric mod in this repo (1.21.10, client overlay + server logic), with GokuSummon and WitherStorm
as bundled companion mods. The brief was written for a Three.js game; the owner confirmed the target is this mod, so the
rendering, WebGL, browser and mobile sections are mapped to the Minecraft equivalents or marked not applicable.

Audit date: 2026-12-05. Baseline: `main` at `0a78513` (after the stone-font commit).

## 1. Method and limits

- Read: README.md, CHANGELOG.md, docs/CONFIG.md, docs/TEST_PLAN_AND_RESULTS.md, docs/TIKFINITY_ACTIONS.md,
  docs/TIKFINITY_COMMANDS.md, tools/tikfinity-bridge/README.md, and the event/gift/alert/RNG source.
- Git: 7 commits in history; the working tree had one unrelated uncommitted edit (`docs/TIKFINITY_COMMANDS.md`, another
  session's work) which this audit did not touch.
- Ran `./gradlew :test --offline`: **86 tests, 0 failures, 0 errors** (`build/test-results`).
- Ran `./gradlew :compileJava` on the root project: clean. The GokuSummon and WitherStorm subprojects fail to build
  on this PC only because no Java 21 toolchain is installed (`Cannot find a Java installation ... languageVersion=21`).
  This is an environment issue, not a code failure.
- **Not possible in this session:** launching a Minecraft client, playing the game, any live TikFinity session, and
  any performance or soak measurement. Nothing in this audit claims in-game verification.
- Not scanned: prior Claude Code conversation transcripts (not accessible from this session), and the
  `ChunkChange-2.6.0-*` extracted folders (older source copies, not the active build).

## 2. Requirement reconciliation

Status key: VERIFIED COMPLETE / COMPLETE BUT UNTESTED / PARTIALLY IMPLEMENTED / MISSING / BROKEN / NEEDS IMPROVEMENT /
SUPERSEDED / BLOCKED.

| Requirement (source) | Status | Evidence |
|---|---|---|
| Chat votes choose a chunk swap, timed rounds (4–30 s) | COMPLETE BUT UNTESTED in-game | Unit tests for rounds, ties, pause, cancel; in-game checklist in TEST_PLAN not yet ticked |
| Gifts, likes, follows, shares, chat commands trigger events (TikFinity) | COMPLETE BUT UNTESTED in-game | TriggerEngine tests with TikFinity JSON shapes; live TikFinity never run |
| 39 events (README) | **CONTRADICTED** — the catalog now has **48** entries | `EventCatalog.java` (48 `add(` lines); README still says 39 |
| Private streamer dashboard (127.0.0.1, token, CSRF/DNS-rebinding checks) | VERIFIED COMPLETE (runtime, 27/27 checks) | TEST_PLAN, v2.1 section |
| Chaos meter, disaster roulette, combos, survival stats | COMPLETE BUT UNTESTED in-game | Unit tests (roulette weights, combos); no in-game run |
| LEGENDARY RNG (v2.2): reel, weighted outcomes, queued spins | COMPLETE BUT UNTESTED in-game | 12 unit tests; overlay not run in game (checklist unticked) |
| Username alerts (v2.3): who-paid cards, feed, dedupe, queue cap | COMPLETE BUT UNTESTED in-game | 17+ unit tests (AlertCoreTest); in-game checklist unticked |
| Crash recovery of chunk prisons/jails | COMPLETE BUT UNTESTED | Listed in TEST_PLAN checklist, not run |
| `chunk_restore` undo | PARTIALLY IMPLEMENTED | Known limitation: undo is in-memory only, lost on restart |
| Direct TikFinity socket | PARTIALLY IMPLEMENTED | Known limitation: never tested against live TikFinity |
| DELETE INVENTORY vs CLEAR INVENTORY (TIKFINITY_ACTIONS.md) | NEEDS IMPROVEMENT — **owner decision open** | Both run `clear_inventory`; the doc asks which one should be `drop_inventory` |
| GokuSummon Fabric port | PARTIALLY IMPLEMENTED | TEST_PLAN: Paper camera cutscenes and original tuning options not ported |
| WitherStorm Fabric port | PARTIALLY IMPLEMENTED | Same as above |
| Test plan / in-game checklists | COMPLETE BUT UNTESTED | Boxes unticked; no client session has been recorded |
| Stone display font for overlays (this session) | COMPLETE BUT UNTESTED in-game | Compiles; font packaged; commit `0a78513` |

## 3. Missing functionality

- No Minecraft client session has been recorded for any overlay (vote panel, alert cards, RNG reel, jail popup).
- No live TikFinity run for any gift, like, follow, share or chat mapping.
- Gift-to-effect mappings for the three default gifts (Rose, Finger Heart, Galaxy) and the like/follow/share defaults
  exist only as defaults in `EventsConfig.defaultMappings()`; there is no per-gift catalogue of coin values in the repo.

## 4. Partially implemented functionality

See the table above: the `chunk_restore` undo, direct TikFinity socket, and the GokuSummon / WitherStorm ports.

## 5. Known bugs

No defect was reproduced. The 86 unit tests pass. Issues found by reading:

1. **Stale documentation (doc, not code):** README said "39 events"; the catalog has 48 (8 helpful player events and
   `rng_spin` were added later). Fixed in this commit. TEST_PLAN's "ChunkChange 2.5.0" line is a historical record of an
   earlier run and was left as written; the current build is 2.3.0 (`gradle.properties`).
2. **Duplicate on-stream action:** DELETE INVENTORY and CLEAR INVENTORY both run `clear_inventory`. A streamer will see two
   menu items with the same effect. Waiting on the owner's choice (see Required fixes).
3. **BLACK HOLE action is broken (BROKEN):** `docs/TIKFINITY_ACTIONS.md` maps the on-stream BLACK HOLE button to
   `chunkchange run black_hole {username}`, but no `black_hole` event exists in `EventCatalog`. The server replies
   "Unknown event 'black_hole'" to the command source and nothing happens in game, so the viewer who paid sees no effect.
   Verified by grep (0 matches in `src/main`). Fix needs an owner decision: implement a black-hole disaster (it would
   destroy and pull blocks, so it needs a radius, a protected-zone rule and a duration) or remove the button.
4. **Follow maps to a negative effect:** a follow triggers `blindness` (10 s cooldown). This is a design choice, but on
   stream a new follower blinds the streamer; see the gift strategy document.

Not a bug: the `chunk_restore` and TikFinity-socket limitations are documented in TEST_PLAN.

## 6. Contradictory design decisions

- Free participation vs. paid effects: follows and shares apply chaos for free, and likes do too (`launch` every 500 likes).
  This is consistent with the free tier in the brief, but a follow penalty (blindness) reads as hostile to new viewers.
- The README says the in-game panel is private by default, but OBS captures whatever is drawn in game. The README
  already states this clearly; the recommended setup is the dashboard only.

## 7. Missing assets

None required to run the mod. The stone font (`chunkchange:legendary`) is now bundled. No placeholder or
procedural fallback was found in the mod's resources. Optional future assets are listed in `FINAL_MISSING_ASSET_PROMPTS.md`.

## 8. Performance concerns (static only; not measured)

- Vote, RNG and alert rendering run every frame on the client. Text is now drawn through `StoneFont`, which builds a small
  component per call; this is cheap but unmeasured. A profile in game is needed.
- Event queue is bounded (200 pending) with a documented load test (200,000 submissions, ~100–160 ms) — the only measured
  performance result in the repo. See `PERFORMANCE_BENCHMARKS.md`.

## 9. Interactive gifting opportunities

See `GIFT_MOMENT_STRATEGY.md` for the full table. Summary: the mod has strong "chaos" events and a legitimate RNG reveal, but
the moments are not yet tied to in-game state (near-victory, clutch save) because the mod has no objective system to read.

## 10. Required fixes and status

| # | Fix | Status |
|---|---|---|
| 1 | Font pack in overlays | DONE (`0a78513`) |
| 2 | Correct README event count (39 → 48) | DONE in this commit |
| 3 | BLACK HOLE action has no event | BLOCKED on owner decision: implement a black-hole disaster, or remove the TikFinity row |
| 3b | DELETE vs CLEAR INVENTORY | BLOCKED on owner decision: keep both, or make DELETE the `drop_inventory` action |
| 4 | In-game verification of overlays and the full TEST_PLAN checklist | BLOCKED: needs a player session with a Minecraft client and OBS/TikFinity |
| 5 | Live TikFinity gift test (single, repeat, streak, burst) | BLOCKED: needs live TikFinity; must not use real paid gifts (simulate via `chunkchange trigger`) |
| 6 | Persist `chunk_restore` across restarts | NEEDS IMPROVEMENT (not started; design question about snapshot size) |
| 7 | Objective-state system (`NEAR_VICTORY`, `HIGH_DANGER` etc.) | NOT STARTED: the mod has no objectives to detect, so this is a design change, not a fix |

## 11. Verification status

| Check | Result |
|---|---|
| `./gradlew :test --offline` | PASS — 86 tests, 0 failures |
| `./gradlew :compileJava --offline` (root project) | PASS |
| Stone font packaged in build resources | PASS (`legendary.ttf` 38,156 bytes, `legendary.json` valid JSON) |
| Mod runs in a Minecraft client | NOT RUN |
| Live TikFinity / real gifts | NOT RUN (by design) |
| Performance / soak | NOT RUN (see PERFORMANCE_BENCHMARKS.md) |

## 12. Brief sections not applicable to a Minecraft mod

Three.js rendering, WebGL shader and draw-call budgets, browser console and WebSocket checks, mobile/9:16 browser layouts,
Web Workers, and the Blender asset pipeline do not apply to this Fabric mod. The equivalent checks for this mod are the
client overlay layout (checked against the OBS 9:16 crop in the TEST_PLAN checklist) and server tick cost (TPS in the
dashboard header).
