package com.chunkchange.effects;

/**
 * One running cinematic disaster (a nuke strike, later a meteor, black hole, tornado...).
 * <p>
 * Lifecycle, all on the server thread:
 * {@link EffectType#create} -> {@link #start()} once -> {@link #tick} every tick until it returns false
 * (or {@link #cancel} on /nuke cancel, emergency stop, shutdown).
 * <p>
 * Effects never touch blocks directly: they use {@link com.chunkchange.effects.terrain.TerrainEditor}, which applies
 * protection rules, the shared per-tick budget and the undo backup. Visual entities are created through
 * {@link com.chunkchange.effects.fx.FxEntities}, which tags them so they are swept after a crash.
 */
public interface CinematicEffect {

    String typeId();

    /** Unique strike number (also the backup file name). */
    long strikeId();

    /** Called once right after creation. Throwing here aborts the launch cleanly. */
    void start();

    /** @return false when the effect has fully finished (it is then removed). */
    boolean tick(TickBudget budget);

    /** Stop now: remove every entity, give cameras back. Blocks already changed stay (undo restores them). */
    void cancel(String reason);

    /** Short status for /nuke status and the dashboard feed. */
    String describe();

    /** True while the effect still changes blocks (used to block a concurrent /nuke undo of the same strike). */
    default boolean editingTerrain() { return false; }
}
