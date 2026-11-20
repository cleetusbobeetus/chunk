# TikFinity actions for the ChunkChange server (method A: RCON)

Each TikFinity action sends one command to the server over RCON (`127.0.0.1:25577`, password in
`server\server.properties`). Type the command **without** the leading `/`, exactly as shown. `{username}` is
TikFinity's viewer-name placeholder: insert it with TikFinity's own variable picker.

| Menu item on stream | TikFinity command | Event |
|---|---|---|
| NUKE | `chunkchange run nuke {username}` | Cinematic nuke (queued, one at a time, 3 s gap) |
| GOD KIT | `chunkchange run god_kit {username}` | Give God Kit |
| DELETE INVENTORY | `chunkchange run clear_inventory {username}` | Clear Inventory |
| CLEAR INVENTORY | `chunkchange run clear_inventory {username}` | Clear Inventory |
| AIR CHUNK | `chunkchange run clear_chunk {username}` | Clear Chunk |
| LAVA CHUNK | `chunkchange run lava_chunk {username}` | Lava Chunk |
| TP TO END | `chunkchange run tp_end {username}` | Teleport to End |
| RANDOM WHEEL | `chunkchange run roulette {username}` | Disaster Roulette |
| BLACK HOLE | `chunkchange run black_hole {username}` | Black Hole |
| JAIL | `chunkchange run jail {username}` | Jail |
| COBWEB CHUNK | `chunkchange run cobweb_chunk {username}` | Cobweb Chunk |

## Notes

- **Two items use the same event for now.** DELETE INVENTORY and CLEAR INVENTORY both run `clear_inventory`.
  If DELETE INVENTORY should be a different effect, tell me which one (for example `drop_inventory`, which drops
  everything on the ground) and I'll change that row.
- **The nuke targets the streamer.** `chunkchange run nuke {username}` nukes the streamer's position. The viewer's name
  appears in the on-screen card. Bought nukes are queued: each one runs after the previous one ends plus a 3 s gap,
  and none are dropped.
- **Run-time choices and limits** live in the server config (`server\config\chunkchange-events.json`, `chunkchange-effects.json`).
  The "run" command ignores mapping cooldowns; the event's own rules still apply (e.g. chunk-job limits and protected zones).
- **Commands are case-insensitive** in TikFinity, but keep the event ids in lower case as written here.
- Test each action once from TikFinity while nobody is on the stream. Use `/chunkchange status` in game, or the
  dashboard feed, to confirm each one ran.
