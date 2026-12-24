# Legend Cinema: the gift movies

One Fabric mod (1.21.10) that plays our full-screen 3D gift movies. It is nested in the jar of AnyChunk, Mob Spawn, One Block and
RANDOM VOTE (JENNY MOD gets it with AnyChunk's jar), so nobody installs it by hand.

| movie | gift | length |
|---|---|---|
| `nuke` | Nuke: the MR. BEAST knock-off hosts his live show, "I bought a nuke!", the giant button; high up it coughs three times and dies, "Uh oh.", and comes down miles away, on the player | 40 beats, 17 s |
| `nuke_quick` | another nuke within a short time | 20 beats, 8.6 s |
| `moon` | Nuke, another one: the rocket man rides to the moon, hits the firmament and comes back down with the bomb | 48 beats, 20.6 s |
| `moon_quick` | the same again within a short time | 20 beats, 8.6 s |
| `elf_nuke` | Nuke: the streamer knocks over the elf's tower of presents. Red face, steam, "You're on the naughty list!", and the biggest present is a candy bomb he rides, past Santa, to the player's house | 40 beats, 17 s |
| `gold` | Nuke: the streamer takes a coin at the end of the rainbow. "Gimme yer gold!", a tug of war, gulp; the leprechaun's pot has engines and the rainbow ends at the player's house | 40 beats, 17 s |
| `elf_nuke_quick`, `gold_quick` | the same again within a short time | 20 beats, 8.6 s |
| `god_kit` | God Kit: the suit-up; the kit is given on the white flash (beat 15) | 18 beats |
| `elf` | Clear Inventory: an elf says "Give me that!", rips off helmet, chest, legs and boots, shakes the bag empty, "You don't need this!"; everything is gone at beat 14 | 18 beats, 7.7 s |
| `elf_zip` | Clear Inventory, the quick one, in the player's own view: "Your stuff is trash! I'll take that! Bye, loser!", everything into his sack; gone at beat 6 | 8 beats, 3.4 s |
| `dragon` | Clear Inventory, the big one: a dragon lands, sniffs, roars, breathes in the armour and the bag (seen from inside its mouth), gulps and burps fire; gone at beat 17, one boot comes back | 24 beats, 10.3 s |
| `santa`, `santa_hop` | Teleport to End, one of two: with the host, who kicks a brick of cash and shouts "Eliminated!" (30 beats) or the hop with Jenny (18); the player is moved three beats before the end | 13 s, 7.7 s |
| `jail` | Jail: caught with a sack, "You're busted! Say cheese!", three photographs, the cell comes down, "Bye, loser!"; the real cage is built at beat 15 | 18 beats, 7.7 s |
| `nether` | Teleport to Nether: Santa, "You're on the naughty list!", the lever, the trapdoor, the long way down, "Welcome to the Nether!" and a trident; the player is moved at beat 15 | 18 beats, 7.7 s |

- **Which one plays** is random, but never the one this player saw last (`LegendCinema.pick`). For a test: `/cinema next moon|classic|elf_nuke|gold|elf|elf_zip|dragon`.
- **Preview:** `/cinema <movie> [player]`, `/cinema stop`. Pictures only: no bomb, no kit, no End.
- **For the games:** `LegendCinema.nuke / blast / cancel / godKit / santa / clearInventory / jail / nether`. Each says no when the player's game cannot show the movie; then the game does what it did before.
- **Time:** 140 BPM, 1 beat = 0.42857 s. The picture follows the sound card's own clock. The plans are in `*Movie.java`, the sound plan in `assets-src/score.mjs`.
- **Never** change a beat in only one of the two: the button, the coughs and every kick start within a few milliseconds of their picture.
- **New jar for the games:** `gradlew remapJar`, copy `build/libs/legendcinema-fabric-*.jar` to each game's `libs/legendcinema-<version>.jar`, build the game.
  Build with no `--refresh-dependencies`: with JDK 21 it leaves a Minecraft jar without client classes in the shared cache (repair: `J:/anymob`, JDK 25, `gradlew compileJava --refresh-dependencies`).
- **Sound:** `node assets-src/score.mjs [movie]`. The songs are in `assets-src/songs.json` (BioSim Engine's beat maker and Suno Pro songs from the owner's library).
  The streamer speaks in the studio's Zane voice (`assets-src/voice/zane`, made with `C:/lul-tools/scripts/voice`; owner: always). The host (`beast_*` models, "MR. BEAST" on his shirt, front and back; he replaced Speedy on 2026-12-24) is a cartoon knock-off, and his lines are a stock voice (Kokoro's `am_puck`, Apache-2.0) made louder and higher. It is nobody's cloned voice; keep it that way unless there is written permission.
- **The elf** is Candy Factory Legends' green elf worker (our own model), packed by `assets-src/pack_elf.py` (Blender) into `mesh/elf.elf`. He takes the armour the player really wears (iron when they wear none) and what is really in their bag.
  **The leprechaun** is the same sculpt with a hat, a beard and a coat (`KIND=leprechaun`, same script). Angry = `rage` (red face) and `steam`. His voice is Kokoro's `bm_george`, the elf's `af_bella`, both sped up: a line needs about 0.7 s or nobody understands it.
- **Size:** JENNY MOD's jar may unpack to 100 MB at most (launcher). The models are packed (`assets-src/lcm.mjs`, half the size, every one read back and compared), which left about 7 MB in 2026-12. Check with `unzip -l` before shipping.
- **Tests:** `gradlew runClientGameTest` with FILM_SHOTS, FILM_FOV (field of view), FILM_RUN, FILM_EDGE, FILM_GAME, FILM_BAG (Clear Inventory on a real server) or FILM_JAIL (jail, lava and web chunks on a real server) (see `src/gametest`).
