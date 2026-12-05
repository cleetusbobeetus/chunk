# STREAMER GUIDE — ChunkChange

A short guide for running a ChunkChange stream. The full setup is in [README.md](README.md); the config keys are in
[docs/CONFIG.md](docs/CONFIG.md).

## 1. Start the session

1. Double-click `START_CHUNKCHANGE.bat`. It starts the server and opens the private dashboard.
2. Open your 1.21.10 Fabric client, copy the four jars from `CLIENT_MODS\` into its `mods` folder, and connect to `localhost:25567`.
3. In game run `/chunkchange selftest`. Every line should say PASS.
4. On the dashboard set the round length and press **Start**.

## 2. Keep the tally private

- Use the **dashboard** on a monitor OBS does not capture. It shows the timer, leading block and top votes.
- Keep the in-game panel off on stream (`/ccpanel hide`), or set `/chunkchange config panelmode off`.
- Press **F1** to hide all GUI if something needs covering quickly.
- OBS captures anything drawn in the game window, including the overlays.

## 3. Explain the objective on stream

Say the three things a new viewer needs in the first few seconds:

- **What viewers do:** type a block name in chat to vote for the next chunk swap, or send a gift for a bigger event.
- **What happens:** each gift or like maps to an event (see [GIFT_MOMENT_STRATEGY.md](GIFT_MOMENT_STRATEGY.md)).
- **What you are building:** name the structure or goal for the session so chaos has something to ruin.

## 4. Use the controls during the stream

| Control | Where | What it does |
|---|---|---|
| Start / Stop / Pause / Resume | Dashboard | Voting rounds |
| Skip | Dashboard | Apply the current leader now |
| Cancel | Dashboard | Clear tallies |
| Override chunk | Dashboard | Swap the chunk immediately |
| Emergency stop | Dashboard | Ends disasters, clears event mobs and the queue, stops voting |
| Emergency resume | Dashboard | Restarts voting after an emergency stop |
| Events tab | Dashboard | Click any event to test it on yourself |
| Feed | Dashboard | Shows every event and its result, including failures |

## 5. Gifts and their effects

Default mappings: **Rose** → hostile mobs, **Finger Heart** → lightning, **Galaxy** → disaster roulette.
Likes → a launch every 500 likes, follows → a short blindness, shares → a short levitation.
Other TikFinity buttons are listed in [docs/TIKFINITY_ACTIONS.md](docs/TIKFINITY_ACTIONS.md).

**Known issue:** the **BLACK HOLE** button does nothing yet (the event is not implemented). Remove that button from TikFinity
or wait for the update, see [FINAL_PRODUCTION_AUDIT.md](FINAL_PRODUCTION_AUDIT.md).

**Known issue:** DELETE INVENTORY and CLEAR INVENTORY do the same thing.

## 6. Troubleshooting

| Symptom | Check |
|---|---|
| A TikFinity button does nothing | Console/RCON reply. "Unknown event" means the command name in TikFinity is wrong. |
| Event refused inside an area | Protected zone: `/chunkchange protect list`. Destructive events respect it by design. |
| Dashboard does not open | Use the URL in `server\config\chunkchange-dashboard-url.txt`; it is loopback only. |
| Overlay missing in game | The client needs the jars from `CLIENT_MODS\`. Check `/ccpanel` state. |
| Server crashed during a jail or prison | Restart; the console reports `Crash recovery: restored N blocks`. |
| Need to undo a chunk change | `chunk_restore` (in memory; lost on server restart). |

## 7. Keep the session entertaining

- Plan one prime moment per hour: a long build, then a NUKE or LAVA CHUNK near it.
- Let the RNG reel run near a near-victory: it is the one moment where the viewer's name always appears on screen.
- Between events, keep the chat vote going: voting alone is enough to keep the stream active.
- Test each TikFinity button once while nobody is watching; do not test with real gifts.
