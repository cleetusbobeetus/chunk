package dev.witherstorm.fabric;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.util.*;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class WitherStormMod implements ModInitializer {
    private static final List<Storm> STORMS = new ArrayList<>();
    private static MinecraftServer SERVER;
    private static int maxStorms = 5;
    private static int phaseSeconds = 120;
    private static double maxSize = 4.0;
    // Minecraft blocks are about one meter tall: 200 feet is approximately 61 blocks.
    private static final double HOVER_HEIGHT = 61.0;
    private static final List<SoundEvent> THEME = new ArrayList<>();

    @Override public void onInitialize() {
        for(int i=0;i<122;i++){ResourceLocation id=ResourceLocation.fromNamespaceAndPath("witherstorm","theme_s"+i);THEME.add(Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createVariableRangeEvent(id)));}
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> {
            dispatcher.register(literal("witherstorm").requires(s -> s.hasPermission(2))
                .then(literal("summon").executes(c -> summon(actor(c.getSource()), null, ""))
                    .then(argument("player", StringArgumentType.word()).executes(c -> summon(actor(c.getSource()), StringArgumentType.getString(c, "player"), ""))
                        .then(argument("viewer", StringArgumentType.greedyString()).executes(c -> summon(actor(c.getSource()), StringArgumentType.getString(c, "player"), StringArgumentType.getString(c, "viewer"))))))
                .then(literal("grow").executes(c -> { STORMS.forEach(Storm::grow); return msg(actor(c.getSource()), "The Wither Storm will grow."); }))
                .then(literal("final").executes(c -> { STORMS.forEach(s -> s.toFinal = true); return msg(actor(c.getSource()), "The Wither Storm will grow to its final phase."); }))
                .then(literal("max").executes(c -> { STORMS.forEach(s -> s.toFinal = true); return 1; }))
                .then(literal("abduct").executes(c -> abduct(actor(c.getSource()), null)).then(argument("player", StringArgumentType.word()).executes(c -> abduct(actor(c.getSource()), StringArgumentType.getString(c, "player")))))
                .then(literal("tractor").executes(c -> abduct(actor(c.getSource()), null)))
                .then(literal("eat").executes(c -> abduct(actor(c.getSource()), null)))
                .then(literal("beam").executes(c -> { STORMS.forEach(Storm::fireBeam); return msg(actor(c.getSource()), "Wither Storm beams fired."); })
                    .then(argument("count", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,10)).executes(c -> { int n=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"count"); STORMS.forEach(s->{for(int i=0;i<n;i++)s.fireBeam();}); return 1; })))
                .then(literal("shoot").executes(c -> { STORMS.forEach(Storm::fireBeam); return 1; }))
                .then(literal("kill").executes(c -> { int n=STORMS.size(); STORMS.forEach(Storm::stop); STORMS.clear(); return msg(actor(c.getSource()), "Destroyed " + n + " Wither Storm(s)."); })
                    .then(argument("which", StringArgumentType.word()).executes(c -> removeOne(actor(c.getSource()), StringArgumentType.getString(c,"which")))))
                .then(literal("remove").executes(c -> { STORMS.forEach(Storm::stop); STORMS.clear(); return 1; }))
                .then(literal("despawn").executes(c -> { STORMS.forEach(Storm::stop); STORMS.clear(); return 1; }))
                .then(literal("damage").then(argument("amount", DoubleArgumentType.doubleArg(0,100000)).executes(c->{double d=DoubleArgumentType.getDouble(c,"amount"); STORMS.forEach(s->s.damage(d)); return 1;})).executes(c->{STORMS.forEach(s->s.damage(50));return 1;}))
                .then(literal("hurt").executes(c->{STORMS.forEach(s->s.damage(50));return 1;}))
                .then(literal("heal").executes(c->{STORMS.forEach(s->s.heal(100));return 1;}).then(argument("amount",DoubleArgumentType.doubleArg(0,100000)).executes(c->{double d=DoubleArgumentType.getDouble(c,"amount");STORMS.forEach(s->s.heal(d));return 1;})))
                .then(literal("size").executes(c -> msg(actor(c.getSource()), "Size multiplier: " + (STORMS.isEmpty()?1:STORMS.getLast().size)))
                    .then(argument("multiplier", DoubleArgumentType.doubleArg(.1, 4)).executes(c -> { double d=Math.min(maxSize,DoubleArgumentType.getDouble(c,"multiplier")); STORMS.forEach(s->s.setSize(d)); return msg(actor(c.getSource()),"Wither Storm size set to "+d+"x."); })))
                .then(literal("scale").then(argument("multiplier",DoubleArgumentType.doubleArg(.1,4)).executes(c->{double d=DoubleArgumentType.getDouble(c,"multiplier"); STORMS.forEach(s->s.setSize(d));return 1;})))
                .then(literal("status").executes(c -> { if(STORMS.isEmpty()) return msg(actor(c.getSource()),"No Wither Storm is active."); int i=1; for(Storm s:STORMS){final int index=i++;c.getSource().sendSuccess(()->Component.literal("Wither Storm #"+index+" phase "+s.phase+"/7 health "+Math.round(s.entity.getHealth())+"/"+Math.round(s.entity.getMaxHealth())+" blocks absorbed "+s.absorbed),false);} return 1; }))
                .then(literal("music").executes(c -> {ServerPlayer p=actor(c.getSource());if(p==null)return msg(null,"No player is online to hear the theme.");playTheme(p,0);return msg(p,"Wither Storm theme started.");}))
                .then(literal("pack").executes(c -> msg(actor(c.getSource()),"Install WitherStorm-Fabric on clients to load the bundled Wither Storm assets.")))
                .then(literal("reload").executes(c->{load(c.getSource().getServer());return msg(actor(c.getSource()),"Wither Storm config reloaded.");}))
            );
            dispatcher.register(literal("ws").redirect(dispatcher.getRoot().getChild("witherstorm")));
            dispatcher.register(literal("wstorm").redirect(dispatcher.getRoot().getChild("witherstorm")));
        });
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        ServerTickEvents.END_SERVER_TICK.register(s->{if(s.getTickCount()==1)load(s);});
    }

    private static int summon(ServerPlayer sender, String name, String viewer) {
        ServerPlayer target = name == null ? sender : SERVER.getPlayerList().getPlayerByName(name);
        if (target == null) return msg(sender, "Player not found.");
        while (STORMS.size() >= maxStorms) { STORMS.removeFirst().stop(); sender.sendSystemMessage(Component.literal("Oldest Wither Storm removed to make room.")); }
        ServerLevel targetLevel=(ServerLevel)target.level();
        WitherBoss boss=EntityType.WITHER.create(targetLevel, net.minecraft.world.entity.EntitySpawnReason.COMMAND); if(boss==null)return 0;
        boss.setPos(target.getX()+10,hoverY(targetLevel,target.getY()),target.getZ()+10); boss.setCustomName(Component.literal("§5§lWITHER STORM"+(viewer.isBlank()?"":" §7(by "+viewer+")"))); boss.setCustomNameVisible(true); boss.setPersistenceRequired(); boss.addTag("witherstorm_fabric"); boss.setInvulnerableTicks(0); boss.setInvisible(true);
        boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1200); boss.setHealth(1200); boss.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(30); boss.getAttribute(Attributes.FLYING_SPEED).setBaseValue(.16);
        targetLevel.addFreshEntity(boss);
        Storm storm=new Storm(boss,target); STORMS.add(storm); storm.start();
        sender.sendSystemMessage(Component.literal("§5The Wither Storm is being summoned near "+target.getName().getString()+"!")); return 1;
    }
    private static int abduct(ServerPlayer sender,String name){ if(STORMS.isEmpty())return msg(sender,"No Wither Storm is active."); ServerPlayer p=name==null?sender:SERVER.getPlayerList().getPlayerByName(name); if(p==null)return msg(sender,"Player not found."); Storm s=STORMS.getLast(); if(s.phase<7)s.toFinal=true; p.teleportTo((ServerLevel)s.entity.level(),s.entity.getX(),s.entity.getY()+1,s.entity.getZ(),Set.of(),p.getYRot(),p.getXRot(),true); p.addTag("witherstorm_abducted"); p.sendSystemMessage(Component.literal("§5The Wither Storm's tractor beam has seized you!")); return 1; }
    private static int removeOne(ServerPlayer p,String which){ if(STORMS.isEmpty())return msg(p,"No Wither Storm is active."); Storm s=which.equalsIgnoreCase("oldest")?STORMS.removeFirst():STORMS.removeLast();s.stop();return 1; }
    private static ServerPlayer actor(net.minecraft.commands.CommandSourceStack source){SERVER=source.getServer();ServerPlayer p=source.getPlayer();return p!=null?p:SERVER.getPlayerList().getPlayers().stream().findFirst().orElse(null);}
    private static void playTheme(ServerPlayer player,int segment){if(THEME.isEmpty())return;((ServerLevel)player.level()).playSound(null,player.getX(),player.getY(),player.getZ(),THEME.get(Math.floorMod(segment,THEME.size())),SoundSource.RECORDS,1f,1f);}
    private static int msg(ServerPlayer p,String text){if(p!=null)p.sendSystemMessage(Component.literal("§5"+text));else System.out.println("[WitherStorm] "+text);return 1;}
    private void tick(MinecraftServer server){SERVER=server;Iterator<Storm> it=STORMS.iterator();while(it.hasNext()){Storm s=it.next();if(!s.tick()){s.stop();it.remove();}}}
    private static void load(MinecraftServer s){try{var p=s.getServerDirectory().resolve("config/witherstorm.properties");if(!Files.exists(p)){Files.createDirectories(p.getParent());Files.writeString(p,"# Fabric WitherStorm settings\nmax-storms=5\nphase-seconds=120\nmax-size-multiplier=4\nabsorb-radius=5\n");}Properties x=new Properties();try(var in=Files.newInputStream(p)){x.load(in);}maxStorms=clamp(Integer.parseInt(x.getProperty("max-storms","5")),1,12);phaseSeconds=clamp(Integer.parseInt(x.getProperty("phase-seconds","120")),15,1800);maxSize=Double.parseDouble(x.getProperty("max-size-multiplier","4"));}catch(Exception e){System.err.println("[WitherStorm] Could not load config: "+e);}}
    private static int clamp(int n,int min,int max){return Math.max(min,Math.min(max,n));}

    private static final class Storm {
        final WitherBoss entity; final ServerPlayer target; final ServerBossEvent bar; int age=0,phase=1,absorbed=0,growRequests=0,musicTicks=0,musicSegment=0; boolean toFinal=false; double size=1; StormModel model;
        Storm(WitherBoss entity,ServerPlayer target){this.entity=entity;this.target=target;bar=new ServerBossEvent(Component.literal("§5WITHER STORM"),BossEvent.BossBarColor.PURPLE,BossEvent.BossBarOverlay.PROGRESS);}
        void start(){bar.addPlayer(target);setModel();playTheme(target,0);target.sendSystemMessage(Component.literal("§5A Wither Storm has appeared. It grows over time; fight it or flee."));}
        boolean tick(){if(!entity.isAlive()||SERVER==null||SERVER.getPlayerList().getPlayer(target.getUUID())!=target)return false;age++;ServerLevel level=(ServerLevel)entity.level();if(model!=null&&age%5==0){model.moveTo(entity.getX(),entity.getY(),entity.getZ());model.tick(.25f);}if(age%20==0){entity.setTarget(target);double hoverY=hoverY(level,target.getY());if(Math.abs(entity.getY()-hoverY)>4)entity.setPos(entity.getX(),hoverY,entity.getZ());bar.setProgress(Math.max(0,entity.getHealth()/entity.getMaxHealth()));level.sendParticles(ParticleTypes.SMOKE,entity.getX(),entity.getY(),entity.getZ(),20,2,1.2,2,.02);}
            if((age%(phaseSeconds*20)==0||growRequests>0||toFinal)&&phase<7){if(growRequests>0)growRequests--;grow();if(toFinal&&phase>=7)toFinal=false;}
            if(age%60==0)absorb(level);if(++musicTicks>=600){musicTicks=0;musicSegment=(musicSegment+1)%THEME.size();playTheme(target,musicSegment);}return true;}
        void grow(){phase=Math.min(7,phase+1);setSize(Math.min(maxSize,size+.4));double max=1200+phase*800;entity.getAttribute(Attributes.MAX_HEALTH).setBaseValue(max);entity.setHealth((float)Math.min(max,entity.getHealth()+400));entity.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(30+phase*10);entity.setCustomName(Component.literal("§5§lWITHER STORM — PHASE "+phase));setModel();target.sendSystemMessage(Component.literal("§5The Wither Storm grows to phase "+phase+"!"));}
        void setSize(double d){size=Math.max(.1,Math.min(maxSize,d));entity.getAttribute(Attributes.SCALE).setBaseValue(size);setModel();}
        void setModel(){if(model!=null)model.remove();ServerLevel l=(ServerLevel)entity.level();String name=phase<=3?"phase"+phase:phase==7?"finalstorm":"storm";double[] scale={0,2.0,1.3,1.6,.5,1.5,15.0,14.0};model=StormModel.spawn(l,entity.getX(),entity.getY(),entity.getZ(),name,scale[phase]*size);}
        void fireBeam(){if(model!=null)model.play("attackall");ServerLevel l=(ServerLevel)entity.level();Vec3 start=entity.position().add(0,2,0),dir=target.position().subtract(start).normalize();for(int i=1;i<=36;i++){Vec3 p=start.add(dir.scale(i));l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,p.x,p.y,p.z,5,.25,.25,.25,.01);if(i%5==0)l.sendParticles(ParticleTypes.SMOKE,p.x,p.y,p.z,8,.4,.4,.4,.02);}if(target.distanceToSqr(start.add(dir.scale(36)))<144){target.hurtServer(l,l.damageSources().wither(),24+phase*8);target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WITHER,120,1));}l.explode(entity,target.getX(),target.getY(),target.getZ(),2+phase*.5f,Level.ExplosionInteraction.MOB);}
        void absorb(ServerLevel l){int r=3+phase;BlockPos center=entity.blockPosition();int count=0;for(int x=-r;x<=r&&count<phase*4;x++)for(int z=-r;z<=r&&count<phase*4;z++){BlockPos p=center.offset(x,-2,z);if(l.getBlockState(p).isAir()||l.getBlockState(p).getDestroySpeed(l,p)<0)continue;if(l.getBlockState(p).getBlock()==Blocks.BEDROCK)continue;l.destroyBlock(p,false);count++;absorbed++;}if(count>0)l.sendParticles(ParticleTypes.POOF,entity.getX(),entity.getY()-1,entity.getZ(),count*2,2,1,2,.08);}
        void damage(double d){entity.hurtServer((ServerLevel)entity.level(),entity.damageSources().playerAttack(target), (float)d);}
        void heal(double d){entity.heal((float)d);}
        void stop(){bar.removeAllPlayers();if(model!=null)model.remove();if(entity.isAlive())entity.discard();}
    }

    private static double hoverY(ServerLevel level,double targetY){
        return Math.min(targetY+HOVER_HEIGHT,level.getMaxY()-8.0);
    }
}
