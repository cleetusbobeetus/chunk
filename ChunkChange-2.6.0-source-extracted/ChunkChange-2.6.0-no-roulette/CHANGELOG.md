# Changelog

## Unreleased
- **A nuke no longer closes the game of a player who is walled in (ChunkChange 2.6.57, all five games, 2026-12-24).** In a jail, a house or underground the last shot of the elf and leprechaun nukes found no place for the camera (`LittleShots.low` was null) and the player's Minecraft crashed. Found in a player's crash report; test: `FILM_BOX=1`.
- **MR. BEAST LIVE (ChunkChange 2.6.57, all five games, Legend Cinema, owner 2026-12-24).** The iShowSpeed-like character is gone from every movie. A cartoon knock-off with "MR. BEAST" on his shirt hosts his show in a full stadium: "Welcome to my show! I bought a nuke!", he hits the giant button, the nuke coughs three times in space and dies, "Uh oh.", and it comes down miles away, on the streamer. He also kicks the sword over in the God Kit, and in the ride to the End he knocks Santa out with a brick of cash and shouts "Eliminated!". The quick Clear Inventory elf is the same big size at every field of view (he was tiny at a wide one), his sack is smooth, and walls and ground no longer cut into them.
- **Only our sound under a movie, only the song under the twerk (ChunkChange 2.6.56, all five games, owner 2026-12-24).** Legend Cinema `client/Hush.java`: every other sound of the game is at 0 meanwhile, also one that starts meanwhile, and the chimes of our alerts; menu clicks only with a menu open. Nothing is stopped or skipped, so a loop or a record is there again (half a second) after it. Test: `film/Quiet.java` reads each sound's loudness from the sound card.
- **Jail and Teleport to Nether are movies (ChunkChange 2.6.55, RANDOM VOTE, Mob Spawn, JENNY MOD, Legend Cinema, owner 2026-12-24).** Jail: the streamer is caught with a sack by an elf in dark glasses ("You're busted! Say cheese!"), photographed, and the cell comes down; the real cage is built at beat 15 (`Jails.arrest`), so its time starts there. Teleport to Nether: Santa pulls the lever of a trapdoor; the player is moved at beat 15. Killed or gone in the middle: it happens after the respawn or on coming back. A new run plays it again there; a reset or emergency stop cancels an arrest. A trip that comes during an arrest waits for the end of the jail. The models are packed to half the size (`assets-src/lcm.mjs`). ONE BLOCK has neither gift.
- **Nobody knows which movie comes (ChunkChange 2.6.54 and the other games, Legend Cinema, owner 2026-12-24).** A nuke plays one of four movies at random: Speedy, TO THE MOON, and two new ones, a pissed off Christmas elf and a pissed off leprechaun ("Gimme yer gold!"). Clear Inventory plays one of three: the elf who rips the armour off, a quick floating elf who talks trash, takes everything and is gone in 3 seconds, and a dragon. The same movie never plays twice in a row. The bomb is the same as before: same crater, same damage. `/cinema next <movie>` picks the next one for a test.
- **The wheel is in percent and streamers set it themselves (ChunkChange 2.6.53 and the other games, owner 2026-12-24).** An outcome's `weight` in the RNG file is now its chance in %, and the switched-on ones add up to 100 (`rng/WheelPercents`, the same file in every game). Orbital Strike lands 0.5% (was 0.1%), Jenny 3% on every server that has the Jenny Companion mod. The dashboard's number next to each outcome is its chance; it shows the total and says how much to add or take off, and nothing is saved until it is 100% (0.01 of rounding is fine). The server refuses a bad total too and keeps the last good wheel. Saved files are converted once: chances a streamer changed stay, a removed outcome stays removed. A file edited by hand that is not 100% is scaled on load.
- **The jail holds, lava and webs stay (ChunkChange 2.6.52 and the other games, owner 2026-12-24, from a player's report).** `game/Jails`: nothing breaks the cage before its time (explosions, nuke, water, pistons, chunk events, other mods) and nothing takes the player out of it: pearls and teleports bring them back, a death too after the respawn, the clock waits while they are offline; teleport gifts wait until it is over. Only a new run, a reset or an emergency stop opens it. Lava and web chunks are no longer replaced by water, lava or a shuffle (only the clear chunks take them away), and webs never drop string (thousands of items froze the game when water came). The Heart Me Kit shows its alert again although it costs under 10 coins. Test: `Locked.java` (FILM_JAIL).
- **Clear Inventory is a movie (ChunkChange 2.6.51 and the other games, Legend Cinema, owner 2026-12-24).** An elf floats up to the streamer, says "Give me that!", rips the armour off piece by piece (the armour they really wear), shakes the rest out of the bag, "You don't need this!", and flies off with it. 7.7 seconds; the inventory is cleared when he is gone. A player without the mod, or one who already has an elf waiting, is cleared at once as before. `/cinema elf` previews it.
- **"Speed, no!" (ChunkChange 2.6.50 and the other games, Legend Cinema, owner 2026-12-24).** In Speedy's nuke the streamer now shouts "Speed, no! No, no, no!" as the ball comes down (was "Oh no. No, no, no!"), in the long and the short one. Only `nuke.ogg` and `nuke_quick.ogg` changed.
- **/l in the middle of a gift movie (ChunkChange 2.6.49 and the other games with /l, Legend Cinema, 2026-12-23).** The God Kit and End ride movies did not hear about the new run (`FreshRun` was a Runnable, WorldRegen calls a Consumer: "legendcinema failed to reset for the new run" in the log), so they played on over it, and a ride that landed while the End was being rebuilt was sent home: gift lost. Now they stop at once and play again in the new run. Test: `Live.java` (FILM_SERVER) joins a real server with every mod of the game.
- **TO THE MOON, a second nuke movie (ChunkChange 2.6.48 and the other games, Legend Cinema, owner 2026-12-23).** A nuke now plays one of two movies at random: Speedy's kick, or the rocket man who rides a rocket to the moon, bangs into the firmament and comes back down with it (20.6 s, 8.6 s when another one played shortly before). The bomb is the same as before: same crater, same damage. `/cinema next moon|classic` picks the next one for a test. The storm after it, the bigger crater and the outside camera are NOT in it (kept in J:/anychunk).
- **No voice after a nuke (ChunkChange 2.6.47 and the other games, Legend Cinema, owner 2026-12-23).** "What just happened to my world?!" is gone from the explosion sound (`blast.ogg`), the only place it was in. Do not bring it back.
- **Speedy's new voice, no more GOAL shout (ChunkChange 2.6.46 and the other games, Legend Cinema, owner 2026-12-23).** Only the soundtracks of the nuke, the quick nuke and the God Kit changed: Speedy has his new voice, he no longer shouts GOAL, and the hits have new sounds. The pictures and the gifts are the same. Made with `score.mjs` from the unshipped bigger movie update (kept in J:/anychunk).
- **Two quick rides to the End (ChunkChange 2.6.45, Legend Cinema, owner 2026-12-23).** Teleport to End plays one of two at random: 13 seconds with Speedy, or under 8 seconds: Santa says "Merry Christmas!", the streamer and Jenny hop into the sleigh, through the portal and down on the End. The 35 second ride is gone. `/cinema next hop|short` picks the next one for a test. The soundtracks were made with `score.mjs` from the unshipped bigger movie update (kept in J:/anychunk).
- **A nuke that ends the round no longer crashes the server (ChunkChange 2.6.44 and the other games, owner 2026-12-23).** When the blast killed the player and a new round started in the same moment, the list of running effects changed while it was being read. Seen in ONE BLOCK; same code in all of them.
- **God Kit works every time (ChunkChange 2.6.43, owner 2026-12-23).** The movie was skipped when one had played in the last 90 seconds, also after the player had died and lost the kit. Now it plays every time the player is not wearing a God Kit.
- **Santa's ride is a whole show now, and the nuke leaves ruins (ChunkChange 2.6.42, Legend Cinema, owner 2026-12-23).** Speedy's volley knocks Santa out of the sleigh: he hangs in the air, looks down and falls the long way (a parcel, the ball again, a string of lights, SPLAT). Speedy barks at him; Jenny jumps out of a present and dances; Santa puts her on the naughty list; Speedy has a crush. The streamer jumps into the empty seat and drives: a dogfight with the dragon (fireballs, a barrel roll, it bounces off the runners, Speedy volleys its own fireball back). The streamer speaks with the studio's announcer voice. The nuke's burning chunks now come down as rubble that STAYS, all over the land out to 2.4 times the crater, half of it made of the torn-up ground; ash and smoke hang over it for a minute.
- **Gift movies: NUKE, GOD KIT and SANTA TO THE END (ChunkChange 2.6.41 with Legend Cinema 1.0.0, owner 2026-12-23).** The nuke is a full-screen movie with Speedy: war room, stadium silo, rocket, a football kicked down from orbit, and a mushroom cloud in the world. The God Kit is a suit-up; the kit is given on the white flash. Teleport to End: Speedy kicks a ball at Santa, Santa catches it, barks him off his feet and flies the streamer to the End. The player cannot be hurt while a movie plays, `/nuke cancel` and a new run end it, no gift is lost. A client without the mod gets the old effects. Source: `legendcinema/`.
- **More than one Jenny (ChunkChange 2.6.40 with Jenny Companion 1.2.0, owner 2026-12-23).** Every `jenny` event is one more Jenny with her own 3 minutes, next to the ones already here (before: the same Jenny started her 3 minutes again). Up to 100 stand around the player at once, the rest wait their turn. A `jenny` gift is never dropped by a full queue.
- **Clear mobs clears the whole world, and join bats (ChunkChange 2.6.39, owner 2026-12-23).** CLEAR MOBS now removes every hostile mob in every dimension (it was 48 blocks around the streamer), but never Goku, the Wither Storm, Jenny, a boss, the Wither, the Ender Dragon or a Warden (their tags, their own mod's mob types, or a vanilla boss). New event `join_bat`: a viewer who joins the LIVE gets a bat with their name above its head next to the streamer; one bat per viewer (joining again moves theirs), at most 30 in the world (the oldest flies off), never an alert. Real-server test: 5 zombies and a blaze in the Nether removed; Warden, Wither, Ender Dragon, cows, join bats, Goku (22 parts) and a Wither Storm kept; 37 joins left exactly 30 bats.
- **Twerk Wheel and Orbital Strike in every AnyChunk game (ChunkChange 2.6.36, WorldRegen 1.1.11).** Two new gift mods ship with AnyChunk, ANYCHUNK: RANDOM VOTE, ONE BLOCK FROM DEATH and Mob Spawn Legends (server and player, through the launcher). `twerk` makes a player twerk to a 7.8 s song; `orbital_strike` (mythic) is a satellite cutscene that erases the land within 32 chunks around the player and leaves them on an obsidian platform. On a server it never deletes the world. The RNG wheel gets a TWERK slot (6%) and an ORBITAL STRIKE slot (0.1%) only when the mod is installed, added once to existing configs (`addonSlots`); the big four stay at 1% each and the admin sword at 0.1%. `stopall` cancels a strike countdown and ends a twerk; `/l`, `/L`, the portal and every new run end both before players move. Orbital Strike is shipped as 1.0.1: two on-screen test-mode lines removed, and its far-chunk loader now loads one 17x17 batch at a time instead of ~6,000 chunks at once (each batch starts when the last is in; same land, about the same time).
- **No more watchdog crash during an Orbital Strike (WorldRegen 1.1.11, ChunkChange 2.6.36).** While a strike loaded its ~6,000 chunks, anything that loaded a chunk on the server thread waited behind all of them; after `/l` the next-area search and the stronghold tracker froze the server for 60 s and the watchdog shut it down. The next-area search now reads biomes from the generator and asks for its chunk with a ticket (never waits), and the stronghold tracker finds the stronghold from the ring positions (what an Eye of Ender points to) and reads the portal room once its chunk is in. Real-server test (RANDOM VOTE, AnyChunk, Mob Spawn): twerk, `/l`, a strike right after, `/l` mid-strike, a second strike, more `/l` and long teleports mid-strike: no crash, every run started, the End was new each round.
- **Turtle eggs (ChunkChange 2.6.35).** Chat can vote Turtle Egg, and a new gift event `turtle_egg_chunk` ("{USER} FILLED YOUR CHUNK WITH TURTLE EGGS!") turns every block of the streamer's chunk into turtle eggs (4 per block), like the bedrock chunk: air, lava, cobwebs and the cells players stand in stay as they are. The eggs never hatch there (they need sand). In the launcher it is the TURTLE EGG CHUNK gift action (AnyChunk and RANDOM VOTE), free to assign; no gift changed.
- **Plants and falling blocks can never be spawned (ChunkChange 2.6.34).** Resin clump is blacklisted like firefly bush (it crashed the server). Every plant (flowers, grass, ferns, saplings, crops, mushrooms, vines, kelp, cactus, sugar cane, bamboo, sweet berries, glow lichen, cave and dripleaf plants) and every block that falls or drops (sand, gravel, anvils, concrete powder, pointed dripstone, dragon eggs) is refused in code whatever the config says: out of the vote pool, out of chat votes, manual swaps, the dashboard and chunk swaps. Older configs get resin clump once (configVersion 6). The anvil disaster and nuke craters are unchanged.
- **Busy LIVE fixes (ChunkChange 2.6.33, perf audit 2026-12-19).** (1) Every RCON command gets its own reply: vanilla shared one reply buffer between all RCON connections, so with the launcher's parallel chat votes 13-19% of replies at 50-100 events/s named another viewer or carried another command's error (valid gifts were logged as failed, and a reply with someone else's "No player was found" made the launcher hold and resend a gift). Now 0 wrong replies at up to 1000 events/s. (2) A gift a viewer paid for is never dropped from the event queue for waiting too long or a full queue (it waited out a 2-minute pause or the death screen and vanished; in a gift storm the queue passed 200 and the rest were dropped); it still keeps the 8/s pace. (3) Chat that is not a block is not a vote: "make it rain" voted Brain Coral Block (a word inside another word), "blocks"/"/blocks" voted Note Block, and "/pearl" voted Pearlescent Froglight (chat commands only vote with an exact block name).
- **Firefly bush is blacklisted (ChunkChange 2.6.32).** A chunk filled with firefly bushes crashed the server and every player. `minecraft:firefly_bush` is now on the default blacklist, can never be typed into a chunk whatever the config says, and is added once to every existing server config (configVersion 5).
- **Blacklisted blocks can never be typed into a chunk (2.6.31).** The owner's 72-block blacklist (air types, lava, cobweb, barrier, portals, powder snow, chorus, TNT, kelp, vines, glow lichen, sculk vein, every fence and fence gate, iron/copper bars, glass panes, lightning rods, walls) is now the default on every server, and older configs get it merged in once (configVersion 4; a streamer's own entries stay). Every wall, bar, pane, fence and lightning rod variant and the hard list are also refused in code, whatever the config says. The check covers chat votes, `/chunkchange manual`, the dashboard swap, `swap_chunk` and the Floor Is Lava block.
- **A new run (/l) ends the old run's effects (2.6.30).** WorldRegen 1.1.8 calls ChunkChange before anyone is moved: running disasters and cinematics end, saved camera views are forgotten (also for offline players), event mobs go, and chunk jobs and jails of the old area are cancelled. Voting keeps running and queued gifts stay queued. Before, a nuke camera that ended after /l teleported the player back to the old crater in spectator mode, and every gift after that was skipped.
- **The dashboard NEW RUN button says what it does (2.6.30).** It starts the next run instantly (`/l`): the old text said it kicks everyone and restarts the server for 15 seconds, which it has not done since WorldRegen 1.1.
- **God kit heals and equips its totem; Feather Falling boots (2.6.29).** The God kit now heals you to full health and puts its Totem of Undying straight into your off hand (an off-hand item moves to your inventory; if you already hold a totem the spare goes in with the kit). God kit and Heart Me kit boots now have Feather Falling III.
- **TNT and a lighter in the kits (2.6.28).** The God kit and the Heart Me kit now also give a stack of TNT (64) and a flint and steel.
- **Glass panes and fences are never votable (2.6.28).** Every glass pane, fence and fence gate is left out of the chat vote pool automatically. The "worst blocks" (magma, water, sponge) stay votable.
- **Every chat comment shows on the LIVE chat phone (2.6.19).** A chat vote from the launcher (`chunkchange vote <viewer> <comment>`) now also puts the comment on the phone. Launcher setups saved before the "any chat → phone chats" trigger existed only sent the vote, so the phone stayed on "Waiting for chat". When both routes arrive, the comment is shown once.
- **Gifts come only from the launcher now (2.6.18).** The old TikFinity socket client, its settings (`tikfinityEnabled`, `tikfinityUrl`), the "TikFinity offline" phone banner and the dashboard pill are gone. TikTok LIVE gifts reach the game through the LeveL Up Legends launcher over RCON (see docs/GIFT_COMMANDS.md); every command it sends was checked on a server.
- **Stronghold step switches at 5 m (2.6.17).** Within 5 metres of the stronghold (flat distance) "STRONGHOLD NEARBY" turns straight into "FIND THE PORTAL ROOM" with the metres up/down, instead of waiting until you stand inside its bounds. It stays on that step until you are 40 m away; players within 48 m are updated every 4 ticks instead of every 40.
- **Nothing stacks over the stronghold tracker any more (2.6.16).** The tracker reports its box each frame; username alerts and a top-centre RNG reel keep clear of it (an RNG reel moved under it shrinks to stay above the crosshair), and boss bars (nuke, Wither Storm, Black Hole, withers) push the tracker down one row per bar instead of being covered.
- **LIVE chat phone = the FREEFALL dropper phone (2.6.15).** Full history (the server keeps 200 lines and sends them on join, the phone keeps 300), chat, gift ("✦ user sent Gift xN (coins)") and follow lines, the mouse wheel scrolls the chat while the phone is out, middle mouse frees the cursor to drag the text or its scrollbar, a scrollbar, "N new ↓" while scrolled up, and the dropper's LIVE CHAT header and hint line. Replaces the pause button (M) and the click screen (I). Older clients still get chat lines (chunkchange:phone_chat).
- **Up / down arrows move both hands with the phone**: the left arm and phone, and the right (main) hand with whatever it holds, (hold; saved in chunkchange-client.json as phoneOffsetY, -0.45 to 0.45 of the screen height).
- **Fixed: clear chunk lost to a vote result.** A new chunk job drops any older job for the same chunk, so a vote round that ended right after a Clear Chunk replaced the clear and it never happened. Now, while a clear is queued and for 2 seconds after it finishes, a vote result that lands on that chunk re-queues the clear right behind it, so the chunk always ends up cleared. Other events and other chunks are unchanged.

## 2.6.0+1.21.10 — Native Fabric effects engine + cinematic NUKE (NukeStrike port)
- NukeStrike 1.2.0 rebuilt as native Fabric code inside ChunkChange (no Paper plugin needed): straight-down missile with exhaust, whistle, raid horn and boss bar; chase camera that hands the first-person view back ~1 block above the target's head; lightning flash, fireball, shockwave rings, blast damage + knockback + fire, burning debris, crater to the world floor with scorched lining, lava core and burning rim, mushroom cloud.
- Replaces the old simple "nuke" disaster. LEGENDARY RNG, TikTok gifts, combos, sequences and the dashboard all fire the cinematic nuke through the same "nuke" event.
- New commands: /nuke, /nuke test [player], /nuke <player> [radius] [label], /nuke status, /nuke cancel, /nuke reload, /nuke undo [strike].
- New config: config/chunkchange-effects.json (validated and clamped on load).
- Reusable effects engine (com.chunkchange.effects) for future meteors, black holes, tornadoes: shared per-tick block budget (count + milliseconds), cooldowns, concurrency limit, emergency stop, shutdown cleanup, crash cleanup of leftover entities, server-side cinematic camera, display models, debris, and an undo backup for every block changed.
- Safety: every changed block is written to config/chunkchange-effects/backups BEFORE it changes (crash-tolerant); /nuke undo restores it. Protected zones and unloaded chunks are never touched; containers are kept by default; camera state is saved to disk so players are always restored (quit, death, crash, /gamemode).
- Emergency stop also cancels cinematic effects and restores cameras.

## 2.5.0+1.21.10 — LEGENDARY RNG premium: case-opening sound, rarity tiers, 15 new outcomes
**Sound (CS:GO-inspired, built only from vanilla Minecraft sounds):**
- One mechanical click each time an item's centre crosses the marker, so the click rate follows the reel's real speed. When several items cross in one frame at top speed they merge into one click.
- Slight random pitch on each click, with the XP ding still layered quietly underneath.
- Rising suspense notes on the last 5 items before the stop.
- A lock click when the reel stops.
- Extra stingers for LEGENDARY (totem) and MYTHIC (dragon growl) results.
- Each outcome can have its own reveal sound.
- Separate volumes for tick, XP layer, suspense, lock and reveal, all scaled by the master volume.

**Wheel:**
- Rarity strip on every tile (COMMON, UNCOMMON, RARE, LEGENDARY, MYTHIC). Rarity is set per outcome or worked out from the real odds, so the colours never misrepresent chances.
- RARE and higher tiles get an animated border.
- The centre marker glows and pulses during the final slowdown.
- The default position is 75 px from the top.

**Rare reveals (LEGENDARY / MYTHIC):** a big centred icon, a moving rarity border around the panel, a stronger flash, double particles and 1.5 s of extra reveal time. Normal results stay quick.

**Viewer line:** the reel shows "— @username —" under the title, and the result line reads "@USERNAME UNLEASHED A WARDEN!" (editable per outcome). LEGENDARY and MYTHIC rolls are also announced in chat to everyone.

**15 new outcomes** (37 in total, still exactly 70% chaos / 30% helpful):
- Delete 9 Chunks (reuses the existing 3×3 clear)
- Wither Storm (mythic)
- Goku (mythic)
- Black Hole
- Meteor Strike (reuses Meteor Shower)
- Tornado
- Ender Dragon
- Floor Is Lava
- 100 Creepers (reuses Creeper Avalanche, spread over 10 s)
- Reverse Gravity
- Random Teleport
- 50 Anvils
- Super Speed
- God Mode
- Time Rewind

**Reduced scope, stated honestly (no custom models):**
- **Wither Storm:** a vanilla Wither scaled ×3 with 600 HP, plus a pulling vortex and lightning.
- **Goku:** a vanilla Husk body with a configurable name, gold armour and an aura. It "instant-transmissions" behind you and fires a charged energy beam that hits only what's on the beam line.
- **Ender Dragon:** a real dragon re-aimed at the player every 6 s.

**Limits and cleanup:**
- Only one boss can be active at a time (`maxActiveBosses`).
- Every boss is removed when its encounter ends, on emergency stop and on shutdown.
- Floor Is Lava never places spreading fluids, skips protected and unloaded blocks, and is journalled, so the ground is restored after a timer, a stop, a crash or a restart.

**Config upgrade:** older RNG configs are upgraded automatically. Existing weights are multiplied by 10, so your custom weights are kept, and the 15 new outcomes are added once.

## 2.4.0+1.21.10 — RNG wheel visibility + reliability
- **Root cause of the "invisible wheel" (from your logs):** during every RNG test (server log 19:27–19:37) the Minecraft client did NOT have ChunkChange installed (client sessions at 19:36 loaded 4 mods, 19:46 loaded 83 mods without chunkchange; ChunkChange was only added at 19:51, after the RNG tests, when only voting was tried). The server can only draw the wheel on clients that have the mod, and it skipped them silently.
- **Never silent again:** a streamer joining without the client mod gets a red chat warning plus a server-log warning, and the server logs a warning whenever a spin can't be drawn on any screen.
- **Vanilla fallback for clients without the mod:** the reel cycles in the action bar (with the same easing and the server's real result), and the result appears as a title with "spun by @viewer". The full wheel still needs the client mod.
- **Late join / reconnect mid-spin:** the server re-sends the current spin with the elapsed time, so the wheel resumes at the right point.
- **Effects can't get stuck "pending":** a disabled effect, a crashing effect or an emergency stop now marks the spin failed or cancelled and tells the viewer. Effect crashes are caught and logged instead of breaking the tick.
- **"Random Disaster" from RNG** now uses the priority queue, so cooldowns can't drop the landed disaster.
- **Duplicate deliveries:** `msgid=` on `rng spin` / `chunkchange run` is de-duplicated for 10 minutes. Repeat gifts with new ids always spin.
- **Queue:** the RNG queue default goes from 10 to 50; anything beyond that is refused and reported, never silent.
- Client logs "Client mod active…" on join, and the first malformed RNG packet is logged.

## 2.3.0+1.21.10 — Universal paid-gift username alerts
- **Every paid action credits the real viewer on screen.** A holographic card shows the username, the action ("NOAH JUST NUKED YOU!"), an item icon, an event-specific animation and, optionally, the gift ("sent Galaxy x5 • 5000 ◆"). It is drawn as a HUD element after the RNG reel; it moves away from the reel, the vote panel and the crosshair, and it fits the 9:16 crop.
- **Central attribution system**: each real TikTok event is recorded once (id, username, nickname, gift, count, diamond value, message id) in a bounded ledger and an append-only log. The id travels with the event through the queue, sequences, apocalypse steps, roulette, combos and RNG effects, so a newer donor is never credited for an older event. Future events are covered automatically (fallback template).
- **Never invented**: the username only comes from the event. A real event with no sender shows **VIEWER** and logs a warning. Input is sanitised: Unicode normalised; § colour codes, control, format and private-use characters removed; length limited; leading @ stripped. Internal keys can't be injected through commands.
- **Event animations**: Nuke (red nuclear), God Kit (gold legendary), Clear Inventory (glitch), Remove/Clear Chunk (crack and collapse), Lava Chunk (fire), Teleport to End (purple portal), Wardens (dark-blue sonic). Every other event has its own template, and anything new uses the default.
- **Queue**: alerts play one after another (2 on screen by default). Same sender + same action within 4 s → one card with "x3". Priority ordering, with high-value gifts first. "+N MORE INCOMING" counter. Display time shortens automatically when busy. Bounded waiting list: overflow goes to the compact feed and the log, never silently dropped. Failed actions show as failed. Alerts from the last 8 s are replayed to a client that reconnects; alerts are cleared on disconnect.
- **Gift commands**: `chunkchange run <event> {username} [gift= count= value=]`, `rng spin {username} [gift= value=]`, `chunkchange trigger gift {username} {count} {giftname} [value=]`. A missing sender is no longer silently renamed to "viewer".
- **Dashboard → USERNAME ALERTS**:
  - who gets alerts (paid on by default; free events off by default) and every look, timing and queue setting;
  - one sound per animation style, and a per-event message/style/colour/icon/priority editor;
  - an animated preview that uses clearly labelled **SAMPLE** names only, plus "Test in game (SAMPLE)" and "Clear screen";
  - a recent-alerts list with ok/failed status.
  The RNG preview also now says "SAMPLE_VIEWER (sample)".
- **Commands**: `/chunkchange alert test [n] | clear | on | off | reload`.
- **Fixed: infinite combo loop.** The apocalypse sequence completed the "Doomsday" combo, which started another apocalypse, endlessly. Events from sequences and combos no longer count toward combos, each combo now has a cooldown (60 s default), and combo results inherit the original viewer instead of being credited to "combo".

## 2.2.0+1.21.10 — LEGENDARY RNG on-screen overlay
- **LEGENDARY RNG**: animated slot-machine reel drawn as a HUD overlay in the Minecraft client (Fabric `HudElementRegistry`, real 1.21.10 `GuiGraphics`). No world build, no teleport, no input or camera changes.
  - The server picks the outcome **before** the animation (weighted, `SecureRandom`) and sends the whole reel; clients only animate it, so the reel always stops on the real result.
  - The effect fires **exactly once**, `fireDelaySeconds` into the reveal. It goes through a priority path that cooldowns, rate limits and expiry can't drop. If it still can't run (e.g. no living target), the failure is shown in the dashboard, the feed and streamer chat. It's never swapped for another result.
  - Bounded spin queue (consecutive gifts each get their own spin, one after another), global and per-viewer cooldowns, its own on/off switch and emergency stop. The main emergency stop also stops RNG.
  - Preview mode (`/rng preview [outcome]`, dashboard Preview) animates without running anything.
  - 22 default outcomes, 70% chaos / 30% helpful, with item icons; red = danger, green = helpful, gold = rare.
  - Visuals: fast start then smooth stop (4 selectable curves), center indicator, viewer name, chance %, reveal pulse, particles, flash, screen shake, tick/start/reveal sounds (vanilla sound ids, configurable). Position, scale, opacity, speed, cell count and size, and colours are all adjustable. It stays inside the TikTok 9:16 crop and moves away from the vote panel.
- **New helpful events**: `heal`, `give_item` (any item), `effect` (any potion effect), `invincibility`, `regeneration`, `protection`, `diamond_gear`, `clear_mobs`; plus `rng_spin` so any TikTok trigger mapping can start a spin.
- **Commands**: `/rng spin [viewer]`, `/rng preview [outcome]`, `/rng stop`, `/rng list` (exact %), `/rng enable|disable|reload`.
- **Dashboard**: LEGENDARY RNG card with live status and history (ok/failed with reason), Spin/Preview/Stop, outcome editor with **exact live probabilities** and the chaos/helpful split, add/remove outcomes, every look/timing/sound setting, and a local animated preview.
- **Vote HUD**: block icons for the leader and the top 5, share bars, countdown bar. It reports its position so the RNG overlay never overlaps it. Still off by default (`/chunkchange config hudenabled true`).

## 2.1.0+1.21.10 — Interactive game expansion
- **39 events**: 13 chunk events (clear, 3×3 clear, lava, water, TNT, cobweb, bedrock, random block, swap, shuffle, restore/undo, temporary prison, jail), 17 player events (inventory clear/kit/shuffle/drops, launch, lightning, blindness/slowness/levitation, Nether/End/random safe teleport, kill, hostile mobs, wardens, withers), 7 multi-tick disasters (meteor shower, creeper avalanche, mob tornado, gravity chaos, TNT rain, anvil rain, Fabric-side nuke), plus roulette and the apocalypse sequence.
- **TikTok triggers**: configurable gift / gift streak / like milestone / follow / share / chat / !command / join / subscribe mappings (no hard-coded gifts or prices); `chunkchange trigger` for RCON; optional direct event socket (removed in 2.6.18).
- **Chaos meter, weighted disaster roulette (manual or automatic), event combos, timed sequences, survival tracking** (deaths, streaks, survived disasters, challenges). Each has its own on/off switch.
- **Performance**: thread-safe bounded inbox → bounded pending queue; global events-per-second and per-tick limits; per-event cooldowns; at most one disaster at a time (configurable); disasters spread their spawns over ticks; all world edits on the server thread inside the existing per-tick budget; tracked event entities with lifetime and cap; crash-recovery journal for jails and prisons; no unexpected chunk generation.
- **Private dashboard v2**: dark UI, live push updates (Server-Sent Events), countdown, leading block, tallies, Start/Stop/Pause/Resume/Skip/Cancel, 4–30 s slider, manual block override, last chunk change, active disaster with progress, chaos meter, upcoming threats, live feed, gift and queue status, TPS/MSPT, per-event toggles, feature switches, trigger-mapping editor with a test simulator, JSON settings editor, configurable hotkeys, one-click emergency stop. Token-protected POST API with Host/Origin checks.
- **Voting**: default round is now **15 s**; pause/resume added. The **in-game vote HUD is off by default**.
- **Windows**: `START_CHUNKCHANGE.bat` (one click) and `OPEN_DASHBOARD.ps1` (bottom-left of the secondary monitor as an app window).

## 2.0.0+1.21.10 — Port from 26.2 to Minecraft Java 1.21.10

### Migration (build and API)
- **Target**: Minecraft 1.21.10, Java 21 (`options.release = 21`), `fabric.mod.json` now requires exactly `minecraft 1.21.10` and `java >=21`. Requiring an exact version is deliberate: 1.21.11 renamed core classes and would crash this jar.
- **Loom**: `net.fabricmc.fabric-loom` (non-remapping, for unobfuscated 26.x) → `net.fabricmc.fabric-loom-remap` 1.15-SNAPSHOT, because 1.21.10 is still obfuscated. Added `mappings loom.officialMojangMappings()` so the source keeps the same Mojang names the 26.2 code used.
- **Dependencies**: `implementation` → `modImplementation` (remapped). Fabric API `0.161.0+26.2` → `0.138.4+1.21.10`. Loader 0.18.4.
- **Renamed APIs fixed in source**:
  - `net.minecraft.resources.Identifier` → `ResourceLocation` (Mojang renamed it to Identifier in 1.21.11; 1.21.10 still uses ResourceLocation)
  - `GuiGraphicsExtractor` / `g.text(...)` → `GuiGraphics` / `g.drawString(...)` (HUD)
  - `PayloadTypeRegistry.clientboundPlay()` → `PayloadTypeRegistry.playS2C()`
  - `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)` → `source.hasPermission(2)` (1.21.10 uses integer permission levels)
  - `ServerGamePacketListenerImpl.teleport(...)` → `Entity.teleportTo(x, y, z)` (stable across versions)
- No mixins, access wideners or custom registries were involved, so there was nothing to remap there.
- **Gradle tests**: JUnit 5 unit tests now run as part of `gradlew build`.
- **Setup**: new `SETUP_SERVER.ps1` finds a real JDK (or downloads a portable Temurin 21), fixing the 26.2 kit's "full JDK 25 may be required" failure. It no longer hard-codes the Lunar Client JRE path.

### Streamer privacy (new)
- The vote panel is **streamer-only by default** (`panelMode: STREAMER_ONLY`). Non-streamers receive no vote data at all.
- Panel position is configurable with 6 anchors plus offsets. The default is the left side, vertically centred, so it stays clear of the chat box and hotbar.
- Local hide/show without affecting voting: `/ccpanel hide|show|toggle` (client-side), F1 also hides it.
- **Private dashboard**: a token-protected web page on 127.0.0.1 with the live tally and Start/Stop/Skip/Cancel/Reset buttons, for a monitor OBS doesn't capture.
- Public winner announcement is now opt-in (`announceWinner`, default off). TTS is unchanged and can be turned off per PC with `/cctts off`.
- Vanilla clients can join: packets are only sent to clients that have the mod (`ServerPlayNetworking.canSend`).

### Voting
- Round logic moved into a tested state machine (`VoteRound`). It guarantees no overlapping rounds (`start` is refused while running), one vote per viewer per round (case-insensitive), deterministic ties (first-voted option wins), and a timer that always resolves.
- Vote duration is **4–30 s**, validated in both config and command (was 1–3600). Default is 10 s; existing configs with 5 s keep working.
- New commands: `skip` (apply now), `cancel` (discard votes, restart timer), `status`, `votew` (weighted gift votes, capped by `maxVoteWeight`).
- Optional break between rounds (`intermissionSeconds`, 0–30, default 0 = original behaviour).
- If the winner can't be applied (target offline, dead or spectating, protected chunk, full queue), the round result is logged and skipped instead of failing.

### Safety and performance
- Chunk job queue is capped (`maxQueuedJobs`). Requests are refused when it's full instead of growing without limit. A newer request for the same chunk replaces the pending one.
- Per-tick block budget is configurable (`jobBudgetMs`, default 10 ms; was a fixed 20 ms).
- Chunk jobs never force-load or generate chunks. A job for an unloaded chunk is cancelled.
- Every player standing in a chunk being swapped keeps their feet and head space (before, only the target's position at queue time was kept).
- Dimension allow-list, world-border check, and protected zones (`/chunkchange protect add <radius>`).
- `manual` refuses air (use `clear9`), so a typo can't wipe a chunk down through bedrock.
- Jail never overwrites block entities (chest contents can't be restored), is capped at `maxJailSeconds`, nobody can break a cage, and the cage is removed immediately if the jailed player dies. The target is dismounted before being caged.
- Per-event cooldowns and on/off switches (`event`, `cooldown` commands).
- `reset` emergency command: stops voting, cancels all chunk jobs, frees all jails.
- Every tick subsystem is isolated. An exception is logged and that job or round is dropped instead of crashing the server.
- All state is fully reset on server start and stop, so no stale timers or jobs carry across singleplayer world switches.
- Config is validated and auto-repaired on load. Saves are atomic, and an invalid file is backed up as `.broken`.

### Permissions and logging
- Gameplay commands need level 2. Config, reset, streamer, protect, event, cooldown, reload and blacklist clear need level 3. RCON (the launcher) is level 4.
- Command feedback is never broadcast to other ops' chat.
- Start/stop/skip/cancel/reset, round results, manual swaps, clear9, jails, config changes and errors are written to the server log with who triggered them.
- TikTok names used in jail messages are sanitised (control and formatting characters stripped, 32 characters max).

### Unchanged
- Fuzzy block matcher (aliases, typo tolerance, noise filter) and the votable block pool rules.
- Chunk swap behaviour: the whole column is replaced, end portals are kept, lava and cobwebs are kept for swaps, iron cage jail, clear9 keeps the bedrock floor outside the End.
- TTS via the OS voice (sanitised, max 3 queued).
- All original commands and config keys.
