package com.worldregen.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Entity chunks still loaded (or loading) and where they are saved. */
@Mixin(PersistentEntitySectionManager.class)
public interface EntityManagerAccessor {
    @Accessor("chunkLoadStatuses")
    Long2ObjectMap<?> worldregen$loadStatuses();

    @Accessor("permanentStorage")
    EntityPersistentStorage<?> worldregen$storage();
}
