package com.chunkchange.effects.fx;

import com.mojang.math.Transformation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Creates the vanilla display entities effects are built from. Every entity gets two tags:
 * {@value #TAG} (ours) and {@code chunkchange_fx_<strike>} (which strike owns it), so anything a crash leaves
 * behind is removed the next time its chunk loads ({@link com.chunkchange.effects.EffectEngine#onEntityLoad}).
 * Only vanilla entity types are used, so players don't need any client mod to see them.
 */
public final class FxEntities {
    public static final String TAG = "chunkchange_fx";
    private static final String OWNER = "chunkchange_fx_";

    private FxEntities() {}

    /** Every effect entity spawned since the server started (fresh spawns also fire ENTITY_LOAD). */
    private static final Set<UUID> SPAWNED = new HashSet<>();

    public static boolean isOurs(Entity e) { return e.getTags().contains(TAG); }

    /** Tagged as ours but not spawned in this server run = left behind by a crash. */
    public static boolean isOrphan(Entity e) { return isOurs(e) && !SPAWNED.contains(e.getUUID()); }

    public static void resetSession() { SPAWNED.clear(); }

    private static <T extends Entity> T add(ServerLevel level, T e, long strikeId, double x, double y, double z) {
        e.addTag(TAG);
        e.addTag(OWNER + strikeId);
        e.snapTo(x, y, z, 0f, 0f);
        e.setNoGravity(true);
        e.setSilent(true);
        e.setInvulnerable(true);
        SPAWNED.add(e.getUUID());
        if (!level.addFreshEntity(e)) throw new IllegalStateException("world refused the effect entity");
        return e;
    }

    /** A block display; {@code smoothTicks} = client-side interpolation for moves and transforms. */
    public static Display.BlockDisplay block(ServerLevel level, long strikeId, double x, double y, double z,
                                             BlockState state, Transformation t, int smoothTicks, float viewRange) {
        Display.BlockDisplay d = EntityType.BLOCK_DISPLAY.create(level, EntitySpawnReason.COMMAND);
        if (d == null) throw new IllegalStateException("block display unavailable");
        d.setBlockState(state);
        d.setBrightnessOverride(new Brightness(15, 15));
        d.setViewRange(viewRange);
        d.setPosRotInterpolationDuration(smoothTicks);
        d.setTransformationInterpolationDuration(smoothTicks);
        d.setTransformation(t);
        return add(level, d, strikeId, x, y, z);
    }

    /** Floating billboard text (viewer name above the missile). */
    public static Display.TextDisplay text(ServerLevel level, long strikeId, double x, double y, double z,
                                           Component text, float scale, int argbBackground, float viewRange) {
        Display.TextDisplay d = EntityType.TEXT_DISPLAY.create(level, EntitySpawnReason.COMMAND);
        if (d == null) throw new IllegalStateException("text display unavailable");
        d.setText(text);
        d.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        d.setBackgroundColor(argbBackground);
        d.setFlags((byte) (Display.TextDisplay.FLAG_SHADOW | Display.TextDisplay.FLAG_SEE_THROUGH));
        d.setBrightnessOverride(new Brightness(15, 15));
        d.setViewRange(viewRange);
        d.setPosRotInterpolationDuration(2);
        d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
        return add(level, d, strikeId, x, y, z);
    }

    /** Invisible entity a player's camera can be locked to (an item display with no item renders nothing). */
    public static Display.ItemDisplay cameraRig(ServerLevel level, long ownerId, double x, double y, double z, float yaw, float pitch) {
        Display.ItemDisplay d = EntityType.ITEM_DISPLAY.create(level, EntitySpawnReason.COMMAND);
        if (d == null) throw new IllegalStateException("item display unavailable");
        d.setPosRotInterpolationDuration(2);     // same smoothing as the missile parts -> the nuke stays centred
        d.setViewRange(4f);
        add(level, d, ownerId, x, y, z);
        d.snapTo(x, y, z, yaw, pitch);
        return d;
    }

    /** Lightning flash + thunder with no fire and no damage. */
    public static void flash(ServerLevel level, double x, double y, double z) {
        LightningBolt b = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        if (b == null) return;
        b.setVisualOnly(true);
        b.snapTo(x, y, z);
        level.addFreshEntity(b);
    }
}
