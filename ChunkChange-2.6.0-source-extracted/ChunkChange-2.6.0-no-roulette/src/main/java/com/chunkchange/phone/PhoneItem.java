package com.chunkchange.phone;

import com.chunkchange.ChunkChange;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Smartphone item: right-click (either hand) raises/lowers the LIVE chat overlay on the client. */
public class PhoneItem extends Item {
    public static final ResourceKey<Item> KEY = ResourceKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "phone"));
    public static Item PHONE;
    /** Set by the client entrypoint; no-op on a dedicated server. */
    public static volatile Runnable clientToggle = () -> {};

    public PhoneItem(Properties props) { super(props); }

    public static void register() {
        PHONE = Registry.register(BuiltInRegistries.ITEM, KEY, new PhoneItem(new Item.Properties().setId(KEY).stacksTo(1)));
        // kept registered only for old worlds/inventories; never given or listed (the phone is the L key now)
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;   // offhand phone: L raises it, right hand stays free
        if (level.isClientSide()) clientToggle.run();
        return InteractionResult.CONSUME;
    }
}
