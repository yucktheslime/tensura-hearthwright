package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import java.util.*;

/** Approved flat seals, formed once per server nonce. Missing verified art falls back to native
 * particles only. White Nova's tiny descent is server particles, never a full-screen flash.
 */
public final class CrossReverieCombatVfx {
    private CrossReverieCombatVfx(){}
    private record Key(int caster,int nonce){}
    private record Active(CrossReverieCue cue,ClientLevel level,long start){}
    private static final Map<Key,Active> ACTIVE=new LinkedHashMap<>();
    private static final Set<Page> ART=EnumSet.of(Page.WHITE_NOVA,Page.ABSOLUTE_ZERO,Page.ANNIHILATION_SPHERE,Page.GRAVITY_ABYSS,Page.INFINITY_DETONATION,Page.SHINING_LANCE);
    public static void receive(CrossReverieCue cue){
        ClientLevel level=Minecraft.getInstance().level;if(level==null)return;
        Key key=new Key(cue.caster(),cue.nonce());
        if(cue.phase()==CrossReverieCue.STOP){ACTIVE.remove(key);return;}
        if(!ART.contains(cue.page()))return;
        ACTIVE.entrySet().removeIf(entry->entry.getKey().caster()==cue.caster()&&!entry.getKey().equals(key));
        ACTIVE.put(key,new Active(cue,level,level.getGameTime()));
        if(ACTIVE.size()>24)ACTIVE.remove(ACTIVE.keySet().iterator().next());
    }
    public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||ACTIVE.isEmpty())return;
        Minecraft mc=Minecraft.getInstance();if(mc.level==null){ACTIVE.clear();return;}
        var buffers=mc.renderBuffers().bufferSource();var pose=event.getPoseStack();Vec3 cam=event.getCamera().getPosition();
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var it=ACTIVE.entrySet().iterator();
        while(it.hasNext()){
            Active active=it.next().getValue();CrossReverieCue c=active.cue();
            float age=mc.level.getGameTime()-active.start()+partial;
            if(active.level()!=mc.level||age<0||age>=c.ticks()){it.remove();continue;}
            if(c.phase()==CrossReverieCue.DESCENT&&c.page()==Page.WHITE_NOVA)continue; // native tiny orb
            Vec3 at=new Vec3(c.x(),c.y()+.2,c.z());float facing=0;
            if(c.phase()==CrossReverieCue.CHARGE){
                var e=mc.level.getEntity(c.caster());
                if(e==null||!e.isAlive()){it.remove();continue;}
                Vec3 ahead=e.getLookAngle().multiply(1,0,1).normalize();
                at=e.getPosition(partial).add(ahead.scale(1.4)).add(0,e.getBbHeight()*.7,0);
                facing=e.getYRot();
            }
            if(at.distanceToSqr(cam)>104*104)continue;
            float grow=Math.min(1,age/8),fade=Math.min(1,(c.ticks()-age)/8);
            float radius=c.phase()==CrossReverieCue.CHARGE?(c.page().grand?2.6f:1.4f)*grow:Math.min(12,Math.max(1.5f,c.radius()))*Math.max(.2f,grow);
            int alpha=Math.min(205,Math.round(205*Math.min(grow,fade)));if(alpha<=0)continue;
            ResourceLocation texture=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/cross_reverie/"+c.page().id()+".png");
            pose.pushPose();
            try{
                pose.translate(at.x-cam.x,at.y-cam.y,at.z-cam.z);
                if(c.phase()==CrossReverieCue.CHARGE){pose.mulPose(Axis.YP.rotationDegrees(-facing));pose.mulPose(Axis.XP.rotationDegrees(90));}
                pose.mulPose(Axis.YP.rotationDegrees(age*1.1f));
                var type=RenderType.entityTranslucentEmissive(texture);
                draw(pose,buffers.getBuffer(type),radius,alpha);buffers.endBatch(type);
            }finally{pose.popPose();}
        }
    }
    private static void draw(PoseStack pose,VertexConsumer out,float r,int alpha){
        var matrix=pose.last().pose();
        float[][] points={{-r,-r,0,0},{-r,r,0,1},{r,r,1,1},{r,-r,1,0}};
        for(int side=0;side<2;side++)for(int i=0;i<4;i++){
            float[] p=points[side==0?i:3-i];
            out.addVertex(matrix,p[0],0,p[1]).setColor(255,255,255,alpha).setUv(p[2],p[3])
              .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,side==0?1:-1,0);
        }
    }
}
