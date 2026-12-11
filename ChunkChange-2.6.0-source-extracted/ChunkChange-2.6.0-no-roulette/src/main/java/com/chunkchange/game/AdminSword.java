package com.chunkchange.game;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.Collection;
import java.util.List;

/**
 * The ADMIN SWORD (owner, 2026-12-10): a diamond sword as sharp as Sharpness 1000. Minecraft stores enchantments up to
 * level 255, so it carries Sharpness 255 (+128 damage) and the rest as attack damage: 1 (hand) + 378.5 + 128 = 507.5
 * per hit, exactly a Sharpness 1000 diamond sword (1 + 6 + 0.5 * 1000 + 0.5). Unbreakable, gold name.
 * {@code /adminsword [players]} (op) and the RNG wheel's 0.1% ADMIN SWORD give it.
 */
public final class AdminSword {
    public static final int SHARPNESS = 255;
    public static final double EXTRA_DAMAGE = 378.5;

    private AdminSword() {}

    public static ItemStack create(ServerPlayer pl) {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        Holder<Enchantment> sharp = pl.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        s.enchant(sharp, SHARPNESS);
        s.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(ResourceLocation.fromNamespaceAndPath("chunkchange", "admin_sword_damage"),
                        EXTRA_DAMAGE, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(ResourceLocation.fromNamespaceAndPath("chunkchange", "admin_sword_speed"),
                        -2.4, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build());
        s.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("ADMIN SWORD").withStyle(Style.EMPTY.withBold(true).withItalic(false).withColor(0xFFC83D)));
        return s;
    }

    /** Into the inventory, or dropped at the feet when it is full. */
    public static void give(ServerPlayer pl) {
        ItemStack s = create(pl);
        if (!pl.getInventory().add(s)) pl.drop(s, false);
    }

    /** /adminsword (yourself) and /adminsword <players> (op). */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("adminsword").requires(src -> src.hasPermission(2))
                .executes(c -> give(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                .then(Commands.argument("players", EntityArgument.players())
                        .executes(c -> give(c.getSource(), EntityArgument.getPlayers(c, "players")))));
    }

    private static int give(CommandSourceStack src, Collection<ServerPlayer> players) {
        for (ServerPlayer p : players) give(p);
        int n = players.size();
        src.sendSuccess(() -> Component.literal("Gave the ADMIN SWORD to " + (n == 1 ? players.iterator().next().getName().getString() : n + " players")), true);
        return n;
    }
}
