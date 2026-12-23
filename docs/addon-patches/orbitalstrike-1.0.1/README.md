# Orbital Strike 1.0.1 (LeveL Up Legends patch of orbitalstrike-fabric 1.0.0)

The add-on jar we were given (`orbitalstrike-fabric-1.0.0 1.21.10.jar`, no source) crashed servers through the watchdog
during a strike: its FarLoader added ~21 chunk tickets of 17x17 at once, and every chunk load on the server thread
(stronghold lookup, Eye of Ender, WorldRegen's spawn search) waited behind ~6,000 chunks for 60+ s.

- `FarLoader.java`: the replacement class `dev.orbitalstrike.FarLoader` (yarn intermediary names, like the jar). It loads
  one 17x17 batch at a time, nearest first, and the next one as soon as it is in (at most 10 s per batch).
- `LdcPatch.java`: small ASM tool used to change string constants (the version text) in a class file:
  `java -cp asm.jar:. LdcPatch in.class out.class old new`.

Build: compile `FarLoader.java` against the 1.0.0 jar + Minecraft 1.21.10 intermediary + Fabric API, put the class into a
copy of the 1.0.0 jar, set `version` in `fabric.mod.json` to `1.0.1+1.21.10`. Result: `CLIENT_MODS/` and `server/mods/`
`orbitalstrike-fabric-1.0.1+1.21.10.jar`, sha256 0eae96ed9dc31a10dfde138824ea3be129bfcbe08645ce2511259658453a47a9.
