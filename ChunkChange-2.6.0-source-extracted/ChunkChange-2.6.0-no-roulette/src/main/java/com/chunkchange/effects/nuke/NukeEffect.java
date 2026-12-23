package com.chunkchange.effects.nuke;

import com.chunkchange.effects.CinematicEffect;
import com.chunkchange.effects.EffectEngine;
import com.chunkchange.effects.EffectRequest;
import com.chunkchange.effects.TickBudget;
import com.chunkchange.effects.camera.CameraSession;
import com.chunkchange.effects.camera.CameraMath;
import com.chunkchange.effects.fx.DebrisField;
import com.chunkchange.effects.fx.DisplayModel;
import com.chunkchange.effects.fx.Fx;
import com.chunkchange.effects.fx.FxEntities;
import com.chunkchange.effects.terrain.TerrainEditor;
import com.legendcinema.LegendCinema;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * NukeStrike 1.2.0 as a native Fabric effect: missile falls straight down with exhaust, whistle and boss bar,
 * chase camera hands the view back ~1 block above the target's head, then flash, fireball, shockwave rings,
 * blast damage/knockback, burning debris that comes down as rubble, crater and mushroom cloud.
 *
 * A streamer whose game has Legend Cinema sees the movie instead (Speedy, the button, the rocket, the ball from space): no
 * missile, camera or titles then, and everything below happens on the movie's last beat, exactly at the target.
 */
public final class NukeEffect implements CinematicEffect {
    static final List<DisplayModel.Part> MODEL = List.of(
            new DisplayModel.Part(Blocks.RED_CONCRETE.defaultBlockState(), 0.40f, 0.50f, 0.40f, 0.0f),     // tip
            new DisplayModel.Part(Blocks.RED_CONCRETE.defaultBlockState(), 0.80f, 0.70f, 0.80f, 0.4f),
            new DisplayModel.Part(Blocks.RED_CONCRETE.defaultBlockState(), 1.20f, 0.90f, 1.20f, 1.0f),     // nose cone
            new DisplayModel.Part(Blocks.WHITE_CONCRETE.defaultBlockState(), 1.50f, 3.20f, 1.50f, 1.8f),   // lower body
            new DisplayModel.Part(Blocks.YELLOW_CONCRETE.defaultBlockState(), 1.56f, 0.70f, 1.56f, 5.0f),  // hazard band
            new DisplayModel.Part(Blocks.WHITE_CONCRETE.defaultBlockState(), 1.50f, 3.00f, 1.50f, 5.7f),   // upper body
            new DisplayModel.Part(Blocks.GRAY_CONCRETE.defaultBlockState(), 1.10f, 0.60f, 1.10f, 8.7f),    // nozzle
            new DisplayModel.Part(Blocks.BLACK_CONCRETE.defaultBlockState(), 3.60f, 2.40f, 0.14f, 6.6f),   // fins X
            new DisplayModel.Part(Blocks.BLACK_CONCRETE.defaultBlockState(), 0.14f, 2.40f, 3.60f, 6.6f));  // fins Z
    static final float MODEL_LENGTH = 9.3f;
    private static final BlockState[] DEBRIS = {
            Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState(), Blocks.BASALT.defaultBlockState(),
            Blocks.NETHERRACK.defaultBlockState(), Blocks.COAL_BLOCK.defaultBlockState(), Blocks.STONE.defaultBlockState(),
            Blocks.DIRT.defaultBlockState()};

    private enum Phase { CINEMA, FLIGHT, BLAST, DONE }

    private record Task(long due, Runnable run) {}

    private final long id;
    private final EffectRequest req;
    private final NukeSettings s;
    private final ServerLevel level;
    private final Vec3 target;
    private final String label;
    private final Random rnd = new Random();
    private final DisplayModel missile;
    private final List<Task> tasks = new ArrayList<>();

    private Phase phase = Phase.FLIGHT;
    private LegendCinema.Show show;
    private Display.TextDisplay nameTag;
    private ServerBossEvent bossBar;
    private CameraSession camera;
    private NukeFlight flight;
    private Vec3 pivot;
    private final Vec3 dir = new Vec3(0, -1, 0);   // 1.2.0: always straight down
    private float spin;
    private int ticks;

    private TerrainEditor editor;
    private int changedBlocks; // kept after the editor closes, so /nuke status still reports it while the cloud rises
    private CraterCarver carver;
    private MushroomCloud cloud;
    private DebrisField debris;

    NukeEffect(long id, EffectRequest req, NukeSettings s) {
        this.id = id;
        this.req = req;
        this.s = s;
        this.level = req.level();
        this.target = req.target();
        this.label = req.label() == null ? "" : req.label();
        this.missile = new DisplayModel(MODEL, (float) s.missileScale());
    }

    @Override public String typeId() { return NukeType.ID; }

    @Override public long strikeId() { return id; }

    @Override public boolean editingTerrain() { return carver != null && !carver.done(); }

    @Override
    public String describe() {
        return switch (phase) {
            case CINEMA -> "movie playing (r=" + s.radius() + (s.test() ? ", TEST" : "") + ")";
            case FLIGHT -> "falling, " + (int) (100 * flight.progress()) + "% (r=" + s.radius() + (s.test() ? ", TEST" : "") + ")";
            case BLAST -> (carver == null ? "no terrain change" : carver.progress() + ", " + (editor != null ? editor.changed : changedBlocks) + " blocks")
                    + (cloud.done() ? "" : ", cloud rising");
            case DONE -> "done";
        };
    }

    // ------------------------------------------------------------------ launch

    @Override
    public void start() {
        ServerPlayer watcher = req.viewer() != null ? req.viewer() : req.victim();
        if (watcher != null && !watcher.isRemoved() && watcher.level() == level) show = LegendCinema.nuke(watcher, label, target, s.radius());
        if (show != null) { phase = Phase.CINEMA; return; }
        pivot = target.add(0, s.fallHeight(), 0);
        flight = new NukeFlight(s.fallHeight(), s.startSpeed(), s.acceleration(), s.maxSpeed());
        missile.spawn(level, id, pivot, orientation());
        Component text = label.isEmpty()
                ? Component.literal("☢ NUKE ☢").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                : Component.literal(label).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD).append("\n")
                  .append(Component.literal(s.test() ? "☢ TEST NUKE ☢" : "☢ NUKE ☢").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        Vec3 tag = tail().add(0, 5, 0);
        nameTag = FxEntities.text(level, id, tag.x, tag.y, tag.z, text, 4f, 0xAA0F0F2D, 8f);
        announce();
        ServerPlayer viewer = req.viewer();
        if (viewer != null && EffectEngine.config().nuke.camera.enabled && !viewer.isRemoved() && viewer.level() == level) {
            camera = EffectEngine.cameras().begin(viewer, missileCenter(), target, modelLength(), EffectEngine.config().nuke.camera);
        }
    }

    private void announce() {
        String who = label.isEmpty() ? "Someone" : label;
        if (s.bossBar()) {
            bossBar = new ServerBossEvent(Component.literal("☢ NUCLEAR STRIKE INBOUND ☢ ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                    .append(Component.literal("— ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(who).withStyle(ChatFormatting.YELLOW)),
                    BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20);
            bossBar.setProgress(1f);
        }
        for (ServerPlayer p : nearby()) {
            Fx.title(p, Component.literal(s.test() ? "☢ TEST NUKE ☢" : "☢ NUKE INCOMING ☢").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Component.literal(who).withStyle(ChatFormatting.YELLOW).append(Component.literal(" launched a nuke!").withStyle(ChatFormatting.GRAY)), 5, 50, 10);
            Fx.sound(p, SoundEvents.RAID_HORN, 4f, 0.8f);
            Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 2f, 0.5f);
            if (bossBar != null) bossBar.addPlayer(p);
        }
    }

    // ------------------------------------------------------------------ tick

    @Override
    public boolean tick(TickBudget budget) {
        runTasks();
        switch (phase) {
            case CINEMA -> { if (show.over() || show.age() >= LegendCinema.impactTick(show)) impact(target); }
            case FLIGHT -> tickFlight();
            case BLAST -> tickBlast(budget);
            case DONE -> { }
        }
        return phase != Phase.DONE;
    }

    private void tickFlight() {
        ticks++;
        double speed = flight.accelerate();
        Vec3 hit = null;
        int samples = Math.max(1, (int) Math.ceil(speed));
        for (int i = 1; i <= samples; i++) {
            double d = Math.min(speed, i);
            if (flight.reaches(d)) { hit = target; break; }
            Vec3 probe = pivot.add(dir.scale(d));
            BlockPos bp = BlockPos.containing(probe);
            if (flight.traveled() > 15 && level.isLoaded(bp) && level.getBlockState(bp).blocksMotion()) { hit = probe; break; }
        }
        if (camera != null && CameraMath.shouldRelease(pivot.y, speed, target.y, EffectEngine.config().nuke.camera.releaseHeight)) {
            camera.release();   // 1.2.0: first-person view returns ~1 block above the target's head
            camera = null;
        }
        if (hit != null) { impact(hit); return; }
        flight.advance();
        pivot = pivot.add(dir.scale(speed));
        spin += 0.22f;
        missile.update(pivot, orientation());
        Vec3 tail = tail();
        if (nameTag != null && !nameTag.isRemoved()) nameTag.setPos(tail.x, tail.y + 5, tail.z);
        if (camera != null) camera.follow(missileCenter(), modelLength());

        Fx.particles(level, ParticleTypes.FLAME, tail, 25, 0.35, 0.35, 0.35, 0.04);   // exhaust
        Fx.particles(level, ParticleTypes.LARGE_SMOKE, tail, 10, 0.4, 0.4, 0.4, 0.02);
        Fx.particles(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, tail, 3, 0.3, 0.3, 0.3, 0.01);
        Fx.particles(level, ParticleTypes.FIREWORK, tail, 4, 0.2, 0.2, 0.2, 0.05);
        double progress = flight.progress();
        if (bossBar != null) bossBar.setProgress((float) Math.max(0.0, 1.0 - progress));
        if (ticks % 2 == 0) {   // falling-bomb whistle, pitch drops as it gets closer
            float pitch = (float) (2.0 - 1.4 * progress);
            for (ServerPlayer p : nearby()) Fx.sound(p, SoundEvents.NOTE_BLOCK_FLUTE, 0.9f, pitch);
        }
        if (ticks == 30) for (ServerPlayer p : nearby()) Fx.sound(p, SoundEvents.RAID_HORN, 4f, 0.7f);
    }

    private void tickBlast(TickBudget budget) {
        if (editor != null) holdGround();
        landing = budget;
        debris.tick();                                               // before the digging: that uses up the whole tick's block budget
        if (carver != null && !carver.done()) carver.tick(budget);
        if (!cloud.done()) cloud.tick();
        if (editor != null) editor.endTick();
        boolean terrainDone = carver == null || carver.done();
        if (terrainDone && debris.isEmpty() && editor != null) {
            editor.close();
            changedBlocks = editor.changed;
            if (editor.skippedProtected + editor.skippedUnloaded + carver.skippedColumns > 0) {
                com.chunkchange.ChunkChange.LOG.info("[ChunkChange] Nuke #{}: {} blocks changed, skipped {} protected / {} unloaded positions, {} containers kept",
                        id, editor.changed, editor.skippedProtected, editor.skippedUnloaded + carver.skippedColumns, editor.skippedBlockEntities);
            }
            editor = null;
        }
        if (terrainDone && cloud.done() && debris.isEmpty() && tasks.isEmpty()) phase = Phase.DONE;
    }

    private void runTasks() {
        long now = EffectEngine.tickCount();
        List<Task> due = new ArrayList<>();
        for (Iterator<Task> it = tasks.iterator(); it.hasNext(); ) {
            Task t = it.next();
            if (t.due() <= now) { due.add(t); it.remove(); }
        }
        for (Task t : due) t.run().run();
    }

    private void later(long delay, Runnable r) { tasks.add(new Task(EffectEngine.tickCount() + Math.max(1, delay), r)); }

    // ------------------------------------------------------------------ impact

    private void impact(Vec3 at) {
        removeMissile();
        if (camera != null) { camera.release(); camera = null; }
        BlockPos b = BlockPos.containing(at);
        ground = b;
        Vec3 c = Vec3.atCenterOf(b);
        int r = s.radius();
        LegendCinema.blast(show, level, c, r, 400);
        boolean movies = LegendCinema.allCanWatch(level, c, 400);     // they get the big mushroom cloud; the old particles are for everybody else
        if (!movies) oldFireball(c, r);
        blastSounds(c);
        if (s.damageEntities()) blastEntities(c);
        debris = new DebrisField(level);
        debris.onLand = this::landed;
        debris.launch(id, c, s.debrisCount() * 2, DEBRIS, rnd);
        if (s.destroyBlocks()) {
            editor = new TerrainEditor(level, id, NukeType.ID, EffectEngine.config().global, s.preserveBlockEntities());
            carver = new CraterCarver(editor, b.getX(), b.getY(), b.getZ(), s, rnd);
        }
        cloud = new MushroomCloud(level, c, r, movies ? 0 : s.cloudDuration());
        phase = Phase.BLAST;
    }

    /**
     * Keeps the ground round the crater loaded until the last rubble lies there: the nuke kills most players, and once they
     * respawn far away the unfinished rest would be skipped. The ticket runs out by itself 15 seconds after the last call.
     */
    private void holdGround() {
        if (hold++ % 100 != 0) return;
        int chunks = (int) Math.ceil(s.radius() * CraterPlan.FIELD * 1.12 / 16) + 1;
        level.getChunkSource().addTicketWithRadius(net.minecraft.server.level.TicketType.PORTAL, new net.minecraft.world.level.ChunkPos(ground), chunks);
    }
    private int hold;
    private BlockPos ground;

    private TickBudget landing;
    private long thud;

    /** A flying chunk of ground comes down: a thud, and a heap of burning rubble that stays. */
    private void landed(Vec3 at) {
        BlockPos b = BlockPos.containing(at);
        if (carver != null && editor != null) carver.land(b.getX(), b.getZ(), landing);
        long now = EffectEngine.tickCount();
        if (now == thud) return;                                     // one thud a tick is enough
        thud = now;
        level.playSound(null, b, SoundEvents.MACE_SMASH_GROUND, net.minecraft.sounds.SoundSource.BLOCKS, 2.5f, 0.5f + rnd.nextFloat() * 0.3f);
    }

    private void oldFireball(Vec3 c, int r) {
        for (int i = 0; i < 5; i++) FxEntities.flash(level, c.x + rnd.nextDouble(-4, 4), c.y, c.z + rnd.nextDouble(-4, 4));
        Fx.particles(level, ParticleTypes.EXPLOSION_EMITTER, c, 25, r * 0.25, r * 0.15, r * 0.25, 0);   // fireball
        Fx.particles(level, ParticleTypes.END_ROD, c, 500, 0, 0, 0, 1.6);
        Fx.particles(level, ParticleTypes.FLAME, c, 600, r * 0.2, r * 0.15, r * 0.2, 0.6);
        Fx.particles(level, Fx.dust(Fx.rgb(255, 250, 230), 4f), c, 300, r * 0.3, r * 0.2, r * 0.3, 0);
        Vec3 ground = c.add(0, 1, 0);
        for (int deg = 0; deg < 360; deg += 2) {   // shockwave rings: directional particles fly outward
            double a = Math.toRadians(deg), x = Math.cos(a), z = Math.sin(a);
            Fx.directional(level, ParticleTypes.CLOUD, ground, x, 0.02, z, 3.2);
            Fx.directional(level, ParticleTypes.LARGE_SMOKE, ground, x, 0.05, z, 2.2);
            Fx.directional(level, ParticleTypes.FLAME, ground, x, 0.03, z, 2.6);
        }
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24;
            Fx.particles(level, ParticleTypes.SONIC_BOOM, ground.add(Math.cos(a) * r * 0.6, 0, Math.sin(a) * r * 0.6), 1, 0, 0, 0, 0);
        }
    }

    private void blastSounds(Vec3 c) {
        for (ServerPlayer p : nearby()) {
            if (LegendCinema.canWatch(p)) continue;                  // the blast has its own sound there
            long delay = (long) (p.position().distanceTo(c) / 17.0);   // sound travels ~17 blocks/tick
            later(delay, () -> {
                if (p.isRemoved()) return;
                Fx.sound(p, SoundEvents.GENERIC_EXPLODE, 4f, 0.5f);
                Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 4f, 0.5f);
                Fx.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 3f, 0.6f);
                Fx.sound(p, SoundEvents.DRAGON_FIREBALL_EXPLODE, 3f, 0.5f);
            });
            for (int i = 1; i <= 6; i++) {   // rolling rumble
                float pitch = 0.5f + i * 0.04f;
                later(delay + i * 7L, () -> { if (!p.isRemoved()) Fx.sound(p, SoundEvents.GENERIC_EXPLODE, 2f, pitch); });
            }
        }
    }

    private void blastEntities(Vec3 c) {
        double reach = s.radius() * 2.0;
        for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(reach))) {
            if (le instanceof ServerPlayer p && (p.gameMode() == GameType.CREATIVE || p.gameMode() == GameType.SPECTATOR)) continue;
            double dist = le.position().distanceTo(c);
            if (dist > reach) continue;
            double f = 1.0 - dist / reach;
            le.setRemainingFireTicks(Math.max(le.getRemainingFireTicks(), (int) (300 * f) + 60));
            le.hurtServer(level, level.damageSources().explosion(null, null), (float) (s.maxDamage() * f));
            if (!le.isAlive()) continue;
            Vec3 push = le.position().subtract(c);
            push = push.lengthSqr() < 0.01 ? new Vec3(0, 1, 0) : push.normalize();
            le.setDeltaMovement(push.x * 3.5 * f, 0.4 + 1.4 * f, push.z * 3.5 * f);
            le.hurtMarked = true;   // send the new velocity to players
        }
    }

    // ------------------------------------------------------------------ helpers

    private Quaternionf orientation() {
        Vector3f to = new Vector3f((float) dir.x, (float) dir.y, (float) dir.z);
        return new Quaternionf().rotationTo(new Vector3f(0, -1, 0), to).mul(new Quaternionf().rotationY(spin));
    }

    private double modelLength() { return MODEL_LENGTH * s.missileScale(); }

    private Vec3 missileCenter() { return pivot.subtract(dir.scale(modelLength() / 2)); }

    private Vec3 tail() { return pivot.subtract(dir.scale(modelLength())); }

    private List<ServerPlayer> nearby() { return Fx.playersNear(level, target, s.announceRadius()); }

    private void removeMissile() {
        missile.remove();
        if (nameTag != null && !nameTag.isRemoved()) nameTag.discard();
        nameTag = null;
        if (bossBar != null) bossBar.removeAllPlayers();
        bossBar = null;
    }

    @Override
    public void cancel(String reason) {
        LegendCinema.cancel(show);
        if (camera != null) { camera.cancel(); camera = null; }
        removeMissile();
        if (debris != null) debris.clear();
        if (editor != null) { editor.close(); editor = null; }
        tasks.clear();
        phase = Phase.DONE;
    }
}
