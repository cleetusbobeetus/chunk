package com.chunkchange.phone;

import com.chunkchange.ChunkChange;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Client -> server: phone out (true) / put away (false). There is no phone item: "out" just empties the left hand
 * into the inventory (remembering the slot) and "away" puts that item back. Items are moved, never deleted
 * (full inventory = dropped at the player's feet). Old phone items from earlier builds are cleaned up.
 */
public record PhoneEquipPayload(boolean out) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PhoneEquipPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "phone_equip"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PhoneEquipPayload> CODEC =
            StreamCodec.of((buf, p) -> buf.writeBoolean(p.out()), buf -> new PhoneEquipPayload(buf.readBoolean()));

    /** Inventory slot holding the player's previous left-hand item. Server thread only. */
    private static final Map<UUID, Integer> STASH = new HashMap<>();

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ServerPlayer p, boolean out) {
        if (p == null || !p.isAlive() || p.isSpectator()) return;
        Inventory inv = p.getInventory();
        removeOldPhones(p, inv);
        if (out) stashOffhand(p, inv); else restoreOffhand(p, inv);
        inv.setChanged();
    }

    private static void stashOffhand(ServerPlayer p, Inventory inv) {
        ItemStack off = p.getOffhandItem();
        if (off.isEmpty()) return;
        ItemStack moved = off.copy();
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        int free = inv.getFreeSlot();
        if (free >= 0 && free < 36) {
            inv.setItem(free, moved);
            STASH.putIfAbsent(p.getUUID(), free);   // the first stashed item is the one that comes back
        } else if (!inv.add(moved) && !moved.isEmpty()) {
            p.drop(moved, false);
        }
    }

    private static void restoreOffhand(ServerPlayer p, Inventory inv) {
        Integer slot = STASH.remove(p.getUUID());
        if (slot == null || slot < 0 || slot >= 36 || !p.getOffhandItem().isEmpty()) return;
        ItemStack back = inv.getItem(slot);
        if (back.isEmpty()) return;
        p.setItemInHand(InteractionHand.OFF_HAND, back.copy());
        inv.setItem(slot, ItemStack.EMPTY);
    }

    private static void removeOldPhones(ServerPlayer p, Inventory inv) {
        if (PhoneItem.PHONE == null) return;
        if (p.getOffhandItem().is(PhoneItem.PHONE)) p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(PhoneItem.PHONE)) inv.setItem(i, ItemStack.EMPTY);
    }
}
