package com.chunkchange.effects;

import com.chunkchange.effects.camera.CameraMath;
import com.chunkchange.effects.camera.SavedState;
import com.chunkchange.effects.nuke.CraterPlan;
import com.chunkchange.effects.nuke.NukeFlight;
import com.chunkchange.effects.terrain.BackupCodec;
import com.chunkchange.effects.terrain.BlockBackup;
import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.*;

class EffectsCoreTest {

    // ------------------------------------------------------------------ config

    @Test
    void defaultConfigIsValidAndMatchesNukeStrike() {
        EffectsConfig c = new EffectsConfig();
        assertTrue(c.validate().isEmpty(), "defaults must not need clamping");
        assertEquals(40, c.nuke.radius);
        assertEquals(130, c.nuke.fallHeight);
        assertEquals(2.8, c.nuke.camera.releaseHeight);
        assertTrue(c.nuke.preserveBlockEntities);
        assertTrue(c.global.backupBeforeDestroy);
    }

    @Test
    void dangerousValuesAreClamped() {
        EffectsConfig c = new EffectsConfig();
        c.nuke.radius = 5000;
        c.nuke.blocksPerTick = 10_000_000;
        c.global.maxBlocksPerTick = -4;
        c.global.tickBudgetMs = 999;
        c.global.particleDensity = Double.NaN;
        List<String> fixes = c.validate();
        assertEquals(150, c.nuke.radius);
        assertEquals(50000, c.nuke.blocksPerTick);
        assertEquals(100, c.global.maxBlocksPerTick);
        assertEquals(40, c.global.tickBudgetMs);
        assertEquals(0.05, c.global.particleDensity);
        assertEquals(5, fixes.size());
    }

    @Test
    void missingSectionsInJsonFallBackToDefaults() {
        EffectsConfig c = new Gson().fromJson("{\"global\":null,\"nuke\":{\"radius\":25,\"camera\":null}}", EffectsConfig.class);
        c.validate();
        assertNotNull(c.global);
        assertNotNull(c.nuke.camera);
        assertEquals(25, c.nuke.radius);
        assertEquals(400.0, c.nuke.maxDamage);   // untouched keys keep defaults
    }

    // ------------------------------------------------------------------ tick budget

    @Test
    void budgetStopsAtBlockCap() {
        TickBudget b = new TickBudget(100, 1000, () -> 0L);
        int n = 0;
        while (b.take()) n++;
        assertEquals(100, n);
        assertTrue(b.exhausted());
    }

    @Test
    void budgetStopsWhenTimeRunsOut() {
        long[] now = {0};
        TickBudget b = new TickBudget(1_000_000, 5.0, () -> now[0]);
        int n = 0;
        while (b.take()) {
            n++;
            now[0] += 100_000;   // 0.1 ms per block
        }
        assertTrue(n >= 50 && n <= 50 + 64, "stopped near 5 ms, took " + n);
    }

    // ------------------------------------------------------------------ backups

    private static byte[] backup(Map<Long, String> blocks, boolean finish) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BackupCodec.Writer w = new BackupCodec.Writer(out, new BackupCodec.Header("minecraft:overworld", 7, "nuke", 123L));
        for (Map.Entry<Long, String> e : blocks.entrySet()) w.write(e.getKey(), e.getValue());
        if (finish) w.finish(); else w.flush();
        return out.toByteArray();
    }

    @Test
    void backupRoundTripKeepsOrderAndStates() throws IOException {
        Map<Long, String> in = new LinkedHashMap<>();
        in.put(1L, "minecraft:stone");
        in.put(-99999999999L, "minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]");
        in.put(42L, "minecraft:stone");
        Map<Long, String> got = new LinkedHashMap<>();
        BackupCodec.Read r = BackupCodec.read(new ByteArrayInputStream(backup(in, true)), got::put);
        assertTrue(r.complete());
        assertEquals(3, r.entries());
        assertEquals(in, got);
        assertEquals(7, r.header().strikeId());
        assertEquals("minecraft:overworld", r.header().dimension());
    }

    @Test
    void crashCutBackupStillRestoresWhatWasSaved() throws IOException {
        Map<Long, String> in = new LinkedHashMap<>();
        for (long i = 0; i < 500; i++) in.put(i, i % 2 == 0 ? "minecraft:dirt" : "minecraft:grass_block[snowy=false]");
        byte[] full = backup(in, false);
        byte[] cut = Arrays.copyOf(full, full.length - 5);   // power loss mid-record
        List<Long> got = new ArrayList<>();
        BackupCodec.Read r = BackupCodec.read(new ByteArrayInputStream(cut), (p, s) -> got.add(p));
        assertFalse(r.complete());
        assertTrue(got.size() >= 499 && got.size() < 500);
        assertEquals(0L, got.get(0));
    }

    @Test
    void foreignFileIsRejected() {
        assertThrows(IOException.class, () -> BackupCodec.read(new ByteArrayInputStream(new byte[]{1, 2, 3, 4, 5, 6, 7, 8}), (p, s) -> { }));
    }

    @Test
    void backupFilesOnDiskListPruneAndUndoMarker(@TempDir Path dir) throws IOException {
        for (long id : new long[]{3, 1, 2}) {
            try (BackupCodec.Writer w = BlockBackup.create(dir, new BackupCodec.Header("minecraft:overworld", id, "nuke", 0))) {
                w.write(id, "minecraft:stone");
                w.flush();   // gzip sync flush: readable even without finish()
                Map<Long, String> got = new LinkedHashMap<>();
                try (InputStream in = new GZIPInputStream(Files.newInputStream(BlockBackup.fileFor(dir, id)))) {
                    BackupCodec.read(in, got::put);
                } catch (java.io.EOFException ignored) {
                }
                assertEquals("minecraft:stone", got.get(id));
                w.finish();
            }
        }
        List<BlockBackup.Info> l = BlockBackup.list(dir);
        assertEquals(List.of(1L, 2L, 3L), l.stream().map(BlockBackup.Info::strikeId).toList());
        BlockBackup.markUndone(l.get(2).file());
        assertEquals(2, BlockBackup.list(dir).size());
        assertEquals(3, BlockBackup.highestId(dir), "undone backups still reserve their id");
        BlockBackup.prune(dir, 1);
        assertEquals(List.of(2L), BlockBackup.list(dir).stream().map(BlockBackup.Info::strikeId).toList());
        assertTrue(BlockBackup.folderBytes(dir) > 0);
    }

    // ------------------------------------------------------------------ camera

    @Test
    void cameraReleasesAboutOneBlockAboveTheHead() {
        double feet = 64;
        assertFalse(CameraMath.shouldRelease(feet + 20, 5, feet, 2.8));
        assertTrue(CameraMath.shouldRelease(feet + 7.5, 5, feet, 2.8), "look-ahead: next tick would be below 2.8");
        assertTrue(CameraMath.shouldRelease(feet + 2.0, 0.5, feet, 2.8));
    }

    @Test
    void cameraAlwaysReleasesBeforeImpactForDefaultFlight() {
        EffectsConfig.Nuke n = new EffectsConfig().nuke;
        NukeFlight f = new NukeFlight(n.fallHeight, n.startSpeed, n.acceleration, n.maxSpeed);
        double feet = 70, nose = feet + n.fallHeight;
        int releaseTick = -1, impactTick = -1;
        for (int t = 1; t < 2000 && impactTick < 0; t++) {
            double speed = f.accelerate();
            if (releaseTick < 0 && CameraMath.shouldRelease(nose, speed, feet, n.camera.releaseHeight)) releaseTick = t;
            if (f.reaches(speed)) impactTick = t;
            else { f.advance(); nose -= speed; }
        }
        assertTrue(releaseTick > 0 && releaseTick <= impactTick, "release " + releaseTick + " impact " + impactTick);
    }

    @Test
    void chaseCameraLooksAtTheMissile() {
        double[] side = CameraMath.sideOf(0, 0, 10, 0, 0);
        assertArrayEquals(new double[]{1, 0}, side, 1e-9);
        CameraMath.Pose p = CameraMath.chase(0, 100, 0, side, 22, 6);
        assertEquals(22, p.x(), 1e-9);
        assertEquals(106, p.y(), 1e-9);
        double[] fwd = CameraMath.forward(p.yaw(), p.pitch());
        double dx = 0 - p.x(), dy = 100 - p.y(), dz = 0 - p.z(), len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        assertEquals(1.0, (fwd[0] * dx + fwd[1] * dy + fwd[2] * dz) / len, 1e-6);
        assertTrue(CameraMath.safeDistance(4, 9.3 * 1.6) > 4);
    }

    @Test
    void savedStateRoundTripAndCorruptRejected() {
        SavedState s = new SavedState("SURVIVAL", "minecraft:overworld", 1.5, 70, -3.25, 90f, -10f, true, false);
        assertEquals(s, SavedState.parse(s.serialize()));
        assertNull(SavedState.parse("v1;SURVIVAL;world;NaN;1;1;0;0;false;false"));
        assertNull(SavedState.parse("garbage"));
        assertNull(SavedState.parse(null));
    }

    // ------------------------------------------------------------------ crater + flight

    @Test
    void craterIsCentreOutwardBowlToTheWorldFloor() {
        CraterPlan p = CraterPlan.of(40, new Random(1));
        assertEquals(0, p.crater.get(0).dx());
        assertEquals(0, p.crater.get(0).dz());
        for (int i = 1; i < p.crater.size(); i++) assertTrue(p.crater.get(i).t() >= p.crater.get(i - 1).t());
        for (CraterPlan.Column c : p.crater) assertTrue(Math.hypot(c.dx(), c.dz()) <= 40 * 1.11 + 1e-9);
        assertFalse(p.rim.isEmpty());
        for (CraterPlan.Column c : p.rim) assertTrue(Math.hypot(c.dx(), c.dz()) >= 40 * 0.89);
        assertEquals(-64, CraterPlan.floorY(0, 70, -64, 0));
        assertEquals(70, CraterPlan.floorY(1, 70, -64, 0));
        assertEquals(-64, CraterPlan.floorY(0, 70, -64, -1), "never below the world floor");
        assertEquals(319, CraterPlan.topY(0, 300, 40, 320));
        int area = p.crater.size();
        assertTrue(area > Math.PI * 40 * 40 * 0.85 && area < Math.PI * 40 * 40 * 1.25, "area " + area);
    }

    @Test
    void sameSeedSameCrater() {
        assertEquals(CraterPlan.of(30, new Random(9)).crater, CraterPlan.of(30, new Random(9)).crater);
    }

    @Test
    void defaultFlightTakesAFewSecondsAndRespectsMaxSpeed() {
        int ticks = NukeFlight.ticksToImpact(130, 0.6, 0.09, 5.0);
        assertTrue(ticks > 40 && ticks < 120, "ticks " + ticks);   // ~2-6 s of cinematic
        NukeFlight f = new NukeFlight(1000, 0.6, 0.09, 5.0);
        for (int i = 0; i < 500; i++) { assertTrue(f.accelerate() <= 5.0); f.advance(); }
    }
}
