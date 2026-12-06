package com.chunkchange.effects.nuke;

import com.chunkchange.alert.Attribution;
import com.chunkchange.effects.EffectEngine;
import com.chunkchange.effects.EffectRequest;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * /nuke                               nuke the block you look at (your camera follows it)
 * /nuke test [player]                 full cinematic, sounds and blast visuals; NO block changes, NO damage
 * /nuke &lt;player&gt; [radius] [label]      nuke a player (TikFinity / console: the target's camera follows)
 * /nuke status | cancel | reload | undo [strike]
 * Use: op level global.permissionLevel (default 2). Admin subcommands: global.adminPermissionLevel (default 3).
 */
public final class NukeCommand {
    private NukeCommand() {}

    private static boolean use(CommandSourceStack s) { return s.hasPermission(EffectEngine.config().global.permissionLevel); }

    private static boolean admin(CommandSourceStack s) { return s.hasPermission(EffectEngine.config().global.adminPermissionLevel); }

    public static void register(CommandDispatcher<CommandSourceStack> d, CommandBuildContext ctx, Commands.CommandSelection env) {
        d.register(Commands.literal("nuke").requires(NukeCommand::use)
                .executes(c -> atLook(c, false))
                .then(Commands.literal("test").executes(c -> atLook(c, true))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> atPlayer(c, EntityArgument.getPlayer(c, "player"), null, null, true))))
                .then(Commands.literal("status").executes(NukeCommand::status))
                .then(Commands.literal("cancel").requires(NukeCommand::admin).executes(NukeCommand::cancel))
                .then(Commands.literal("reload").requires(NukeCommand::admin).executes(NukeCommand::reload))
                .then(Commands.literal("undo").requires(NukeCommand::admin).executes(c -> undo(c, 0))
                        .then(Commands.argument("strike", LongArgumentType.longArg(1))
                                .executes(c -> undo(c, LongArgumentType.getLong(c, "strike")))))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(c -> atPlayer(c, EntityArgument.getPlayer(c, "player"), null, null, false))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(5, 200))
                                .executes(c -> atPlayer(c, EntityArgument.getPlayer(c, "player"), IntegerArgumentType.getInteger(c, "radius"), null, false))
                                .then(Commands.argument("label", StringArgumentType.greedyString())
                                        .executes(c -> atPlayer(c, EntityArgument.getPlayer(c, "player"),
                                                IntegerArgumentType.getInteger(c, "radius"), StringArgumentType.getString(c, "label"), false))))));
    }

    private static int atLook(CommandContext<CommandSourceStack> c, boolean test) {
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) {
            c.getSource().sendFailure(Component.literal("From the console use: /nuke <player> [radius] [label]  or  /nuke test <player>"));
            return 0;
        }
        HitResult hit = p.pick(300, 1f, true);
        Vec3 target = hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK
                ? Vec3.atBottomCenterOf(b.getBlockPos().above())
                : surface(p.level(), p.blockPosition());
        return launch(c.getSource(), p.level(), target, null, p, Attribution.sanitize(p.getName().getString()), null, test);
    }

    private static int atPlayer(CommandContext<CommandSourceStack> c, ServerPlayer victim, Integer radius, String label, boolean test) {
        CommandSourceStack src = c.getSource();
        ServerPlayer sender = src.getPlayer();
        String tag = label != null ? Attribution.sanitize(label) : sender != null ? Attribution.sanitize(sender.getName().getString()) : "";
        ServerPlayer viewer = sender != null ? sender : EffectEngine.config().nuke.camera.consoleFollowsTarget ? victim : null;
        return launch(src, victim.level(), surface(victim.level(), victim.blockPosition()), victim, viewer, tag, radius, test);
    }

    /** Same rule as NukeStrike: top solid block of the column, impact on top of it. */
    static Vec3 surface(ServerLevel level, BlockPos at) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
        return new Vec3(at.getX() + 0.5, y, at.getZ() + 0.5);
    }

    private static int launch(CommandSourceStack src, ServerLevel level, Vec3 target, ServerPlayer victim, ServerPlayer viewer,
                              String label, Integer radius, boolean test) {
        Map<String, String> params = new HashMap<>();
        if (radius != null) params.put("radius", radius.toString());
        EffectEngine.Result r = EffectEngine.launch(NukeType.ID, new EffectRequest(level, target, victim, viewer,
                label == null ? "" : label, test ? "test" : "command", params, test));
        if (!r.ok()) {
            src.sendFailure(Component.literal("☢ Nuke not launched: " + r.message()));
            return 0;
        }
        String where = victim != null ? " at " + victim.getName().getString() : "";
        src.sendSuccess(() -> Component.literal("☢ " + (test ? "Test nuke" : "Nuke") + " #" + r.strikeId() + " launched" + where
                + (test ? " (no blocks changed, no damage)" : "")).withStyle(ChatFormatting.RED), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        List<String> lines = EffectEngine.status();
        for (String l : lines) c.getSource().sendSuccess(() -> Component.literal(l).withStyle(ChatFormatting.GOLD), false);
        return lines.size();
    }

    private static int cancel(CommandContext<CommandSourceStack> c) {
        int[] n = EffectEngine.cancelAll("cancelled by " + c.getSource().getTextName());
        c.getSource().sendSuccess(() -> Component.literal("Cancelled " + n[0] + " effect(s) and restored " + n[1]
                + " camera view(s). Blocks already changed stay - use /nuke undo to restore them.").withStyle(ChatFormatting.YELLOW), true);
        return n[0];
    }

    private static int reload(CommandContext<CommandSourceStack> c) {
        List<String> notes = EffectEngine.loadConfig();
        c.getSource().sendSuccess(() -> Component.literal("chunkchange-effects.json reloaded" + (notes.isEmpty() ? "." : " - fixed: " + String.join("; ", notes)))
                .withStyle(notes.isEmpty() ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int undo(CommandContext<CommandSourceStack> c, long id) throws CommandSyntaxException {
        String msg = EffectEngine.undo(id);
        c.getSource().sendSuccess(() -> Component.literal(msg).withStyle(ChatFormatting.AQUA), true);
        return 1;
    }
}
