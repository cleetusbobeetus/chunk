# Orbital Strike 1.1.2 (1.1.1 with its music as .ogg; JENNY MOD only)

JENNY MOD packs this jar into its own, and with the 9.5 MB `music.wav` it unpacked to 108 MB: launchers refuse more than 100 MB.
Same mod as 1.1.1, same packets; the music is `music.ogg` (Vorbis quality 8, 1.4 MB), decoded while it plays by `OggMusic` with
the decoder Minecraft has (LWJGL stb). A player's own `config/orbitalstrike-music.wav` still works.

Build: ffmpeg `-c:a libvorbis -q:a 8`; compile `OggMusic.java` against lwjgl + lwjgl-stb 3.3.3; `OggPatch` on `client/StrikeMusic` and
`client/StrikeMusic$Player`; put them into a copy of the 1.1.1 jar without `music.wav`; version `1.1.2+1.21.10`.
sha256 2f1cc8b9d563b4e7fa86128cfd434f9cbe5f88896155445e11379cdc076803aa. The other four games can take it at their next Orbital Strike update.
