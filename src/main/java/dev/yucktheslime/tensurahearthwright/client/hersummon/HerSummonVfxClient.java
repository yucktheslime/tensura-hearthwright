package dev.yucktheslime.tensurahearthwright.client.hersummon;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.network.HerSummonCastPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import java.util.*;

@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,value=Dist.CLIENT)
public final class HerSummonVfxClient {
    private static final ResourceLocation TEX=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/vfx/her_summon/white.png");
    private static final RenderType CORE=make("her_summon_core",false);
    private static final RenderType GLOW=make("her_summon_light",true);
    private static RenderType make(String name,boolean glow){
        return RenderType.create(name,DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,VertexFormat.Mode.QUADS,4096,false,glow,
            RenderType.CompositeState.builder()
             .setShaderState(RenderStateShard.POSITION_COLOR_TEX_LIGHTMAP_SHADER)
             .setTextureState(new RenderStateShard.TextureStateShard(TEX,false,false))
             .setTransparencyState(glow?RenderStateShard.ADDITIVE_TRANSPARENCY:RenderStateShard.NO_TRANSPARENCY)
             .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
             .setWriteMaskState(glow?RenderStateShard.COLOR_WRITE:RenderStateShard.COLOR_DEPTH_WRITE)
             .setCullState(RenderStateShard.NO_CULL)
             .setLightmapState(RenderStateShard.LIGHTMAP).createCompositeState(false));
    }
    public record Cue(HerSummonCastPayload data,long start){public double age(){return Math.max(0,(System.nanoTime()-start)/50_000_000d);}}
    private static final Map<Integer,Cue> ACTIVE=new LinkedHashMap<>();
    private HerSummonVfxClient(){}
    public static void accept(HerSummonCastPayload p){
        if(p.length()<1||p.length()>80)return;
        if(ACTIVE.size()>48)ACTIVE.remove(ACTIVE.keySet().iterator().next());
        ACTIVE.put(p.actor(),new Cue(p,System.nanoTime()));
    }
    public static Cue current(int actor){Cue c=ACTIVE.get(actor);return c!=null&&c.age()<c.data.length()?c:null;}
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();if(mc.level==null){ACTIVE.clear();return;}
        if(ACTIVE.isEmpty())return;
        Vec3 camera=e.getCamera().getPosition();PoseStack stack=e.getPoseStack();var buffers=mc.renderBuffers().bufferSource();
        stack.pushPose();stack.translate(-camera.x,-camera.y,-camera.z);Matrix4f pose=stack.last().pose();
        Iterator<Cue> it=ACTIVE.values().iterator();
        while(it.hasNext()){
            Cue c=it.next();HerSummonCastPayload d=c.data;double age=c.age(),t=age/d.length();
            if(t>=1){it.remove();continue;}if(camera.distanceToSqr(d.from())>128*128)continue;
            double envelope=Math.min(1,t*6)*Math.min(1,(1-t)*4);
            var glow=buffers.getBuffer(GLOW);Vec3 start=d.from(),end=d.to();
            if(d.phase()==0){
                var entity=mc.level.getEntity(d.actor());if(entity!=null)start=entity.position().add(0,entity.getBbHeight()*.68,0).add(entity.getLookAngle().scale(.45));
                int rgb=switch(d.kind()){case LASER_POINTER->0xff4048;case SPRAY->0xffe99f;case LIGHTER->0xffa044;case BANDAGE,PHARMACY_KIT->0x77dfff;};
                Vec3 dir=end.subtract(start).normalize();if(dir.lengthSqr()<.1)dir=new Vec3(0,1,0);
                ring(glow,pose,start,dir,.22+.2*t,.025,rgb,(int)(110*envelope),30);
                ring(glow,pose,start,dir,.55*(1-t)+.10,.02,rgb,(int)(90*envelope),28);
                continue;
            }
            switch(d.kind()){
                case LASER_POINTER -> {
                    Vec3 dir=end.subtract(start).normalize();if(dir.lengthSqr()<.1)continue;
                    var core=buffers.getBuffer(CORE);
                    tube(core,pose,start,end,.038+.025*envelope,.035,0xffede7,255,14);
                    buffers.endBatch(CORE);glow=buffers.getBuffer(GLOW);
                    tube(glow,pose,start,end,.11,.075,0xff3012,(int)(170*envelope),14);
                    tube(glow,pose,start,end,.21,.13,0xff5832,(int)(50*envelope),14);
                    ring(glow,pose,end,dir,.20+t*1.0,.035,0xff6a35,(int)(120*(1-t)),32);
                    ring(glow,pose,start,dir,.15+t*.55,.025,0xffc282,(int)(110*(1-t)),32);
                    sparks(glow,pose,end,dir,t,0xffb963,12);
                }
                case SPRAY -> {
                    Vec3 dir=end.subtract(start).normalize();if(dir.lengthSqr()<.1)continue;
                    double radius=.3+5*Math.sin(Math.min(1,t)*Math.PI*.52);
                    var core=buffers.getBuffer(CORE);
                    tube(core,pose,start,end,.075,.035,0xfff7e1,(int)(255*Math.min(1,envelope*2)),14);
                    buffers.endBatch(CORE);glow=buffers.getBuffer(GLOW);
                    for(int i=0;i<3;i++)ring(glow,pose,end,dir,radius*(.7+i*.15),.10,0xffc640,(int)(170*envelope*(1-i*.24)),48);
                    sparks(glow,pose,end,dir,t,0xffcf6a,25);
                }
                case LIGHTER -> {
                    Vec3 dir=end.subtract(start).normalize();if(dir.lengthSqr()<.1)continue;
                    Vec3 across=dir.cross(new Vec3(0,1,0)).normalize();if(across.lengthSqr()<.1)across=new Vec3(1,0,0);
                    Vec3 up=across.cross(dir).normalize();
                    for(int strand=0;strand<5;strand++){
                        Vec3 previous=start;double phi=strand*2*Math.PI/5;
                        for(int seg=1;seg<=12;seg++){
                            double s=seg/12d,amp=(.15+1.05*s)*(Math.sin(s*Math.PI)*.7+.3);
                            double wave=phi+s*4.8-t*7;
                            Vec3 point=start.lerp(end,s).add(across.scale(Math.cos(wave)*amp)).add(up.scale(Math.sin(wave)*amp+.25*s));
                            int color=strand==0?0xffed8c:strand%2==0?0xff5f15:0xffa22e;
                            tube(glow,pose,previous,point,.16*(1-s)+.04,.13*(1-s)+.03,color,(int)(105*envelope),9);
                            previous=point;
                        }
                    }
                    ring(glow,pose,end,dir,.5+t*1.4,.045,0xff7528,(int)(135*(1-t)),32);
                    sparks(glow,pose,end,dir,t,0xffb21f,16);
                }
                case BANDAGE,PHARMACY_KIT -> {
                    Vec3 feet=end.add(0,-1.2,0),up=new Vec3(0,1,0);
                    boolean major=d.kind()==dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.EarthItem.PHARMACY_KIT;
                    double radius=major?1.05:.48;
                    ring(glow,pose,feet,up,radius*(.65+.35*t),.024,0x77eeff,(int)(115*envelope),40);
                    ring(glow,pose,feet.add(0,1.45*t,0),up,radius,.035,0x8df8ee,(int)(110*envelope),36);
                    if(major){
                        tube(glow,pose,feet,feet.add(0,5.0,0),.66,.34,0x71ddff,(int)(80*envelope),20);
                        tube(glow,pose,feet,feet.add(0,4,0),.22,.11,0xd4fcff,(int)(100*envelope),20);
                        ring(glow,pose,feet.add(0,2.2,0),up,.9,.025,0xa4f6ea,(int)(85*envelope),36);
                    }
                    sparks(glow,pose,feet.add(0,1.1,0),up,t,0xc5f8ff,major?14:7);
                }
            }
        }
        buffers.endBatch(GLOW);buffers.endBatch(CORE);stack.popPose();
    }
    private static Vec3 orthogonal(Vec3 d){
        Vec3 r=d.cross(Math.abs(d.y)>.88?new Vec3(1,0,0):new Vec3(0,1,0));return r.normalize();
    }
    private static void tube(VertexConsumer v,Matrix4f m,Vec3 a,Vec3 b,double sr,double er,int rgb,int alpha,int sides){
        if(alpha<=0||a.distanceToSqr(b)<1e-8)return;
        Vec3 d=b.subtract(a).normalize(),u=orthogonal(d),w=d.cross(u);
        for(int k=0;k<sides;k++){
            double f=k*Math.PI*2/sides,g=(k+1)*Math.PI*2/sides;
            Vec3 r=u.scale(Math.cos(f)).add(w.scale(Math.sin(f))),q=u.scale(Math.cos(g)).add(w.scale(Math.sin(g)));
            quad(v,m,a.add(r.scale(sr)),a.add(q.scale(sr)),b.add(q.scale(er)),b.add(r.scale(er)),rgb,alpha);
        }
    }
    private static void ring(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 normal,double r,double width,int rgb,int alpha,int sides){
        if(alpha<=0||r<=0)return;
        Vec3 d=normal.normalize(),u=orthogonal(d),w=d.cross(u);
        for(int k=0;k<sides;k++){
            double a=2*Math.PI*k/sides,b=2*Math.PI*(k+1)/sides;
            Vec3 q=u.scale(Math.cos(a)).add(w.scale(Math.sin(a))),z=u.scale(Math.cos(b)).add(w.scale(Math.sin(b)));
            quad(v,m,p.add(q.scale(Math.max(0,r-width))),p.add(q.scale(r+width)),p.add(z.scale(r+width)),p.add(z.scale(Math.max(0,r-width))),rgb,alpha);
        }
    }
    private static void sparks(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 d,double t,int rgb,int n){
        Vec3 u=orthogonal(d),w=d.cross(u);int alpha=(int)(130*(1-t));
        for(int i=0;i<n;i++){
            double a=i*Math.PI*2/n+(i%3)*.2;Vec3 dir=u.scale(Math.cos(a)).add(w.scale(Math.sin(a))).add(d.scale(.19)).normalize();
            Vec3 start=p.add(dir.scale(.14+t*(.5+i%3*.25)));tube(v,m,start,start.add(dir.scale(.09+.17*(1-t))),.022,.006,rgb,alpha,5);
        }
    }
    private static void quad(VertexConsumer v,Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb,int alpha){
        vert(v,m,a,rgb,alpha,0,0);vert(v,m,b,rgb,alpha,1,0);vert(v,m,c,rgb,alpha,1,1);vert(v,m,d,rgb,alpha,0,1);
    }
    private static void vert(VertexConsumer v,Matrix4f m,Vec3 p,int color,int a,float u,float w){
        v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor((color>>16)&255,(color>>8)&255,color&255,a).setUv(u,w).setLight(LightTexture.FULL_BRIGHT);
    }
}
