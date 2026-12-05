# PERFORMANCE BENCHMARKS — ChunkChange

## Honest status

No before-and-after gameplay benchmark was run for this audit. Frame times, TPS under load, client FPS with the overlays,
and multi-hour soak tests all need a running Minecraft client and server with a live stream setup, which this session
cannot launch. No numbers below were invented.

## Measured results on record (from the repo)

| Test | Environment | Result | Source |
|---|---|---|---|
| Event queue load test: 8 threads × 25,000 submissions (200,000 events) while polling | Build PC, JVM unit harness | Pending never above the 200 cap; every event executed or counted as dropped; ~100–160 ms total | docs/TEST_PLAN_AND_RESULTS.md (v2.1) |
| Unit test suite | Windows 11, `./gradlew :test --offline` (this audit) | 86 tests, 0 failures, 0 errors | build/test-results |
| Root project compile | This audit | Clean | `./gradlew :compileJava` |

## Not measured (required before a production claim)

| Metric | Why it matters | Status |
|---|---|---|
| Client FPS with vote panel, RNG reel and alert cards visible | Overlays redraw each frame | NOT MEASURED |
| Server TPS during a nuke, meteor shower, TNT rain or anvil rain | Disasters place many blocks and entities | NOT MEASURED |
| Server TPS during a 10-event rapid burst | Queue-to-execution cost in game | NOT MEASURED |
| Memory growth over a 6–12 h soak | Streaming sessions are long | NOT MEASURED |
| Cost of the StoneFont text path | New per-call component building in the overlays | NOT MEASURED (expected small, but unproven) |

## Before and after (this audit)

- The stone-font change adds one component build per drawn overlay string. It does not change event timing, the queue or
  any tick-side code. No before-and-after gameplay numbers exist because no in-game measurement was taken.

## Environment limits

- Java 21 toolchain is not installed on this PC, so the GokuSummon and WitherStorm subprojects do not build here. The root
  ChunkChange project builds and tests.
- No live TikFinity session, no OBS capture, no connected client.

## How to measure (next step for the owner or a tester)

1. Start `START_CHUNKCHANGE.bat`, then in game `/chunkchange selftest`.
2. Open the F3 debug screen (client FPS) with the vote panel and an alert test running (`chunkchange alert test`).
3. Run `chunkchange run meteor_shower`, `tnt_rain` and `nuke` one at a time and watch the dashboard TPS header.
4. Run 10 RCON `chunkchange run lightning x` commands in quick succession and watch TPS and the queue counter.
5. Leave the dashboard open for a 2 h session and note the server heap (`/chunkchange status` or the JVM monitor) at start and end.
