# AnyChunk (cleetusbobeetus/chunk): rules for every session

These are the owner's decisions. Read them before changing WorldRegen or ChunkChange.

## Fresh worlds are INSTANT, never a server restart (owner, 2026-12-10, repeated 2026-12-12)

- `/l`, `/L`, `/worldregen restart`, the "new world" gift and the End exit portal all call `WorldRegen.freshWorld`, which
  must stay `InstantRegen.request(...)`. Do NOT turn it into `classicRestart` or any other server restart: a restart
  is slow on stream and on other people's PCs it only comes back if their launcher restarts the server.
- A fresh round already includes everything a "new world" needs: a new spawn 1000 blocks from an unused stronghold,
  cleared players (inventory, XP, effects, advancements, stats), cleared leftover mobs, all black holes removed
  (`/blackhole kill`), and a brand-new End (`EndReset`: the island is regenerated, new pillar heights and cages, a new
  dragon fight, no lit exit portal, gateways or egg). If something is missing from a fresh round, add it to the
  instant round; never "fix" it with a restart.
- The only restarts are `/worldregen restart hard` (new seed) and `/worldregen restart keep`, plus the automatic
  fallback when the next area is never ready.

## No End credits

- The End exit portal starts the next run (`mixin/EndPortalBlockMixin`) instead of the credits. Keep it.

## How to check a WorldRegen change (before shipping)

- Build with the bundled JDK 21 (`tools/jdk21`), then on a test server with only Fabric API + WorldRegen and a
  mineflayer bot: `/l` gives "RUN #N" with no restart and the log line "the End is brand new for round N"; after a
  dragon kill, walking into the exit portal starts the next run with no credits.
