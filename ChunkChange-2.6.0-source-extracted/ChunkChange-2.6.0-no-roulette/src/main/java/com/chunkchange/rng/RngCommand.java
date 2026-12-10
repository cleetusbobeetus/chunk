package com.chunkchange.rng;

import com.chunkchange.game.EventCatalog;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.util.Locale;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * /rng spin [viewer]      real spin (launcher: "rng spin {username}")
 * /rng preview [outcome]  animation only, never runs an effect
 * /rng stop               cancel the spin on screen (effect never fires) and clear the queue
 * /rng list | enable | disable | reload
 */
public final class RngCommand {
    private RngCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d, CommandBuildContext ctx, Commands.CommandSelection env) {
        d.register(literal("rng").requires(s -> s.hasPermission(2))
                .then(literal("spin")
                        .executes(c -> spin(c, ""))
                        .then(argument("viewer", StringArgumentType.greedyString())
                                .executes(c -> spin(c, StringArgumentType.getString(c, "viewer")))))
                .then(literal("preview")
                        .executes(c -> preview(c, null))
                        .then(argument("outcome", StringArgumentType.word())
                                .suggests((x, b) -> SharedSuggestionProvider.suggest(
                                        RngManager.config().outcomes.stream().map(o -> o.id), b))
                                .executes(c -> preview(c, StringArgumentType.getString(c, "outcome")))))
                .then(literal("stop").executes(c -> {
                    RngManager.stop(c.getSource().getTextName());
                    return ok(c, "RNG stopped: current spin cancelled (no effect), queue cleared");
                }))
                .then(literal("list").executes(c -> {
                    RngConfig cfg = RngManager.config();
                    ok(c, String.format(Locale.ROOT, "%d outcomes, helpful %.1f%%, chaos %.1f%%, %s",
                            cfg.outcomes.size(), cfg.helpfulShare() * 100, (1 - cfg.helpfulShare()) * 100,
                            cfg.enabled ? "ENABLED" : "DISABLED"));
                    for (RngConfig.Outcome o : cfg.outcomes) {
                        String label = EventCatalog.get(o.event) == null ? o.event : EventCatalog.get(o.event).label();
                        ok(c, String.format(Locale.ROOT, "%s %-16s %6.2f%%  %s -> %s", o.enabled ? "+" : "-", o.id,
                                cfg.probability(o) * 100, o.kind, label));
                    }
                    return 1;
                }))
                .then(literal("enable").requires(s -> s.hasPermission(3)).executes(c -> { RngManager.setEnabled(true); return ok(c, "RNG enabled"); }))
                .then(literal("disable").requires(s -> s.hasPermission(3)).executes(c -> { RngManager.setEnabled(false); return ok(c, "RNG disabled"); }))
                .then(literal("reload").requires(s -> s.hasPermission(3)).executes(c -> { RngManager.load(); return ok(c, "Reloaded config/chunkchange-rng.json"); })));
    }

    /** /rng spin {username} [gift=Galaxy count=1 value=1000] - the viewer is shown on the reel and credited. */
    private static int spin(CommandContext<CommandSourceStack> c, String args) {
        com.chunkchange.alert.CommandArgs a = com.chunkchange.alert.CommandArgs.parse(args);
        if (!com.chunkchange.alert.RecentIds.COMMANDS.firstTime(a.msgId, System.currentTimeMillis())) {
            return 1;   // same TikTok event delivered twice (retry): already spun, ignore quietly
        }
        boolean rcon = "Rcon".equalsIgnoreCase(c.getSource().getTextName());
        String typed = a.user.isEmpty() ? (rcon ? "" : c.getSource().getTextName()) : a.user;
        com.chunkchange.alert.Attribution att = com.chunkchange.alert.AlertManager.register(typed, a.nick, a.gift,
                a.giftCount, a.value, "rng", com.chunkchange.alert.AlertManager.config().commandEventsArePaid, a.msgId);
        String name = att.shown(com.chunkchange.alert.AlertManager.config().useDisplayName);
        int ahead = RngManager.queued() + (RngManager.isBusy() ? 1 : 0);
        String why = RngManager.spin(name, "command", false, null, Long.toString(att.id()));
        if (why != null) {
            com.chunkchange.alert.AlertManager.onRngRefused(att, why);
            return fail(c, why);
        }
        com.chunkchange.alert.AlertManager.onRngQueued(att, ahead);
        return 1; // quiet on success: the launcher may send many
    }

    private static int preview(CommandContext<CommandSourceStack> c, String outcome) {
        String why = RngManager.spin(c.getSource().getTextName(), "preview", true, outcome);
        return why == null ? ok(c, "RNG preview queued (no effect will run)") : fail(c, why);
    }

    private static int ok(CommandContext<CommandSourceStack> c, String m) {
        c.getSource().sendSuccess(() -> Component.literal("[RNG] " + m), false);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String m) {
        c.getSource().sendFailure(Component.literal("[RNG] " + m));
        return 0;
    }
}
