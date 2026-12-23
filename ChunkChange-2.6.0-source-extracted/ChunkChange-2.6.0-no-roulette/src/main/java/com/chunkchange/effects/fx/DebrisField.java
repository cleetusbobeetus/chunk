package com.chunkchange.effects.fx;

import com.mojang.math.Transformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Burning chunks of rock thrown out by a blast. Purely visual: they are block displays moved by a tiny
 * server-side physics step and removed (with a puff of smoke) when they hit the ground. Unlike falling-block
 * entities they place no block and drop no item themselves; what a landing leaves behind is up to {@link #onLand}.
 */
public final class DebrisField {
    private static final int MAX_AGE = 160;

    private static final class Piece {
        final Display.BlockDisplay e;
        Vec3 pos, vel;
        final Quaternionf spinStep;
        final Quaternionf rot = new Quaternionf();
        final float size;
        int age;

        Piece(Display.BlockDisplay e, Vec3 pos, Vec3 vel, Quaternionf spinStep, float size) {
            this.e = e; this.pos = pos; this.vel = vel; this.spinStep = spinStep; this.size = size;
        }
    }

    private final ServerLevel level;
    private final List<Piece> pieces = new ArrayList<>();
    /** Called where a piece hits the ground. */
    public java.util.function.Consumer<Vec3> onLand = at -> { };

    public DebrisField(ServerLevel level) { this.level = level; }

    public void launch(long strikeId, Vec3 c, int count, BlockState[] blocks, Random r) {
        for (int i = 0; i < count; i++) {
            Vec3 at = c.add(r.nextDouble(-3, 3), r.nextDouble(1, 4), r.nextDouble(-3, 3));
            double a = r.nextDouble(Math.PI * 2), out = r.nextDouble(0.6, 2.0);
            Vec3 vel = new Vec3(Math.cos(a) * out, r.nextDouble(1.0, 2.4), Math.sin(a) * out);
            float s = (float) (i % 5 == 0 ? r.nextDouble(1.6, 2.6) : r.nextDouble(0.6, 1.2));
            Transformation t = new Transformation(new Vector3f(-s / 2, -s / 2, -s / 2), new Quaternionf(), new Vector3f(s, s, s), new Quaternionf());
            Display.BlockDisplay d = FxEntities.block(level, strikeId, at.x, at.y, at.z, blocks[r.nextInt(blocks.length)], t, 2, 4f);
            Quaternionf spin = new Quaternionf().rotateXYZ((float) r.nextGaussian() * 0.3f, (float) r.nextGaussian() * 0.3f, (float) r.nextGaussian() * 0.3f);
            pieces.add(new Piece(d, at, vel, spin, s));
        }
    }

    public void tick() {
        for (Iterator<Piece> it = pieces.iterator(); it.hasNext(); ) {
            Piece p = it.next();
            p.age++;
            p.vel = new Vec3(p.vel.x * 0.98, p.vel.y * 0.98 - 0.06, p.vel.z * 0.98);
            Vec3 next = p.pos.add(p.vel);
            BlockPos bp = BlockPos.containing(next);
            boolean hit = !level.isLoaded(bp) || level.getBlockState(bp).blocksMotion() || p.age > MAX_AGE
                    || next.y < level.getMinY();
            if (hit || p.e.isRemoved()) {
                Fx.particles(level, ParticleTypes.LARGE_SMOKE, p.pos, 8, 0.4, 0.4, 0.4, 0.03);
                Fx.particles(level, ParticleTypes.LAVA, p.pos, 3, 0.3, 0.2, 0.3, 0);
                if (p.age <= MAX_AGE && next.y >= level.getMinY() && level.isLoaded(bp)) onLand.accept(p.pos);
                if (!p.e.isRemoved()) p.e.discard();
                it.remove();
                continue;
            }
            p.pos = next;
            p.rot.mul(p.spinStep);
            p.e.setTransformationInterpolationDelay(0);
            float s = p.size;
            p.e.setTransformation(new Transformation(new Quaternionf(p.rot).transform(new Vector3f(-s / 2, -s / 2, -s / 2)),
                    new Quaternionf(p.rot), new Vector3f(s, s, s), new Quaternionf()));
            p.e.setPos(next.x, next.y, next.z);
            if (p.age % 2 == 0) Fx.particles(level, ParticleTypes.FLAME, next, 2, 0.1, 0.1, 0.1, 0.01);
        }
    }

    public boolean isEmpty() { return pieces.isEmpty(); }

    public void clear() {
        for (Piece p : pieces) if (!p.e.isRemoved()) p.e.discard();
        pieces.clear();
    }
}
