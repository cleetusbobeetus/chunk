package dev.goku.fabric;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.*;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class GokuSummonMod implements ModInitializer {
    private static final List<Fight> FIGHTS = new ArrayList<>();
    private static int maxActive = 3;
    private static int phaseSeconds = 15;
    private static final Map<String,SoundEvent> SOUNDS=new HashMap<>();

    @Override public void onInitialize() {
        // Never register these: a registered sound makes Fabric refuse every player whose game does not have this mod.
        // Unregistered sounds are sent by name and play from the server resource pack.
        for(String key:List.of("aura","powerup","ui_burst","sb_voice","sb_energy","kamehameha","ui_theme","arrive","strong")){var id=ResourceLocation.fromNamespaceAndPath("goku",key);SOUNDS.put(key,SoundEvent.createVariableRangeEvent(id));}
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> {
            dispatcher.register(literal("goku").requires(s -> s.hasPermission(2))
                .then(literal("summon").executes(c -> { ServerPlayer p=actor(c.getSource()); if(p==null)return fail(c.getSource(),"No player is online to summon Abdul near."); return summon(c.getSource(),p,p,""); })
                    .then(argument("player", StringArgumentType.word()).executes(c -> {
                        ServerPlayer target = find(c.getSource().getServer(), StringArgumentType.getString(c, "player"));
                        if (target == null) return fail(c.getSource(), "Player not found.");
                        ServerPlayer sender=actor(c.getSource()); return summon(c.getSource(),sender==null?target:sender, target, "");
                    }).then(argument("viewer", StringArgumentType.greedyString()).executes(c -> {
                        ServerPlayer target = find(c.getSource().getServer(), StringArgumentType.getString(c, "player"));
                        if (target == null) return fail(c.getSource(), "Player not found.");
                        ServerPlayer sender=actor(c.getSource()); return summon(c.getSource(),sender==null?target:sender, target, StringArgumentType.getString(c, "viewer"));
                    }))))
                .then(literal("mui").executes(c->{ServerPlayer p=actor(c.getSource());if(p==null)return fail(c.getSource(),"No player is online to summon Abdul near.");return summon(c.getSource(),p,p,"",4);}).then(argument("player", StringArgumentType.word()).executes(c -> {
                    ServerPlayer target = find(c.getSource().getServer(), StringArgumentType.getString(c, "player"));
                    if (target == null) return fail(c.getSource(), "Player not found.");
                    ServerPlayer sender=actor(c.getSource()); return summon(c.getSource(),sender==null?target:sender, target, "", 4);
                })))
                .then(literal("juggle").executes(c -> { for (Fight f : FIGHTS) f.juggle = 30; c.getSource().sendSuccess(() -> Component.literal("Abdul's juggle combo triggered."), false); return 1; }))
                .then(literal("arena").executes(c -> { ServerPlayer p=actor(c.getSource());if(p==null)return fail(c.getSource(),"No player is online to build an arena around.");buildArena(p); c.getSource().sendSuccess(() -> Component.literal("Abdul test arena built here, with a marked escape lane to the east."), false); return 1; }))
                .then(literal("stop").executes(c -> { int n = FIGHTS.size(); FIGHTS.forEach(Fight::stop); FIGHTS.clear(); c.getSource().sendSuccess(() -> Component.literal("Removed " + n + " Abdul(s)."), false); return 1; }))
                .then(literal("clear").executes(c -> { FIGHTS.forEach(Fight::stop); FIGHTS.clear(); return 1; }))
                .then(literal("reload").executes(c -> { loadConfig(c.getSource().getServer()); c.getSource().sendSuccess(() -> Component.literal("Abdul config reloaded."), false); return 1; }))
            );
            dispatcher.register(literal("gokusummon").redirect(dispatcher.getRoot().getChild("goku")));
            // /abdul summons Abdul straight away: /abdul, /abdul <player>, /abdul <player> <viewer>.
            dispatcher.register(literal("abdul").requires(s -> s.hasPermission(2))
                .executes(c -> { ServerPlayer p = actor(c.getSource()); if (p == null) return fail(c.getSource(), "No player is online to summon Abdul near."); return summon(c.getSource(), p, p, ""); })
                .then(argument("player", StringArgumentType.word()).executes(c -> summonTarget(c, ""))
                    .then(argument("viewer", StringArgumentType.greedyString()).executes(c -> summonTarget(c, StringArgumentType.getString(c, "viewer"))))));
        });
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        ServerTickEvents.END_SERVER_TICK.register(server -> { if (server.getTickCount() == 1) loadConfig(server); });
    }

    private static int summon(net.minecraft.commands.CommandSourceStack source, ServerPlayer sender, ServerPlayer target, String viewer) {
        return summon(source, sender, target, viewer, 0);
    }

    /** Reports the result to the command's source: chat for a player, the RCON reply for the launcher. */
    private static int summon(net.minecraft.commands.CommandSourceStack source, ServerPlayer sender, ServerPlayer target, String viewer, int initialPhase) {
        if (FIGHTS.size() >= maxActive) { source.sendFailure(Component.literal("§cMaximum active Abdul summons reached (" + maxActive + "). Wait for a fight to end or use /goku stop.")); return 0; }
        ServerLevel targetLevel = (ServerLevel) target.level();
        Zombie actor = EntityType.ZOMBIE.create(targetLevel, EntitySpawnReason.COMMAND);
        if (actor == null) { source.sendFailure(Component.literal("§cAbdul could not be spawned here.")); return 0; }
        actor.setPos(target.getX() + 4, target.getY(), target.getZ() + 4);
        actor.setCustomName(Component.literal(viewer.isBlank() ? "§6§lABDUL" : "§6§lABDUL §7(by " + viewer + ")"));
        actor.setCustomNameVisible(true);
        actor.addTag("goku_summon");
        actor.setPersistenceRequired();
        actor.setCanPickUpLoot(false);
        // This invisible zombie is only Abdul's combat hitbox. Its armor would still render
        // through invisibility, making the summon look like a zombie underneath the display rig.
        actor.setInvisible(true);
        actor.setSilent(true);
        actor.getAttribute(Attributes.ARMOR).setBaseValue(11);
        actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(160);
        actor.setHealth(160);
        actor.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(12);
        actor.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.42);
        actor.setTarget(target);
        targetLevel.addFreshEntity(actor);
        // Credit the viewer who sent the gift (shown on Abdul's name), not whoever ran the command.
        Fight fight = new Fight(actor, target, viewer.isBlank() ? sender.getName().getString() : viewer, initialPhase);
        FIGHTS.add(fight); fight.start();
        playSound(targetLevel,actor,"arrive",1f,1f);
        String done = "§6Abdul summoned on " + target.getName().getString() + (viewer.isBlank() ? "" : " by " + viewer);
        source.sendSuccess(() -> Component.literal(done), false);
        return 1;
    }

    private void tick(MinecraftServer server) {
        Iterator<Fight> it = FIGHTS.iterator();
        while (it.hasNext()) { Fight f = it.next(); if (!f.tick(server)) { f.stop(); it.remove(); } }
    }

    private static void loadConfig(MinecraftServer server) {
        try {
            var path = server.getServerDirectory().resolve("config/gokusummon.properties");
            if (!java.nio.file.Files.exists(path)) {
                java.nio.file.Files.createDirectories(path.getParent());
                java.nio.file.Files.writeString(path, "# Fabric Abdul summon settings\nmax-active=3\nphase-seconds=15\npunch-damage=12\n");
            }
            Properties p = new Properties(); try (var in = java.nio.file.Files.newInputStream(path)) { p.load(in); }
            maxActive = Math.max(1, Math.min(20, Integer.parseInt(p.getProperty("max-active", "3"))));
            phaseSeconds = Math.max(2, Math.min(600, Integer.parseInt(p.getProperty("phase-seconds", "15"))));
        } catch (Exception e) { System.err.println("[Abdul] Could not load config: " + e); }
    }

    /** /abdul <player> [viewer]: summon on a named player, credited to the sender (or the target when run from the console). */
    private static int summonTarget(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c, String viewer) {
        ServerPlayer target = find(c.getSource().getServer(), StringArgumentType.getString(c, "player"));
        if (target == null) return fail(c.getSource(), "Player not found.");
        ServerPlayer sender = actor(c.getSource());
        return summon(c.getSource(), sender == null ? target : sender, target, viewer);
    }

    private static ServerPlayer find(MinecraftServer server, String name) { return server.getPlayerList().getPlayerByName(name); }
    private static ServerPlayer actor(net.minecraft.commands.CommandSourceStack source){ServerPlayer p=source.getPlayer();return p!=null?p:source.getServer().getPlayerList().getPlayers().stream().findFirst().orElse(null);}
    private static void playSound(ServerLevel level,net.minecraft.world.entity.Entity at,String key,float volume,float pitch){SoundEvent sound=SOUNDS.get(key);if(sound!=null)level.playSound(null,at.getX(),at.getY(),at.getZ(),sound,SoundSource.HOSTILE,volume,pitch);}
    private static int fail(net.minecraft.commands.CommandSourceStack source, String msg) { source.sendFailure(Component.literal("§c" + msg)); return 0; }
    private static void buildArena(ServerPlayer player) {
        ServerLevel level=(ServerLevel)player.level(); BlockPos center=player.blockPosition();
        for(int x=-10;x<=10;x++) for(int z=-10;z<=10;z++) level.setBlock(center.offset(x,-1,z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(),3);
        for(int x=1;x<=100;x++) { BlockPos marker=center.offset(x,-1,0); level.setBlock(marker, x%10==0?Blocks.GOLD_BLOCK.defaultBlockState():Blocks.GRAY_CONCRETE.defaultBlockState(),3); }
        player.teleportTo(center.getX()+.5,center.getY(),center.getZ()+.5);
    }

    private static final class Fight {
        final Zombie goku; final ServerPlayer target; final String viewer; final ServerBossEvent bar;
        int age, phase, juggle = 0, kameCooldown = 80; boolean stopped;
        final List<ItemDisplay> parts=new ArrayList<>();
        final String[] forms = {"BASE", "SHIELD OPEN", "RIFT FORM", "CORE BURST", "STONE ARRAY", "WARDEN UNBOUND"};
        Fight(Zombie goku, ServerPlayer target, String viewer, int initialPhase) { this.goku=goku; this.target=target; this.viewer=viewer; this.phase=initialPhase; this.bar=new ServerBossEvent(Component.literal("§6ABDUL"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS); }
        void start() { bar.addPlayer(target); spawnRig(); if(phase>0) transform(); target.sendSystemMessage(Component.literal("§6Abdul has arrived! Prepare for the fight.")); }
        void spawnRig(){ServerLevel level=(ServerLevel)goku.level();ItemDisplay d=EntityType.ITEM_DISPLAY.create(level,EntitySpawnReason.COMMAND);if(d!=null){ItemStack stack=new ItemStack(Items.PAPER);stack.set(DataComponents.ITEM_MODEL,ResourceLocation.fromNamespaceAndPath("abdul","rift_warden"));d.setItemStack(stack);d.setItemTransform(ItemDisplayContext.NONE);d.setBillboardConstraints(net.minecraft.world.entity.Display.BillboardConstraints.FIXED);d.setNoGravity(true);d.addTag("goku_summon");level.addFreshEntity(d);parts.add(d);}moveRig();}
        void moveRig(){if(parts.isEmpty())return;ItemDisplay d=parts.get(0);d.setPos(goku.getX(),goku.getY(),goku.getZ());d.setYRot(goku.getYRot());}
        void transform(){ /* one Rift Warden model for every form; the forms change the name and the fight only */ }
        boolean tick(MinecraftServer server) {
            if (!goku.isAlive() || !target.isAlive() || !goku.level().dimension().equals(target.level().dimension())) return false;
            age++;
            if (age % 10 == 0) { goku.setTarget(target); double p = Math.min(1, goku.getHealth()/goku.getMaxHealth()); bar.setProgress((float)p); }
            if (age % (phaseSeconds*20) == 0 && phase < forms.length-1) { phase++; goku.setCustomName(Component.literal("§e§l" + forms[phase] + " ABDUL")); goku.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(12 + phase*4); transform(); playSound((ServerLevel)goku.level(),goku,phase>=4?"ui_burst":"powerup",1f,1f); target.sendSystemMessage(Component.literal("§6Abdul transforms: §f" + forms[phase])); }
            moveRig();
            ServerLevel level = (ServerLevel)goku.level();
            if (age % 4 == 0) level.sendParticles(phase >= 4 ? ParticleTypes.END_ROD : ParticleTypes.FLAME, goku.getX(), goku.getY()+1, goku.getZ(), 5+phase*2, .45,.7,.45,.015);
            if (juggle > 0) { juggle--; if (age % 5 == 0) { target.hurtServer(level, level.damageSources().mobAttack(goku), 2+phase); target.setDeltaMovement(target.getDeltaMovement().add(0,.25,0)); } }
            if (kameCooldown-- <= 0 && goku.distanceToSqr(target) > 25 && goku.distanceToSqr(target) < 1600) { kame(level); kameCooldown=160; }
            return true;
        }
        void kame(ServerLevel level) {
            Vec3 start=goku.position().add(0,1.2,0), direction=target.position().subtract(start).normalize();
            playSound(level,goku,"kamehameha",1f,1f);
            for (int i=1;i<=24;i++) { Vec3 p=start.add(direction.scale(i)); level.sendParticles(ParticleTypes.END_ROD,p.x,p.y,p.z,4,0.18,0.18,0.18,.02); if (i%4==0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK,p.x,p.y,p.z,8,.3,.3,.3,.03); }
            if (target.distanceToSqr(start.add(direction.scale(24)))<100) target.hurtServer(level, level.damageSources().mobAttack(goku), 12+phase*5);
            level.explode(goku, target.getX(), target.getY(), target.getZ(), 1.4f+phase*.25f, net.minecraft.world.level.Level.ExplosionInteraction.NONE);
            target.sendSystemMessage(Component.literal("§bRIFT BLAST!"));
        }
        void stop() { if (stopped) return; stopped=true; bar.removeAllPlayers(); parts.forEach(d -> d.discard()); if(goku.isAlive()) goku.discard(); }
    }
}
