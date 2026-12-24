package com.legendcinema.film;

import com.legendcinema.LegendCinema;
import com.legendcinema.client.CineClient;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.nio.file.Path;

/** A whole game (its shipped jar, FILM_MODS) with its own gift commands: FILM_GAME = the word its commands start with. The gifts must play and then really happen. */
final class Games {
    private static final String word = System.getenv().getOrDefault("FILM_WORD", "run");      // Mob Spawn and One Block say "event" (their "run" is for mobs)
    private static int bad;
    private static void check(String what, boolean ok) { if (!ok) bad++; LegendCinema.LOG.info("[GAME] {} {}", ok ? "PASS" : "FAIL", what); }
    private static ServerPlayer p(MinecraftServer s) { return s.getPlayerList().getPlayers().getFirst(); }
    private static boolean plays(ClientGameTestContext ctx, String id, int ticks) { for (int i = 0; i < ticks; i++) { if (id.equals(ctx.computeOnClient(c -> CineClient.now()))) return true; ctx.waitTick(); } return false; }
    private static boolean ends(ClientGameTestContext ctx) { for (int i = 0; i < 1400; i++) { if (!ctx.computeOnClient(c -> CineClient.playing())) return true; ctx.waitTick(); } return false; }
    private static int kit(TestSingleplayerContext sp) { return sp.getServer().computeOnServer(s -> { int n = 0; var inv = p(s).getInventory(); for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(Items.NETHERITE_SWORD) || inv.getItem(i).is(Items.NETHERITE_CHESTPLATE)) n++; return n; }); }

    static void run(ClientGameTestContext ctx, TestSingleplayerContext sp, Path out, String root, boolean island) {
        ctx.runOnClient(c -> { if (c.screen != null) { LegendCinema.LOG.info("[GAME] closing {}", c.screen.getTitle().getString()); c.setScreen(null); } });      // the Wither Storm's resource pack question pauses a single-player world
        ctx.waitTicks(10); sp.getServer().runCommand("gamerule doMobSpawning false"); sp.getServer().runCommand(root + " start"); ctx.waitTicks(100); FilmTest.shot(ctx, out, "game_0_start");
        if ("end".equals(System.getenv("FILM_KIT"))) {     // both rides to the End, for real
            for (String way : new String[]{"hop", "short"}) { String id = way.equals("hop") ? "santa_hop" : "santa"; check("it has its sound: " + id, ctx.computeOnClient(c -> c.getSoundManager().getSoundEvent(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("legendcinema", id)) != null));
                sp.getServer().runCommand("cinema next " + way); sp.getServer().runCommand(root + " " + word + " tp_end viewer=TestViewer"); check(way + ": Santa comes", plays(ctx, id, 200)); ctx.waitFor(c -> CineClient.beat() > 6.2 || !CineClient.playing(), 800); FilmTest.shot(ctx, out, way + "_1"); check(way + " ends", ends(ctx)); for (int k = 0; k < 300 && sp.getServer().computeOnServer(s -> p(s).level().dimension() != Level.END); k++) ctx.waitTick(); ctx.waitTicks(40);
                check("the player is in the End", sp.getServer().computeOnServer(s -> p(s).level().dimension() == Level.END)); check("and alive on the ground", sp.getServer().computeOnServer(s -> p(s).isAlive() && p(s).getY() > 20)); FilmTest.shot(ctx, out, way + "_2_end");
                sp.getServer().runCommand("execute in minecraft:overworld run tp @p 0 120 0"); sp.getServer().runCommand("effect give @p minecraft:slow_falling 20 1 true"); ctx.waitTicks(100); }
            LegendCinema.LOG.info("[GAME] finished {}, {} failed", root, bad); return; }
        if ("nuke".equals(System.getenv("FILM_KIT"))) {     // a nuke that kills the player and so ends the round in the same moment
            for (int n = 0; n < 2; n++) { if (System.getenv("FILM_NEXT") != null) sp.getServer().runCommand("cinema next " + System.getenv("FILM_NEXT").split(" ")[n]); sp.getServer().runCommand("gamemode survival @a"); ctx.waitTicks(20); sp.getServer().runCommand(root + " " + word + " nuke viewer=TestViewer"); boolean on = false; for (int k = 0; k < 500 && !on; k++) { on = ctx.computeOnClient(c -> CineClient.playing()); ctx.waitTick(); } check("nuke " + (n + 1) + ": the movie plays", on); ends(ctx); ctx.waitTicks(40); check("it killed the player", sp.getServer().computeOnServer(s -> !p(s).isAlive() || p(s).getHealth() < 20 || p(s).tickCount < 80));
                ctx.runOnClient(c -> { if (c.player != null && c.player.isDeadOrDying()) c.player.respawn(); }); ctx.waitTicks(160); int t0 = sp.getServer().computeOnServer(s -> s.getTickCount()); ctx.waitTicks(20); check("the server still runs", sp.getServer().computeOnServer(s -> s.getTickCount()) > t0); }
            LegendCinema.LOG.info("[GAME] finished {}, {} failed", root, bad); return; }
        // GOD KIT
        int before = kit(sp); sp.getServer().runCommand(root + " " + word + " god_kit viewer=TestViewer"); check("god kit: the movie plays", plays(ctx, "god_kit", 200)); check("no kit before the flash", kit(sp) == before); ctx.waitFor(c -> CineClient.beat() > 12.4 || !CineClient.playing(), 800); FilmTest.shot(ctx, out, "game_1_kit"); ends(ctx); for (int k = 0; k < 300 && kit(sp) == before; k++) ctx.waitTick();     // the server may be a little behind the picture
        int got = kit(sp); check("the kit is there afterwards (" + before + " -> " + got + ")", got > before); ctx.waitTicks(30); check("and only once", kit(sp) == got); FilmTest.shot(ctx, out, "game_2_after_kit");
        for (String how : new String[]{"kill @a", "clear @a", "kill @a"}) {     // not wearing a kit: the movie, every time
            sp.getServer().runCommand(how); ctx.waitTicks(20); ctx.runOnClient(c -> { if (c.player != null && c.player.isDeadOrDying()) c.player.respawn(); }); ctx.waitTicks(40); check("no kit after " + how, kit(sp) == 0);
            sp.getServer().runCommand(root + " " + word + " god_kit viewer=Again"); check("then the movie plays again", plays(ctx, "god_kit", 200)); ends(ctx); for (int k = 0; k < 300 && kit(sp) == 0; k++) ctx.waitTick(); check("and the kit is there", kit(sp) > 0); }
        if (System.getenv("FILM_KIT") != null) { LegendCinema.LOG.info("[GAME] finished {}, {} failed", root, bad); return; }
        // SANTA
        if (!island) {
            sp.getServer().runCommand(root + " " + word + " tp_end viewer=TestViewer"); check("end: Santa comes", plays(ctx, "santa", 200)); ctx.waitFor(c -> CineClient.beat() > 13.2 || !CineClient.playing(), 800); FilmTest.shot(ctx, out, "game_3_santa"); check("santa ends", ends(ctx)); for (int k = 0; k < 300 && sp.getServer().computeOnServer(s -> p(s).level().dimension() != Level.END); k++) ctx.waitTick(); ctx.waitTicks(40);
            check("the player is in the End", sp.getServer().computeOnServer(s -> p(s).level().dimension() == Level.END)); check("and alive on the ground", sp.getServer().computeOnServer(s -> p(s).isAlive() && p(s).getY() > 20)); FilmTest.shot(ctx, out, "game_4_end");
            sp.getServer().runCommand("execute in minecraft:overworld run tp @p 0 120 0"); if (System.getenv("FILM_LAND") != null) { ctx.waitTicks(10); sp.getServer().runCommand("execute in minecraft:overworld run spreadplayers " + System.getenv("FILM_LAND") + " 0 400 false @p"); ctx.waitTicks(200); } ctx.waitTicks(20); sp.getServer().runCommand("effect give @p minecraft:slow_falling 20 1 true"); ctx.waitTicks(100);
        }
        // NUKE
        sp.getServer().runCommand("gamemode survival @a"); BlockPos at = sp.getServer().computeOnServer(s -> p(s).blockPosition()); int solid = solid(sp, at), stonesBefore = rubble(sp, at, island); String dim = sp.getServer().computeOnServer(s -> p(s).level().dimension().location().toString()); float hp = sp.getServer().computeOnServer(s -> p(s).getHealth());
        sp.getServer().runCommand("cinema next classic"); sp.getServer().runCommand(root + " " + word + " nuke viewer=TestViewer"); check("nuke: the movie plays", plays(ctx, "nuke", 200)); ctx.waitFor(c -> CineClient.beat() > 38.2 || !CineClient.playing(), 1200); FilmTest.shot(ctx, out, "game_5_nuke"); check("nuke ends", ends(ctx)); for (int k = 0; k < 4; k++) { ctx.waitTicks(k == 0 ? 6 : 30); FilmTest.shot(ctx, out, "game_6_blast" + k); }
        ctx.waitTicks(60); int left = solid(sp, at); if (!island) check("there is a crater (" + solid + " -> " + left + " blocks)", left < solid * .8); LegendCinema.LOG.info("[GAME] health {} -> {}, alive {}", hp, sp.getServer().computeOnServer(s -> p(s).getHealth()), sp.getServer().computeOnServer(s -> p(s).isAlive()));
        // the ruins: rubble all over the land round the crater, and it stays
        ctx.runOnClient(c -> { if (c.player != null && c.player.isDeadOrDying()) c.player.respawn(); }); ctx.waitTicks(20); int stones = rubble(sp, at, island) - stonesBefore; check("rubble lies round the crater (" + stones + " blocks more than before)", stones > (island ? 40 : 400)); sp.getServer().runCommand("gamemode spectator @a");
        double[][] V = island ? new double[][]{{0, 40, 50, 180, 40}, {30, 14, 30, 135, 25}, {20, 8, 0, 90, 15}} : new double[][]{{0, 46, 105, 180, 30}, {62, 9, 62, 135, 12}, {48, 3.5, 0, 90, 4}}; for (int k = 0; k < 3; k++) { double[] v = V[k]; int g = sp.getServer().computeOnServer(s -> level(s, dim).getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, at.getX() + (int) v[0], at.getZ() + (int) v[2])); sp.getServer().runCommand("execute in " + dim + " run tp @p " + (at.getX() + v[0]) + " " + (k == 0 ? at.getY() + v[1] : Math.max(g, k == 2 ? 0 : at.getY() - 5) + v[1]) + " " + (at.getZ() + v[2]) + " " + v[3] + " " + v[4]); ctx.waitTicks(50); FilmTest.shot(ctx, out, "game_6_ruins" + k); }
        ctx.waitTicks(100); check("and is still there later", rubble(sp, at, island) - stonesBefore > stones * .8); sp.getServer().runCommand("gamemode survival @a");
        ctx.runOnClient(c -> { if (c.player != null && c.player.isDeadOrDying()) c.player.respawn(); }); ctx.waitTicks(60); sp.getServer().runCommand("nuke cancel"); ctx.waitTicks(20);
        // a second one soon after is the short one; an admin can call it off
        sp.getServer().runCommand(root + " " + word + " nuke viewer=TestViewer"); boolean quick = plays(ctx, "nuke_quick", 300); check("a second nuke is the short one (" + ctx.computeOnClient(c -> CineClient.now()) + ")", quick); ctx.waitTicks(20); sp.getServer().runCommand("nuke cancel"); ctx.waitTicks(10); check("/nuke cancel ends its movie", !ctx.computeOnClient(c -> CineClient.playing()));
        ctx.waitTicks(40); check("the game still runs", sp.getServer().computeOnServer(s -> p(s) != null)); FilmTest.shot(ctx, out, "game_7_last"); LegendCinema.LOG.info("[GAME] finished {}, {} failed", root, bad);
    }
    /** blocks no meadow has, on top of the ground outside the crater */
    private static int rubble(TestSingleplayerContext sp, BlockPos at, boolean island) { return sp.getServer().computeOnServer(s -> { int n = 0; var l = island ? p(s).level() : s.overworld(); for (int x = -100; x <= 100; x++) for (int z = -100; z <= 100; z++) { double d = Math.sqrt(x * x + z * z); if (d < (island ? 4 : 46) || d > 100) continue; int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, at.getX() + x, at.getZ() + z) - 1; var b = l.getBlockState(new BlockPos(at.getX() + x, y, at.getZ() + z)).getBlock(); if (b == net.minecraft.world.level.block.Blocks.BLACKSTONE || b == net.minecraft.world.level.block.Blocks.COBBLED_DEEPSLATE || b == net.minecraft.world.level.block.Blocks.COBBLESTONE || b == net.minecraft.world.level.block.Blocks.BASALT || b == net.minecraft.world.level.block.Blocks.MAGMA_BLOCK || b == net.minecraft.world.level.block.Blocks.TUFF || b == net.minecraft.world.level.block.Blocks.NETHERRACK || b == net.minecraft.world.level.block.Blocks.BLACKSTONE_SLAB || b == net.minecraft.world.level.block.Blocks.COBBLED_DEEPSLATE_SLAB || b == net.minecraft.world.level.block.Blocks.COBBLESTONE_SLAB) n++; } return n; }); }
    private static net.minecraft.server.level.ServerLevel level(net.minecraft.server.MinecraftServer s, String dim) { for (var l : s.getAllLevels()) if (l.dimension().location().toString().equals(dim)) return l; return s.overworld(); }
    private static int solid(TestSingleplayerContext sp, BlockPos at) { return sp.getServer().computeOnServer(s -> { int n = 0; var l = p(s).level(); for (BlockPos q : BlockPos.betweenClosed(at.offset(-8, -8, -8), at.offset(8, 0, 8))) if (!l.getBlockState(q).isAir()) n++; return n; }); }
}
