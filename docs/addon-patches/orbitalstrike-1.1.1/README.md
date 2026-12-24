# Orbital Strike 1.1.1 (LeveL Up Legends patch of orbitalstrike-fabric 1.1.0)

The owner's new Orbital Strike (`OrbitalStrike-1.1.0.zip`, 2026-12-24; no source): five space weapons picked at random, a hole
down to bedrock with lava around it, music. It replaces 1.0.1 in AnyChunk, RANDOM VOTE, Mob Spawn, ONE BLOCK and JENNY MOD.

- The only change is `StrikeText.java`: after a strike on a server the chat said "deleteWorld is false: your world was kept.";
  it now says "You survived. The ground under you is gone." The end screen no longer says "TEST: YOUR WORLD IS KEPT".
- 1.0.1's `FarLoader` patch is not needed: 1.1.0 loads no chunks at all (it only changes chunks that are loaded).
- The world is never deleted on a dedicated server (`Strike.lockOn` checks `isDedicatedServer()`), whatever the config says.
- Its packet is not the 1.0.1 one: server and player need the same version (the launcher updates both at PLAY).
- What our games call by reflection is unchanged: `OrbitalStrike.start(server, player, viewer)`, `cancel()`, `active()`,
  `Strike.abort(String, boolean)`.

Build: `java -cp asm.jar StrikeText.java in.class out.class <texts>` for `Strike` (2 texts) and `client/OrbitalClient` (1), put the classes into a copy of the 1.1.0 jar and set
`version` in `fabric.mod.json` to `1.1.1+1.21.10`. sha256 77981419abaf0a5e09cf54ca89431dd06d3f20e7a243a42e771bddd763b4c33c.
Check it: `FILM_ORBITAL=gift,newrun` (or a weapon: ring, warship, swarm, eye, star) in legendcinema's game test, see `Orbital.java`.
