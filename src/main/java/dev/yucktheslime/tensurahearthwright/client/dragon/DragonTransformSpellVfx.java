package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.boss.ElementalAffinity;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** Two authored spell-seal mounts, fixed-budget aura points, and a short local swap pulse.
 *  No entity spawning, particles, per-frame packet traffic, damage, or modification of locked assets. */
final class DragonTransformSpellVfx {
    private static final float TEXEL = 0.5f/512f;
    private static final ResourceLocation RADIAL = ResourceLocation.fromNamespaceAndPath(
        TensuraHearthwrightMod.MOD_ID,"textures/vfx/breath_radial_glow.png");
    private static final int MOTE_COUNT = 16;
    private static final float[] MOTE_SIN = new float[MOTE_COUNT], MOTE_COS = new float[MOTE_COUNT];
    static {
        for (int i=0;i<MOTE_COUNT;i++) {
            double a=2*Math.PI*i/MOTE_COUNT;
            MOTE_SIN[i]=(float)Math.sin(a);MOTE_COS[i]=(float)Math.cos(a);
        }
    }
    private DragonTransformSpellVfx() {}

    static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, String rawElement,
                       float baseRadius, DragonTransformVfxTiming.Frame f, boolean details) {
        if (f.alpha()<=0 || !Float.isFinite(baseRadius)) return;
        baseRadius=Math.max(.5f,Math.min(10f,baseRadius));
        ElementalAffinity element=ElementalAffinity.fromId(rawElement);
        ResourceLocation atlas=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,
            "textures/vfx/circle_"+(rawElement.equals("water")||rawElement.equals(DragonSigil.RAINBOW)?rawElement:element.id())+".png");
        float r=Math.max(.12f,Math.min(12f,Math.max(.5f,baseRadius)*f.scale()));
        int a=Math.min(235,Math.max(0,Math.round(235*f.alpha())));
        if(a==0)return;
        // Exact quadrant UVs: old renderer sampled the entire atlas, producing four disjoint circles.
        // The atlas has four original named layers; no new textures are required.
        VertexConsumer vc=buffers.getBuffer(RenderType.entityTranslucentEmissive(atlas));
        layer(pose,vc,r,f.outer(),0,0,0,a);
        layer(pose,vc,r*.88f,f.mid(),.5f,0,.018f,a);
        if(!details)return;
        layer(pose,vc,r*.81f,f.core(),0,.5f,.036f,a);
        layer(pose,vc,r*1.01f,f.arcs(),.5f,.5f,.054f,a);
        // Authored vertical halo: orient to viewer, rotate in the plane independently;
        // its center follows the old body's visual collapse, not the potentially already-shrunk hitbox.
        if(f.authoredTick()>=5.76f) {
            pose.pushPose();
            try {
                pose.translate(0,Math.max(1.05f,baseRadius*(.62f-.37f*f.humanProgress())),0);
                pose.mulPose(Axis.YP.rotationDegrees(-camera.getYRot()));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                int ha=Math.round(a*.66f);
                layer(pose,vc,r*.80f,-f.outer(),0,0,0,ha);
                layer(pose,vc,r*.70f,-f.mid(),.5f,0,.018f,ha);
                layer(pose,vc,r*.63f,-f.core(),0,.5f,.036f,ha);
            } finally {pose.popPose();}
        }
        // One bounded immediate-mode aura batch: 16 camera-facing gradient quads and one short pulse.
        // Never emit long-lived ParticleTypes or launch another spell VFX cue.
        VertexConsumer light=buffers.getBuffer(RenderType.entityTranslucentEmissive(RADIAL));
        int rgb=palette(element);float spin=f.elapsed()*.16f, cos=(float)Math.cos(spin),sin=(float)Math.sin(spin);
        float phase=(float)Math.sin(Math.PI*f.elapsed()/DragonTransformVfxTiming.TOTAL_TICKS);
        int ma=Math.round(155*phase*f.alpha());
        for(int i=0;i<MOTE_COUNT&&ma>0;i++) {
            float c=MOTE_COS[i]*cos-MOTE_SIN[i]*sin,s=MOTE_SIN[i]*cos+MOTE_COS[i]*sin;
            float fraction=(i/(float)MOTE_COUNT+f.elapsed()*.035f)%1f;
            float orbit=Math.max(.15f,r*(.28f+.32f*fraction));
            pose.pushPose();
            try {
                pose.translate(c*orbit,.20+fraction*Math.min(5f,baseRadius*.85f),s*orbit);
                pose.mulPose(Axis.YP.rotationDegrees(-camera.getYRot()));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                float size=.045f+(.015f*(i%4))+.09f*f.pulse();
                quad(pose,light,size,0,0,1,1,rgb,ma);
            } finally {pose.popPose();}
        }
        if(f.pulse()>0.01f) {
            pose.pushPose();
            try {
                pose.translate(0,Math.max(.8,baseRadius*.29),0);
                pose.mulPose(Axis.YP.rotationDegrees(-camera.getYRot()));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                float burst=Math.max(.24f,Math.min(3f,r*.24f*(1.3f-f.pulse())));
                // Local, soft swap flash; no all-screen flash and no damaging effect.
                quad(pose,light,burst,0,0,1,1,rgb,Math.round(180*f.pulse()));
            } finally {pose.popPose();}
        }
    }

    private static int palette(ElementalAffinity e){
        return switch(e){
            case STORM->0x22C9FF;case FROST->0x5EE1FF;case SCORCH->0xFF642F;
            case ELEMENTAL->0x65FFC3;case CHAOS->0xAD5CF6;case EARTH->0xC9A052;
            case SKY->0xB8E0FF;case WIND->0x7FFFD4;
        };
    }

    private static void layer(PoseStack pose,VertexConsumer vc,float r,float rotation,float u,float v,float y,int alpha) {
        pose.pushPose();
        try {
            pose.translate(0,y,0);pose.mulPose(Axis.YP.rotationDegrees(rotation));
            quad(pose,vc,r,u+TEXEL,v+TEXEL,u+.5f-TEXEL,v+.5f-TEXEL,0xFFFFFF,alpha);
        } finally {pose.popPose();}
    }

    private static void quad(PoseStack pose,VertexConsumer vc,float r,float u0,float v0,float u1,float v1,int rgb,int a) {
        var m=pose.last().pose();Vector3f n=pose.last().normal().transform(new Vector3f(0,1,0));
        int red=(rgb>>16)&255,green=(rgb>>8)&255,blue=rgb&255;
        vc.addVertex(m,-r,0,-r).setColor(red,green,blue,a).setUv(u0,v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(n.x(),n.y(),n.z());
        vc.addVertex(m,-r,0,r).setColor(red,green,blue,a).setUv(u0,v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(n.x(),n.y(),n.z());
        vc.addVertex(m,r,0,r).setColor(red,green,blue,a).setUv(u1,v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(n.x(),n.y(),n.z());
        vc.addVertex(m,r,0,-r).setColor(red,green,blue,a).setUv(u1,v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(n.x(),n.y(),n.z());
    }
}
