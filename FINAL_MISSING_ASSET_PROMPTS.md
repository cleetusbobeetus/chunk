# FINAL MISSING ASSET PROMPTS — ChunkChange

## What was checked

- Every asset path referenced by the mod: `src/main/resources/assets/chunkchange/` (dashboard.html, the new
  `font/legendary.ttf` and `font/legendary.json`), the overlay code (`client/`), and the bundled companion mods' resources.
- No broken asset reference was found. The only resource the mod loads at runtime by path is `dashboard.html`, which exists.
- The font `chunkchange:legendary` is bundled and packaged (`build/resources/main/assets/chunkchange/font/`).

## Required assets

**None are required to run the mod.** Nothing in the code falls back to a placeholder for a missing production asset.

## Optional assets (not blocking; no placeholder is used today)

| Asset | Exact filename | Destination | Format | Spec | Gameplay use | Priority | Integration |
|---|---|---|---|---|---|---|---|
| Stone-font title card for the dashboard | `legendary_title.png` (optional) | `src/main/resources/assets/chunkchange/` | PNG, RGBA | 512×128 | Dashboard header art | Low | Reference from dashboard.html; not needed, the header is text today |
| Black-hole disaster sound | `black_hole.ogg` | `src/main/resources/assets/chunkchange/sounds/` | OGG Vorbis, 44.1 kHz, mono | 4–6 s, low drone with inward pitch sweep | BLACK HOLE event, once the owner chooses to implement it | Medium (blocked on the owner decision in FINAL_PRODUCTION_AUDIT.md) | Register in the sound registry, play from the event on start |

## Prompt for the black-hole sound (only if the owner implements the event)

> A 5-second sound effect for a Minecraft-style event: a deep, low-frequency sub drone rising in pitch while a
> gravitational whoosh swirls inward, ending in a soft muted implosion. No speech, no music, no melody. Mono, 44.1 kHz,
> loop-free, fade out in the last 0.3 s. Dry, clean, no reverb tail longer than 0.2 s.

## Groups

- Image generation: the optional title card above (only if wanted).
- 3D models: none needed.
- Textures: none needed.
- Animations: none needed.
- Sound effects: `black_hole.ogg` (optional, conditional).
- Music: none needed.
- Cinematics: none needed.
