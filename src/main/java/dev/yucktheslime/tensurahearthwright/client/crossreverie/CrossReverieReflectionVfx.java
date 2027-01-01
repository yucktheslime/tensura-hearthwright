package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflectionCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import java.util.ArrayDeque;

/** Brief translucent crimson hex ward facing the incoming spell, with a flare at the
 * impact point. Four textured quads per ward; no gameplay mutation or camera hijacking. */
public final class CrossReverieReflectionVfx {
    private CrossReverieReflectionVfx(){}
    private static final int LIFE=16;
    private static final ResourceLocation PANEL=CrossReverieSealRenderer.texture("barrier/reflection_panel");
    private static final ResourceLocation FLARE=CrossReverieSealRenderer.texture("barrier/reflection_flare");
    private static final ResourceLocation SEAL=CrossReverieSealRenderer.texture("magic_reflection");
    private record Active(CrossReverieReflectionCue cue,ClientLevel level,long start){}
    private static final ArrayDeque<Active> ACTIVE=new ArrayDeque<>();
    public static void receive(CrossReverieReflectionCue cue){
        var level=Minecraft.getInstance().level;if(level==null)return;
        ACTIVE.addLast(new Active(cue,level,level.getGameTime()));while(ACTIVE.size()>16)ACTIVE.removeFirst();
    }
    public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||ACTIVE.isEmpty())return;
        var mc=Minecraft.getInstance();if(mc.level==null){ACTIVE.clear();return;}
        var cam=event.getCamera().getPosition();double partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buf=mc.renderBuffers().bufferSource();var matrix=event.getPoseStack().last().pose();
        boolean calm=mc.options.hideLightningFlash().get()||mc.options.screenEffectScale().get()<.35;
        var it=ACTIVE.iterator();
        while(it.hasNext()){
            Active a=it.next();double age=mc.level.getGameTime()-a.start+partial;
            if(a.level!=mc.level||age<0||age>=LIFE){it.remove();continue;}
            var c=a.cue;Vec3 start=new Vec3(c.x(),c.y(),c.z()),target=new Vec3(c.tx(),c.ty(),c.tz());
            if(cam.distanceToSqr(start)>64*64)continue;
            Vec3 normal=target.subtract(start).normalize();if(normal.lengthSqr()<.001)normal=new Vec3(0,0,1);
            Vec3 right=new Vec3(0,1,0).cross(normal).normalize();if(right.lengthSqr()<.001)right=new Vec3(1,0,0);
            Vec3 up=normal.cross(right).normalize();
            boolean near=cam.distanceToSqr(start)<2.25;
            Vec3 world=start.add(normal.scale(near?1.9:.8)),center=world.subtract(cam);
            double open=CrossReverieSealRenderer.ease((age+1)/3),fade=CrossReverieSealRenderer.ease((LIFE-age)/6);
            double scale=(.55+.75*open)*(1+.08*age/LIFE);
            double alpha=open*fade*(calm?.65:1)*(near?.55:1);
            quad(buf,matrix,PANEL,center,right,up,scale,0,0xFFFFFF,alpha);
            quad(buf,matrix,SEAL,center.add(normal.scale(.02)),right,up,scale*.62,age*.02,0xFFB8C8,alpha*.45);
            double flare=Math.max(0,1-age/9.0)*(calm?.4:1)*(near?.5:1);
            Vec3 hit=center.add(normal.scale(.06));
            quad(buf,matrix,FLARE,hit,right,up,scale*(.45+.5*(1-flare)),.3+age*.05,0xFF6A8A,flare*.8);
            quad(buf,matrix,FLARE,hit.add(normal.scale(.01)),right,up,scale*(.25+.3*(1-flare)),age*-.08,0xFFFFFF,flare);
        }
    }
    private static void quad(MultiBufferSource.BufferSource buf,Matrix4f m,ResourceLocation t,Vec3 c,Vec3 right,Vec3 up,double r,double spin,int rgb,double a){
        int al=(int)Math.max(0,Math.min(255,Math.round(a*255)));if(al<=1)return;
        RenderType type=RenderType.entityTranslucentEmissive(t);
        VertexConsumer out=buf.getBuffer(type);
        double cs=Math.cos(spin),sn=Math.sin(spin);
        Vec3 R=right.scale(cs).add(up.scale(sn)),U=up.scale(cs).add(right.scale(-sn));
        float[][] q={{0,0},{0,1},{1,1},{1,0}};
        for(float[] p:q){
            double x=(p[0]*2-1)*r,y=(1-p[1]*2)*r;
            out.addVertex(m,(float)(c.x+R.x*x+U.x*y),(float)(c.y+R.y*x+U.y*y),(float)(c.z+R.z*x+U.z*y))
                .setColor(rgb>>16&255,rgb>>8&255,rgb&255,al).setUv(p[0],p[1])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
        }
        buf.endBatch(type);
    }
}
