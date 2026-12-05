# FINAL RELEASE CHECKLIST — ChunkChange 2.3.0 (1.21.10)

Status: **NOT READY FOR PRODUCTION SIGN-OFF.** Build and unit tests pass. The in-game, live-TikFinity and performance items
have not been run, and one on-stream button is broken (BLACK HOLE).

| # | Item | Status | Evidence |
|---|---|---|---|
| 1 | Root project builds | DONE | `./gradlew :compileJava --offline` clean (this audit) |
| 2 | Unit tests pass | DONE | `./gradlew :test --offline`: 86 tests, 0 failures |
| 3 | GokuSummon / WitherStorm build | BLOCKED (environment) | Java 21 toolchain not installed on this PC; they build on the owner's SETUP_SERVER.bat path |
| 4 | Stone font packaged and used by overlays | DONE (code), NOT VERIFIED in game | commit `0a78513`; `build/resources/.../font/legendary.ttf` present |
| 5 | Event catalog matches docs | DONE (README corrected to 48) | `EventCatalog.java`; README line 3 |
| 6 | Every TikFinity action resolves to an event | **FAILED** — `black_hole` missing | docs/TIKFINITY_ACTIONS.md vs `EventCatalog.java` (grep: 0 matches) |
| 7 | Duplicate on-stream actions resolved | OPEN (owner decision) | DELETE INVENTORY and CLEAR INVENTORY both run `clear_inventory` |
| 8 | Overlay in-game checklist (TEST_PLAN) | NOT RUN | Boxes unticked in docs/TEST_PLAN_AND_RESULTS.md |
| 9 | Dashboard HTTP security (token, CSRF, DNS rebinding) | DONE (earlier run) | TEST_PLAN v2.1: 27/27 checks |
| 10 | Crash recovery of prisons/jails | NOT RUN | TEST_PLAN checklist |
| 11 | Live TikFinity: single gift, repeats, streak, burst | NOT RUN | Needs live TikFinity; use `chunkchange trigger` for simulation, never real paid gifts |
| 12 | Event queue under load | DONE (earlier run) | 200,000 submissions, cap held, ~100–160 ms (TEST_PLAN v2.1) |
| 13 | Performance / soak with the stream running | NOT RUN | See PERFORMANCE_BENCHMARKS.md |
| 14 | Streamer guide and troubleshooting | DONE | STREAMER_GUIDE.md |
| 15 | Missing asset audit | DONE | FINAL_MISSING_ASSET_PROMPTS.md: none required |
| 16 | Gift mapping and value documentation | PARTIAL | Coin values not in repo (GIFT_MOMENT_STRATEGY.md) |
| 17 | Known limitations documented | DONE | TEST_PLAN "Known limitations"; FINAL_PRODUCTION_AUDIT.md §4 |

## Blockers to sign-off (owner action)

1. Decide BLACK HOLE: implement the event or remove the TikFinity button (item 6).
2. Decide DELETE vs CLEAR INVENTORY (item 7).
3. Run the in-game checklist and one live TikFinity session (items 8, 10, 11).
4. Run the performance steps in PERFORMANCE_BENCHMARKS.md (item 13).
