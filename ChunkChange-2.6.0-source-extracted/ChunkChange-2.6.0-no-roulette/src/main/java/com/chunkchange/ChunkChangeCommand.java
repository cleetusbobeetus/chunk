package com.chunkchange;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.chunkchange.game.EventCatalog;
import com.chunkchange.game.GameManager;
import com.chunkchange.game.TriggerEngine;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerPlayer;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.blocks.BlockStateArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * /chunkchange command tree.
 *  - Gameplay (start/stop/vote/manual/jail/clear9/...): permission level 2 (the launcher via RCON/console is level 4).
 *  - Admin (config, blacklist clear, reset, streamer, protect, event, cooldown, reload): permission level 3.
 * Outputs are never broadcast to other ops, so vote messages don't appear in anyone's chat.
 */
public final class ChunkChangeCommand {
    private ChunkChangeCommand() {}

    private static final Predicate<CommandSourceStack> GAMEPLAY = s -> s.hasPermission(2);
    private static final Predicate<CommandSourceStack> ADMIN = s -> s.hasPermission(3);

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
                                CommandBuildContext buildContext,
                                Commands.CommandSelection environment) {
        dispatcher.register(literal("chunkchange")
                .requires(GAMEPLAY)

                // ---------------- round lifecycle ----------------
                .then(literal("start").executes(c -> out(c, ChunkChangeManager.start(by(c)))))
                .then(literal("stop").executes(c -> out(c, ChunkChangeManager.stop(by(c)))))
                .then(literal("skip").executes(c -> out(c, ChunkChangeManager.skip(c.getSource().getServer(), by(c)))))
                .then(literal("cancel").executes(c -> out(c, ChunkChangeManager.cancel(by(c)))))
                .then(literal("status").executes(c -> {
                    for (String line : ChunkChangeManager.status(c.getSource().getServer())) msg(c, line);
                    return 1;
                }))
                .then(literal("reset").requires(ADMIN)
                        .executes(c -> out(c, ChunkChangeManager.reset(by(c)))))

                .then(literal("pause").executes(c -> ChunkChangeManager.pauseVoting() ? ok(c, "Voting PAUSED (timer frozen, votes still counted)") : fail(c, "Voting is not running or already paused")))
                .then(literal("resume").executes(c -> ChunkChangeManager.resumeVoting() ? ok(c, "Voting resumed") : fail(c, "Voting is not paused")))

                // ---------------- interactive events ----------------
                .then(literal("run")
                        .then(argument("event", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(EventCatalog.all().stream().map(EventCatalog.Def::id), b))
                                .executes(c -> runEvent(c, ""))
                                .then(argument("args", StringArgumentType.greedyString())
                                        .executes(c -> runEvent(c, StringArgumentType.getString(c, "args"))))))
                // /chunkchange endtp <player> [viewer] - sends the player to the End platform (ported EndTeleport plugin)
                .then(literal("endtp")
                        .then(argument("player", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                        ctx.getSource().getServer().getPlayerList().getPlayers().stream().map(p -> p.getScoreboardName()), b))
                                .executes(c -> endTp(c, ""))
                                .then(argument("viewer", StringArgumentType.greedyString())
                                        .executes(c -> endTp(c, StringArgumentType.getString(c, "viewer"))))))
                .then(literal("trigger")
                        .then(argument("type", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(TriggerEngine.TYPES, b))
                                .then(argument("username", StringArgumentType.word())
                                        .then(argument("count", IntegerArgumentType.integer(1, 100000))
                                                .executes(c -> trigger(c, ""))
                                                .then(argument("text", StringArgumentType.greedyString())
                                                        .executes(c -> trigger(c, StringArgumentType.getString(c, "text"))))))))
                .then(literal("alert").requires(ADMIN)
                        .then(literal("test").executes(c -> ok(c, "Showing " + com.chunkchange.alert.AlertManager.sample(4) + " SAMPLE alerts (no effects)"))
                                .then(argument("amount", IntegerArgumentType.integer(1, 8))
                                        .executes(c -> ok(c, "Showing " + com.chunkchange.alert.AlertManager.sample(IntegerArgumentType.getInteger(c, "amount")) + " SAMPLE alerts (no effects)"))))
                        .then(literal("clear").executes(c -> { com.chunkchange.alert.AlertManager.clearClients(); return ok(c, "Username alerts cleared on screen"); }))
                        .then(literal("on").executes(c -> { com.chunkchange.alert.AlertManager.config().enabled = true; com.chunkchange.alert.AlertManager.save(); return ok(c, "Username alerts ON"); }))
                        .then(literal("off").executes(c -> { com.chunkchange.alert.AlertManager.config().enabled = false; com.chunkchange.alert.AlertManager.save(); return ok(c, "Username alerts OFF"); }))
                        .then(literal("reload").executes(c -> { com.chunkchange.alert.AlertManager.load(); return ok(c, "Reloaded config/chunkchange-alerts.json"); })))
                .then(literal("stopall").executes(c -> ok(c, GameManager.emergencyStop(by(c)))))
                .then(literal("resumeevents").executes(c -> ok(c, GameManager.resumeAll(by(c)))))
                .then(literal("queue")
                        .then(literal("pause").executes(c -> { GameManager.setQueuePaused(true); return ok(c, "Event queue paused"); }))
                        .then(literal("resume").executes(c -> { GameManager.setQueuePaused(false); return ok(c, "Event queue running"); })))
                .then(literal("events").requires(ADMIN)
                        .then(literal("reload").executes(c -> { GameManager.loadConfig(); return ok(c, "Reloaded config/chunkchange-events.json"); }))
                        .then(literal("enable").then(argument("event", StringArgumentType.word()).then(argument("value", BoolArgumentType.bool()).executes(c ->
                                GameManager.setEventEnabled(StringArgumentType.getString(c, "event"), BoolArgumentType.getBool(c, "value"))
                                        ? ok(c, "Saved") : fail(c, "Unknown event"))))))

                // ---------------- votes (TikTok chat) ----------------
                .then(literal("vote")
                        .then(argument("username", StringArgumentType.word())
                                .then(argument("comment", StringArgumentType.greedyString())
                                        .executes(c -> vote(c, 1)))))
                .then(literal("votew")
                        .then(argument("username", StringArgumentType.word())
                                .then(argument("weight", IntegerArgumentType.integer(1, ConfigData.MAX_VOTE_WEIGHT_LIMIT))
                                        .then(argument("comment", StringArgumentType.greedyString())
                                                .executes(c -> vote(c, IntegerArgumentType.getInteger(c, "weight")))))))

                // ---------------- events ----------------
                .then(literal("manual")
                        .then(argument("block", BlockStateArgument.block(buildContext))
                                .executes(c -> {
                                    BlockState st = BlockStateArgument.getBlock(c, "block").getState();
                                    return out(c, ChunkChangeManager.manual(c.getSource().getServer(), st, by(c)));
                                })))
                .then(literal("jail")
                        .then(argument("username", StringArgumentType.greedyString())
                                .executes(c -> out(c, ChunkChangeManager.jail(c.getSource().getServer(),
                                        clean(StringArgumentType.getString(c, "username")))))))
                .then(literal("clear9").executes(c -> out(c, ChunkChangeManager.clear9(c.getSource().getServer(), by(c)))))

                // ---------------- blacklist ----------------
                .then(literal("blacklist")
                        .then(literal("add")
                                .then(argument("block", BlockStateArgument.block(buildContext)).executes(c -> {
                                    Block b = BlockStateArgument.getBlock(c, "block").getState().getBlock();
                                    return ChunkChangeConfig.blacklistAdd(b)
                                            ? ok(c, "Blacklisted " + ChunkChangeConfig.idOf(b))
                                            : fail(c, "Already blacklisted");
                                })))
                        .then(literal("remove")
                                .then(argument("block", BlockStateArgument.block(buildContext)).executes(c -> {
                                    Block b = BlockStateArgument.getBlock(c, "block").getState().getBlock();
                                    return ChunkChangeConfig.blacklistRemove(b)
                                            ? ok(c, "Removed from blacklist: " + ChunkChangeConfig.idOf(b))
                                            : fail(c, "Not on the blacklist");
                                })))
                        .then(literal("list").executes(c ->
                                ok(c, "Blacklist: " + String.join(", ", ChunkChangeConfig.get().blacklist))))
                        .then(literal("clear").requires(ADMIN).executes(c -> {
                            ChunkChangeConfig.blacklistClear();
                            ChunkChange.LOG.warn("[ChunkChange] Blacklist cleared by {}", by(c));
                            return ok(c, "Blacklist cleared");
                        })))

                // ---------------- streamer panel viewers ----------------
                .then(literal("streamer").requires(ADMIN)
                        .then(literal("add").then(argument("playerName", StringArgumentType.word()).executes(c -> {
                            String n = StringArgumentType.getString(c, "playerName");
                            ConfigData d = ChunkChangeConfig.get();
                            if (d.isStreamer(n)) return fail(c, n + " is already a streamer");
                            d.streamers.add(n);
                            return saved(c, "streamer added: " + n);
                        })))
                        .then(literal("remove").then(argument("playerName", StringArgumentType.word()).executes(c -> {
                            String n = StringArgumentType.getString(c, "playerName");
                            boolean removed = ChunkChangeConfig.get().streamers.removeIf(s -> s.equalsIgnoreCase(n));
                            return removed ? saved(c, "streamer removed: " + n) : fail(c, n + " is not a streamer");
                        })))
                        .then(literal("list").executes(c -> {
                            var s = ChunkChangeConfig.get().streamers;
                            return ok(c, s.isEmpty() ? "No streamers listed: every operator sees the panel"
                                    : "Streamers: " + String.join(", ", s));
                        })))

                // ---------------- protected zones ----------------
                .then(literal("protect").requires(ADMIN)
                        .then(literal("add").then(argument("radius", IntegerArgumentType.integer(0, 10000)).executes(c -> {
                            CommandSourceStack src = c.getSource();
                            BlockPos pos = BlockPos.containing(src.getPosition());
                            String dim = src.getLevel().dimension().location().toString();
                            ConfigData.Zone z = new ConfigData.Zone(dim, pos.getX(), pos.getZ(),
                                    IntegerArgumentType.getInteger(c, "radius"));
                            ChunkChangeConfig.get().protectedZones.add(z.serialize());
                            return saved(c, "protected zone added: " + z.serialize());
                        })))
                        .then(literal("list").executes(c -> {
                            var z = ChunkChangeConfig.get().protectedZones;
                            return ok(c, z.isEmpty() ? "No protected zones" : "Protected zones: " + String.join(" | ", z));
                        }))
                        .then(literal("clear").executes(c -> {
                            ChunkChangeConfig.get().protectedZones.clear();
                            return saved(c, "all protected zones removed");
                        })))

                // ---------------- event toggles + cooldowns ----------------
                .then(eventNode("event", (b, ev) -> b.then(argument("enabled", BoolArgumentType.bool()).executes(c -> {
                    boolean v = BoolArgumentType.getBool(c, "enabled");
                    ChunkChangeConfig.get().events.put(ev, v);
                    return saved(c, "event " + ev + " = " + (v ? "enabled" : "disabled"));
                }))).requires(ADMIN))
                .then(eventNode("cooldown", (b, ev) -> b.then(argument("seconds", IntegerArgumentType.integer(0, ConfigData.MAX_COOLDOWN_SECONDS)).executes(c -> {
                    int v = IntegerArgumentType.getInteger(c, "seconds");
                    ChunkChangeConfig.get().cooldowns.put(ev, v);
                    return saved(c, "cooldown " + ev + " = " + v + "s");
                }))).requires(ADMIN))

                // ---------------- misc admin ----------------
                .then(literal("reload").requires(ADMIN).executes(c -> {
                    ChunkChangeConfig.load();
                    ChunkChangeManager.onConfigChanged();
                    ChunkChange.LOG.info("[ChunkChange] Config reloaded by {}", by(c));
                    return ok(c, "Config reloaded from config/chunkchange.json");
                }))
                .then(literal("dashboard").requires(ADMIN).executes(c -> {
                    ConfigData d = ChunkChangeConfig.get();
                    if (!d.dashboardEnabled) return fail(c, "Private dashboard is disabled (dashboardEnabled=false)");
                    PrivateDashboard.logUrl();
                    // The URL contains a secret token, so it is never printed in chat (chat may be on stream).
                    return ok(c, "Private dashboard " + (PrivateDashboard.isRunning() ? "is running" : "is NOT running")
                            + " on 127.0.0.1:" + d.dashboardPort + ". Full URL is in the server console / logs "
                            + "and config/chunkchange-dashboard-url.txt");
                }))
                .then(literal("selftest").requires(ADMIN).executes(c -> {
                    var lines = SelfTest.run();
                    boolean allOk = true;
                    for (String l : lines) {
                        msg(c, l);
                        if (l.startsWith("FAIL")) allOk = false;
                    }
                    return allOk ? 1 : 0;
                }))

                // ---------------- config ----------------
                .then(configNode(buildContext)));
    }

    private interface EventBody {
        void attach(LiteralArgumentBuilder<CommandSourceStack> eventLiteral, String event);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> eventNode(String name, EventBody body) {
        LiteralArgumentBuilder<CommandSourceStack> root = literal(name);
        for (String ev : ConfigData.EVENTS) {
            LiteralArgumentBuilder<CommandSourceStack> e = literal(ev);
            body.attach(e, ev);
            root.then(e);
        }
        return root;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> configNode(CommandBuildContext ctx) {
        LiteralArgumentBuilder<CommandSourceStack> cfg = literal("config").requires(ADMIN);

        cfg.then(literal("target").then(argument("playerName", StringArgumentType.word()).executes(c -> {
            String n = StringArgumentType.getString(c, "playerName");
            boolean reset = n.equalsIgnoreCase("none");
            ChunkChangeConfig.get().target = reset ? "" : n;
            return saved(c, "target = " + (reset ? "(first online player)" : n));
        })));
        cfg.then(intSetting("voteduration", ConfigData.MIN_VOTE_SECONDS, ConfigData.MAX_VOTE_SECONDS,
                v -> ChunkChangeConfig.get().voteDuration = v, "s (applies from next round)"));
        cfg.then(intSetting("intermission", 0, ConfigData.MAX_INTERMISSION_SECONDS,
                v -> ChunkChangeConfig.get().intermissionSeconds = v, "s break between rounds"));
        cfg.then(intSetting("jailduration", ConfigData.MIN_JAIL_SECONDS, ConfigData.MAX_JAIL_SECONDS_LIMIT,
                v -> ChunkChangeConfig.get().jailDuration = v, "s (capped by maxjail)"));
        cfg.then(intSetting("maxjail", 10, ConfigData.MAX_JAIL_SECONDS_LIMIT,
                v -> ChunkChangeConfig.get().maxJailSeconds = v, "s"));
        cfg.then(intSetting("maxvoteweight", 1, ConfigData.MAX_VOTE_WEIGHT_LIMIT,
                v -> ChunkChangeConfig.get().maxVoteWeight = v, ""));
        cfg.then(intSetting("maxqueuedjobs", ConfigData.MIN_QUEUED_JOBS, ConfigData.MAX_QUEUED_JOBS,
                v -> ChunkChangeConfig.get().maxQueuedJobs = v, " chunk jobs"));
        cfg.then(intSetting("jobbudgetms", ConfigData.MIN_JOB_BUDGET_MS, ConfigData.MAX_JOB_BUDGET_MS,
                v -> ChunkChangeConfig.get().jobBudgetMs = v, " ms per tick"));
        cfg.then(intSetting("hudx", -4000, 4000, v -> ChunkChangeConfig.get().hudX = v, ""));
        cfg.then(intSetting("hudy", -4000, 4000, v -> ChunkChangeConfig.get().hudY = v, ""));
        cfg.then(intSetting("jailhudx", -4000, 4000, v -> ChunkChangeConfig.get().jailHudX = v, ""));
        cfg.then(intSetting("jailhudy", -4000, 4000, v -> ChunkChangeConfig.get().jailHudY = v, ""));
        cfg.then(boolSetting("hudenabled", v -> ChunkChangeConfig.get().hudEnabled = v));
        cfg.then(boolSetting("autostartonjoin", v -> ChunkChangeConfig.get().autoStartOnJoin = v));
        cfg.then(boolSetting("ttsenabled", v -> ChunkChangeConfig.get().ttsEnabled = v));
        cfg.then(boolSetting("announcewinner", v -> ChunkChangeConfig.get().announceWinner = v));
        cfg.then(boolSetting("jailpopup", v -> ChunkChangeConfig.get().jailPopupEnabled = v));
        cfg.then(literal("hudscale").then(argument("value", FloatArgumentType.floatArg(0.25f, 8.0f)).executes(c -> {
            float v = FloatArgumentType.getFloat(c, "value");
            ChunkChangeConfig.get().hudScale = v;
            return saved(c, "hudscale = " + v);
        })));

        LiteralArgumentBuilder<CommandSourceStack> mode = literal("panelmode");
        for (ConfigData.PanelMode m : ConfigData.PanelMode.values()) {
            mode.then(literal(m.name().toLowerCase(Locale.ROOT)).executes(c -> {
                ChunkChangeConfig.get().panelMode = m.name();
                return saved(c, "panelmode = " + m);
            }));
        }
        cfg.then(mode);

        LiteralArgumentBuilder<CommandSourceStack> anchor = literal("panelanchor");
        for (PanelAnchor a : PanelAnchor.values()) {
            anchor.then(literal(a.name().toLowerCase(Locale.ROOT)).executes(c -> {
                ChunkChangeConfig.get().panelAnchor = a.name();
                return saved(c, "panelanchor = " + a);
            }));
        }
        cfg.then(anchor);
        return cfg;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> intSetting(String name, int min, int max,
                                                                         Consumer<Integer> setter, String unit) {
        return literal(name).then(argument("value", IntegerArgumentType.integer(min, max)).executes(c -> {
            int v = IntegerArgumentType.getInteger(c, "value");
            setter.accept(v);
            return saved(c, name + " = " + v + unit);
        }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> boolSetting(String name, Consumer<Boolean> setter) {
        return literal(name).then(argument("value", BoolArgumentType.bool()).executes(c -> {
            boolean v = BoolArgumentType.getBool(c, "value");
            setter.accept(v);
            return saved(c, name + " = " + v);
        }));
    }

    // ---------------- helpers ----------------

    private static int vote(CommandContext<CommandSourceStack> c, int weight) {
        String user = StringArgumentType.getString(c, "username");
        String comment = StringArgumentType.getString(c, "comment");
        // Every chat comment the launcher sends as a vote also shows on the LIVE chat phone. Saved launcher setups from
        // before "any chat -> phone chats" existed only send the vote; PhoneChat drops the copy when both routes arrive.
        try {
            com.chunkchange.phone.PhoneChat.forward(c.getSource().getServer(),
                    new com.chunkchange.game.TriggerEngine.LiveEvent("chat", user, "", "", comment, 1, false, false, ""));
        } catch (RuntimeException e) {
            ChunkChange.LOG.warn("[ChunkChange] Phone chat line from a vote failed", e);
        }
        Block b = ChunkChangeManager.vote(user, comment, weight);
        if (b == null) return 0; // silent: chat noise / duplicate / not voting
        return ok(c, user + " voted " + BlockVoteMatcher.displayName(b) + (weight > 1 ? " x" + weight : ""));
    }


    /**
     * /chunkchange run <event> [username] [gift=Galaxy count=5 value=5000] [key=value ...]
     * The free text is the viewer who paid (the launcher sends {username}); it is credited on screen.
     */
    /** /chunkchange endtp <player> [viewer] */
    private static int endTp(CommandContext<CommandSourceStack> c, String viewer) {
        String name = StringArgumentType.getString(c, "player");
        ServerPlayer target = c.getSource().getServer().getPlayerList().getPlayerByName(name);
        if (target == null) return fail(c, "No online player named " + name);
        boolean dead = target.isDeadOrDying();
        String why = GameManager.endTeleport(target, viewer.trim());
        if (why != null) return fail(c, why);
        return ok(c, dead
                ? target.getScoreboardName() + " is dead: they will be sent to the End when they respawn"
                : "Sent " + target.getScoreboardName() + " to the End");
    }

    private static int runEvent(CommandContext<CommandSourceStack> c, String args) {
        String id = StringArgumentType.getString(c, "event").toLowerCase(Locale.ROOT);
        if (!EventCatalog.exists(id)) return fail(c, "Unknown event '" + id + "'. Try tab-completion.");
        com.chunkchange.alert.CommandArgs a = com.chunkchange.alert.CommandArgs.parse(args);
        if (!com.chunkchange.alert.RecentIds.COMMANDS.firstTime(a.msgId, System.currentTimeMillis())) {
            return ok(c, "Duplicate event ignored (msgid " + a.msgId + ")");
        }
        Map<String, String> p = new LinkedHashMap<>(a.params);
        String user;
        com.chunkchange.alert.Attribution att = attribution(c, a, "command:" + id);
        if (att != null) {
            user = att.shown(com.chunkchange.alert.AlertManager.config().useDisplayName);
            p.put(com.chunkchange.alert.Attribution.PARAM, Long.toString(att.id()));
        } else {
            user = by(c);
        }
        p.putIfAbsent("by", user);
        if (!GameManager.submit(id, p, "command", user)) {
            if (att != null) com.chunkchange.alert.AlertManager.onExecuted(id, p, false, "event queue full", "command");
            return fail(c, "Event queue is full - try again");
        }
        return ok(c, "Queued " + EventCatalog.get(id).label() + (att != null ? " for " + att.user() : ""));
    }

    /**
     * Who paid for a command-triggered event. A username in the command -> that viewer. No username but the command
     * came over RCON (the launcher) -> a real event with missing sender data: fallback name, logged. A streamer typing
     * the command in game/console with no username -> no attribution (no viewer alert).
     */
    static com.chunkchange.alert.Attribution attribution(CommandContext<CommandSourceStack> c,
                                                         com.chunkchange.alert.CommandArgs a, String source) {
        boolean rcon = "Rcon".equalsIgnoreCase(c.getSource().getTextName());
        if (a.user.isEmpty() && !rcon) return null;
        return com.chunkchange.alert.AlertManager.register(a.user, a.nick, a.gift, a.giftCount, a.value, source,
                com.chunkchange.alert.AlertManager.config().commandEventsArePaid, a.msgId);
    }

    /** /chunkchange trigger <type> <user> <count> [gift name / chat text] -> runs the configured mappings. */
    private static int trigger(CommandContext<CommandSourceStack> c, String text) {
        String type = StringArgumentType.getString(c, "type").toLowerCase(Locale.ROOT);
        String user = clean(StringArgumentType.getString(c, "username"));
        int count = IntegerArgumentType.getInteger(c, "count");
        String evType = switch (type) {
            case "gift", "gift_streak" -> "gift";
            case "command" -> "chat";
            default -> type;
        };
        if (!TriggerEngine.TYPES.contains(type)) return fail(c, "Unknown trigger type. Use: " + String.join(", ", TriggerEngine.TYPES));
        String chat = type.equals("command") && !text.startsWith("!") ? "!" + text : text;
        // optional extras after the gift name: value=<diamonds> nick=<Display_Name> msgid=<id>
        String extra = "";
        long value = 0;
        String nick = "", msgId = "";
        if (evType.equals("gift") && text.contains("=")) {
            com.chunkchange.alert.CommandArgs a = com.chunkchange.alert.CommandArgs.parse(text);
            extra = a.user;               // the gift name is the free text here
            value = a.value;
            nick = a.nick;
            msgId = a.msgId;
        } else if (evType.equals("gift")) {
            extra = text;
        }
        TriggerEngine.LiveEvent ev = new TriggerEngine.LiveEvent(evType, user, extra.trim(), "",
                evType.equals("chat") ? chat : "", count, false, true, msgId, nick, value);
        if (!GameManager.onLiveEvent(ev)) return fail(c, "Trigger inbox full - try again");
        return 1; // silent on success (gift spam must not flood the console)
    }

    /** Who ran the command (for logs). */
    private static String by(CommandContext<CommandSourceStack> c) {
        return c.getSource().getTextName();
    }

    /** Strip anything odd from TikTok names before they are shown or logged. */
    private static String clean(String s) {
        String t = s.replaceAll("[\\p{Cntrl}§]", "").trim();
        if (t.length() > 32) t = t.substring(0, 32);
        return t.isEmpty() ? "someone" : t;
    }

    private static int out(CommandContext<CommandSourceStack> c, ChunkChangeManager.Outcome o) {
        return o.ok() ? ok(c, o.message()) : fail(c, o.message());
    }

    private static int saved(CommandContext<CommandSourceStack> c, String m) {
        ChunkChangeConfig.save();
        ChunkChangeManager.onConfigChanged();
        ChunkChange.LOG.info("[ChunkChange] Config change by {}: {}", by(c), m);
        return ok(c, "Config saved: " + m);
    }

    private static void msg(CommandContext<CommandSourceStack> c, String m) {
        c.getSource().sendSuccess(() -> Component.literal("[ChunkChange] " + m), false);
    }

    private static int ok(CommandContext<CommandSourceStack> c, String m) {
        msg(c, m);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String m) {
        c.getSource().sendFailure(Component.literal("[ChunkChange] " + m));
        return 0;
    }
}
