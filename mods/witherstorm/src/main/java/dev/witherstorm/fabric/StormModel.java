package dev.witherstorm.fabric;

import com.mojang.math.Transformation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Display.BlockDisplay;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Loads the original WitherStorm WSM geometry and displays its block parts as native Fabric entities. */
final class StormModel {
    private final ServerLevel level;
    private final List<BlockDisplay> parts = new ArrayList<>();
    private final List<float[]> basePose = new ArrayList<>();
    private final Map<String,Animation> animations = new HashMap<>();
    private double x, y, z;
    private final double scale;
    private Animation idle, once;
    private float idleTime, onceTime;

    private StormModel(ServerLevel level, double x, double y, double z, double scale) {
        this.level=level; this.x=x; this.y=y; this.z=z; this.scale=scale;
    }

    static StormModel spawn(ServerLevel level, double x, double y, double z, String name, double scale) {
        StormModel rig=new StormModel(level,x,y,z,scale);
        try (DataInputStream in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(
                StormModel.class.getResourceAsStream("/models/"+name+".wsm")),65536))) {
            byte[] magic=new byte[4]; in.readFully(magic); if(!"WSM1".equals(new String(magic))) throw new IOException("bad WSM header");
            int count=in.readInt(); String[] blocks=new String[count]; boolean[] glow=new boolean[count]; float[][] base=new float[count][12];
            for(int i=0;i<count;i++){blocks[i]=in.readUTF();byte type=in.readByte();glow[i]=type!=0;for(int j=0;j<12;j++)base[i][j]=in.readFloat();}
            int markers=in.readInt();for(int i=0;i<markers;i++){in.readUTF();for(int j=0;j<3;j++)in.readFloat();}
            int animationCount=in.readInt();for(int a=0;a<animationCount;a++){String animName=in.readUTF();int frames=in.readInt();float frameSeconds=in.readFloat();boolean keep=List.of("idle","spawn","attackall","shoot").contains(animName.toLowerCase(java.util.Locale.ROOT));float[][][] poses=keep?new float[frames][count][12]:null;for(int f=0;f<frames;f++){for(int i=0;i<count;i++)for(int j=0;j<12;j++){float v=in.readFloat();if(keep)poses[f][i][j]=v;}for(int i=0;i<markers;i++)for(int j=0;j<3;j++)in.readFloat();}if(keep)rig.animations.put(animName.toLowerCase(java.util.Locale.ROOT),new Animation(poses,frameSeconds));}
            for(int i=0;i<count;i++)rig.addPart(blocks[i],base[i],glow[i]);
            rig.idle=rig.animations.get("idle");if(rig.idle==null)rig.idle=rig.animations.get("Idle".toLowerCase(java.util.Locale.ROOT));
            if(name.equals("phase1"))rig.play("Spawn");else if(name.equals("storm"))rig.play("spawn");
        } catch(Exception e){System.err.println("[WitherStorm] Failed to load model "+name+": "+e);rig.remove();return null;}
        return rig;
    }

    private void addPart(String name,float[] source,boolean glow){
        BlockDisplay display=EntityType.BLOCK_DISPLAY.create(level,EntitySpawnReason.COMMAND); if(display==null)return;
        String id=name.startsWith("item:")?"black_concrete":name.toLowerCase(java.util.Locale.ROOT);
        ResourceLocation key=ResourceLocation.tryParse(id.contains(":")?id:"minecraft:"+id);
        Block block=key==null?Blocks.BLACK_CONCRETE:BuiltInRegistries.BLOCK.getOptional(key).orElse(Blocks.BLACK_CONCRETE);
        display.setBlockState(block.defaultBlockState()); display.setPos(x,y,z); display.addTag("witherstorm_fabric"); display.setNoGravity(true); display.setShadowRadius(0); display.setViewRange(8f);
        double[] g={scale,0,0,0,0,scale,0,0,0,0,scale,0};
        basePose.add(source.clone());applyTransform(display,source);
        if(glow) display.setGlowingTag(true);
        level.addFreshEntity(display);parts.add(display);
    }

    private static double[] mul(double[] a,double[] b){double[] out=new double[12];for(int i=0;i<3;i++)for(int j=0;j<4;j++){double v=a[i*4]*b[j]+a[i*4+1]*b[4+j]+a[i*4+2]*b[8+j];if(j==3)v+=a[i*4+3];out[i*4+j]=v;}return out;}
    void moveTo(double x,double y,double z){this.x=x;this.y=y;this.z=z;for(BlockDisplay p:parts)if(p.isAlive())p.setPos(x,y,z);}
    void play(String name){Animation next=animations.get(name.toLowerCase(java.util.Locale.ROOT));if(next!=null){once=next;onceTime=0;}}
    void tick(float dt){idleTime+=dt;if(once!=null){onceTime+=dt;if(onceTime>once.duration()){once=null;onceTime=0;}}Animation anim=once!=null?once:idle;if(anim==null)return;float time=once!=null?Math.min(once.duration(),onceTime):(anim.duration()>0?idleTime%anim.duration():0);float frame=Math.max(0,time/anim.frameSeconds);int a=Math.min(anim.poses.length-1,(int)frame),b=Math.min(anim.poses.length-1,a+1);float fraction=a==anim.poses.length-1?0:frame-a;for(int i=0;i<parts.size();i++){float[] pose=new float[12];for(int j=0;j<12;j++)pose[j]=anim.poses[a][i][j]+(anim.poses[b][i][j]-anim.poses[a][i][j])*fraction;applyTransform(parts.get(i),pose);}}
    private void applyTransform(BlockDisplay display,float[] pose){double[] g={scale,0,0,0,0,scale,0,0,0,0,scale,0};double[] b=new double[12];for(int i=0;i<12;i++)b[i]=pose[i];double[] m=mul(g,b);Matrix4f matrix=new Matrix4f((float)m[0],(float)m[4],(float)m[8],0,(float)m[1],(float)m[5],(float)m[9],0,(float)m[2],(float)m[6],(float)m[10],0,(float)m[3],(float)m[7],(float)m[11],1);Vector3f translation=matrix.getTranslation(new Vector3f());Vector3f sizes=matrix.getScale(new Vector3f());Quaternionf rotation=matrix.getUnnormalizedRotation(new Quaternionf());display.setTransformation(new Transformation(translation,rotation,sizes,new Quaternionf()));}
    void remove(){for(BlockDisplay p:parts)if(p.isAlive())p.discard();parts.clear();basePose.clear();}
    private record Animation(float[][][] poses,float frameSeconds){float duration(){return Math.max(0,(poses.length-1)*frameSeconds);}}
}
