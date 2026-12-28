package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieReflectionCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import java.util.ArrayDeque;

/** Short, incoming-direction-facing ward. No gameplay mutation or camera hijacking. */
public final class CrossReverieReflectionVfx {
    private CrossReverieReflectionVfx(){}
    private record Active(CrossReverieReflectionCue cue,ClientLevel level,long start){}
    private static final ArrayDeque<Active> ACTIVE=new ArrayDeque<>();
    public static void receive(CrossReverieReflectionCue cue){
        var level=Minecraft.getInstance().level;if(level==null)return;
        ACTIVE.addLast(new Active(cue,level,level.getGameTime()));while(ACTIVE.size()>16)ACTIVE.removeFirst();
    }
    public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();if(mc.level==null){ACTIVE.clear();return;}
        var cam=event.getCamera().getPosition();double partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var type=RenderType.entityTranslucentEmissive(ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/vfx/glow.png"));
        var buf=mc.renderBuffers().bufferSource();var matrix=event.getPoseStack().last().pose();
        var it=ACTIVE.iterator();
        while(it.hasNext()){
            Active a=it.next();double age=mc.level.getGameTime()-a.start+partial;
            if(a.level!=mc.level||age<0||age>=14){it.remove();continue;}
            var c=a.cue;Vec3 start=new Vec3(c.x(),c.y(),c.z()),target=new Vec3(c.tx(),c.ty(),c.tz());
            if(cam.distanceToSqr(start)>64*64)continue;
            Vec3 normal=target.subtract(start).normalize();if(normal.lengthSqr()<.001)normal=new Vec3(0,0,1);
            Vec3 right=new Vec3(0,1,0).cross(normal).normalize();if(right.lengthSqr()<.001)right=new Vec3(1,0,0);
            Vec3 up=normal.cross(right).normalize();Vec3 center=start.add(normal.scale(.68)).subtract(cam);
            double q=Math.min(1,(age+1)/3),scale=(.6+.64*q)*(1+.12*Math.min(1,age/14));
            int alpha=(int)(230*Math.min(1,(age+1)/2.0)*Math.min(1,(14-age)/5.0));if(mc.options.hideLightningFlash().get())alpha=alpha*2/3;
            var out=buf.getBuffer(type);
            int fill=(int)(alpha*.37);
            Vec3[] rim=new Vec3[8];
            for(int k=0;k<8;k++){double g=Math.PI*(k+.5)/4;rim[k]=center.add(right.scale(Math.cos(g)*scale)).add(up.scale(Math.sin(g)*scale));}
            for(int k=0;k<8;k++){
                Vec3 A=rim[k],B=rim[(k+1)%8];
                quad(out,matrix,normal,center,A,B,center,0xFA346F,fill);
                band(out,matrix,normal,A,B,.057*scale,0xFF518C,alpha/2);
                band(out,matrix,normal,A,B,.017*scale,0xFFE3EC,alpha);
            }
            // Distinct central radiating insignia; bright, but only on the world-space shield.
            int n=28;for(int k=0;k<n;k++){
                double g=k*Math.PI*2/n,h=(k+1)*Math.PI*2/n;
                Vec3 A=center.add(right.scale(Math.cos(g)*scale*.29)).add(up.scale(Math.sin(g)*scale*.29));
                Vec3 B=center.add(right.scale(Math.cos(h)*scale*.29)).add(up.scale(Math.sin(h)*scale*.29));
                band(out,matrix,normal,A,B,.026*scale,0xFFFFFF,alpha);
            }
            for(int k=0;k<6;k++){
                double g=k*Math.PI/3;
                Vec3 A=center.add(right.scale(Math.cos(g)*scale*.14)).add(up.scale(Math.sin(g)*scale*.14));
                Vec3 B=center.add(right.scale(Math.cos(g)*scale*.72)).add(up.scale(Math.sin(g)*scale*.72));
                band(out,matrix,normal,A,B,.046*scale,0xFFF1F7,alpha);
            }

        }
        buf.endBatch(type);
    }    private static void band(com.mojang.blaze3d.vertex.VertexConsumer out,org.joml.Matrix4f m,Vec3 normal,Vec3 a,Vec3 b,double width,int rgb,int alpha){
        Vec3 off=normal.cross(b.subtract(a)).normalize().scale(width);
        quad(out,m,normal,a.add(off),a.subtract(off),b.subtract(off),b.add(off),rgb,alpha);
    }
    private static void quad(com.mojang.blaze3d.vertex.VertexConsumer out,org.joml.Matrix4f m,Vec3 normal,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb,int alpha){
        Vec3[] p={a,b,c,d};float[][] uv={{16/512f,144/512f},{16/512f,240/512f},{112/512f,240/512f},{112/512f,144/512f}};
        for(int side=0;side<2;side++)for(int j=0;j<4;j++){int i=side==0?j:3-j;Vec3 v=p[i];out.addVertex(m,(float)v.x,(float)v.y,(float)v.z).setUv(uv[i][0],uv[i][1]).setColor(rgb>>16&255,rgb>>8&255,rgb&255,alpha).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal((float)normal.x,(float)normal.y,(float)normal.z);}
    }

}
