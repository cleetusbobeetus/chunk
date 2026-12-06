package com.chunkchange.effects.fx;

import com.mojang.math.Transformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * A multi-block model made of block displays that share one pivot and one rotation (missile now; meteor rock,
 * satellite, UFO later). Parts are defined pointing down -Y from the pivot; the whole model is rotated and
 * scaled as one, and both position and transform are interpolated client-side so it glides smoothly.
 */
public final class DisplayModel {

    /** One box of the model: block, size, and its offset along the model's long axis (y). */
    public record Part(BlockState block, float sx, float sy, float sz, float y) {}

    private final List<Part> parts;
    private final float scale;
    private final List<Display.BlockDisplay> entities = new ArrayList<>();

    public DisplayModel(List<Part> parts, float scale) {
        this.parts = List.copyOf(parts);
        this.scale = scale;
    }

    public void spawn(ServerLevel level, long strikeId, Vec3 pivot, Quaternionf rotation) {
        for (Part p : parts) {
            entities.add(FxEntities.block(level, strikeId, pivot.x, pivot.y, pivot.z, p.block(), transformFor(p, rotation), 2, 8f));
        }
    }

    /** Move/rotate the whole model; call once per tick. */
    public void update(Vec3 pivot, Quaternionf rotation) {
        for (int i = 0; i < entities.size(); i++) {
            Display.BlockDisplay d = entities.get(i);
            if (d.isRemoved()) continue;
            d.setTransformationInterpolationDelay(0);
            d.setTransformation(transformFor(parts.get(i), rotation));
            d.setPos(pivot.x, pivot.y, pivot.z);
        }
    }

    Transformation transformFor(Part p, Quaternionf q) {
        Vector3f offset = new Vector3f(-p.sx() / 2f, p.y(), -p.sz() / 2f).mul(scale);
        Vector3f translation = new Quaternionf(q).transform(offset);
        return new Transformation(translation, new Quaternionf(q), new Vector3f(p.sx(), p.sy(), p.sz()).mul(scale), new Quaternionf());
    }

    public void remove() {
        for (Display.BlockDisplay d : entities) if (!d.isRemoved()) d.discard();
        entities.clear();
    }

    public boolean isSpawned() { return !entities.isEmpty(); }
}
