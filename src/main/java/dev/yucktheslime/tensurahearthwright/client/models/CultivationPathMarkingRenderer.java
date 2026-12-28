package dev.yucktheslime.tensurahearthwright.client.models;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightAnchorMath;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyProfile;
import dev.yucktheslime.tensurahearthwright.client.body.HearthwrightProfileQuad;
import dev.yucktheslime.tensurahearthwright.data.DemonicCultivationMarkings;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * Skin-close pixel decals anchored to the living model's real head motion, plus small parchment
 * sash talismans. Existing MCA faces, hair, clothing, armor, genetics, and position are retained.
 * The outer tattoo is lit normally; only the thin inner line emits light. Not a second head.
 */
public final class CultivationPathMarkingRenderer {
    private CultivationPathMarkingRenderer() {}
    private static final String ROOT="textures/entity/races/cultivation/";
    private static final ResourceLocation PAPER=texture("paper_charm.png");
    private static final Map<String,ResourceLocation> TEXTURES=new HashMap<>();
    // 64x64 atlas: front head 32x32 at U0,V0, an optional temple in the adjoining tile.
    private static final float[][] FRONT_UV={{0,0},{0,32},{32,32},{32,0}};
    private static final float[][] LEFT_UV={{32,0},{32,32},{64,32},{64,0}};
    private static final float[][] RIGHT_UV={{64,0},{64,32},{32,32},{32,0}};
    private static final float[][] PAPER_UV={{0,0},{0,32},{16,32},{16,0}};

    private static ResourceLocation texture(String file) {
        return ResourceLocation.fromNamespaceAndPath("tensura_hearthwright",ROOT+file);
    }
    private static ResourceLocation cached(String file) {
        return TEXTURES.computeIfAbsent(file,CultivationPathMarkingRenderer::texture);
    }

    public static void render(HumanoidModel<?> model, String race, boolean humanoid,
                              PoseStack pose, MultiBufferSource buffers, int packedLight, int overlay,
                              int color, float ticks, boolean helmet, boolean chestArmor,
                              HearthwrightBodyProfile.Geometry geometry, boolean bodySwapped) {
        if(!humanoid) return;
        var look=DemonicCultivationMarkings.look(race);
        if(look==null)return;
        // A real helmet hides the forehead/temple markings (and keeps armor rendering clear).
        if(!helmet && model.head.visible && !look.faceAtlas().isEmpty()) {
            pose.pushPose();
            try {
                model.head.translateAndRotate(pose);
                decal(pose, buffers, cached(look.faceAtlas()+"_ink.png"), packedLight, overlay,
                        0xff000000 | DemonicCultivationMarkings.inkRgb(color),4.043f,false);
                decal(pose, buffers, cached(look.faceAtlas()+"_glow.png"), LightTexture.FULL_BRIGHT,overlay,
                        (DemonicCultivationMarkings.pulseAlpha(look,ticks)<<24)
                                |DemonicCultivationMarkings.glowRgb(color),4.052f,true);
            } finally {pose.popPose();}
        }
        if(look.charmCount()>0 && !chestArmor
                && HearthwrightAnchorMath.shouldRenderAnchor(model.body.visible,bodySwapped,false)) {
            pose.pushPose();
            try {
                model.body.translateAndRotate(pose);
                float depth=2.34f;
                if(geometry!=null && geometry.torso()!=null && geometry.torso().length>=8)
                    depth=geometry.torso()[6].frontDepth()+.34f;
                paper(pose,buffers,packedLight,overlay,look.charmCount()>1?-2.0f:2f,depth);
                if(look.charmCount()>1)paper(pose,buffers,packedLight,overlay,2.0f,depth+.025f);
            } finally {pose.popPose();}
        }
    }

    private static void decal(PoseStack pose, MultiBufferSource buffers, ResourceLocation atlas,
                              int light,int overlay,int argb,float surface,boolean glow) {
        var vc=buffers.getBuffer(glow?RenderType.entityTranslucentEmissive(atlas):RenderType.entityCutoutNoCull(atlas));
        var p=pose.last();
        // Cuboid skin is eight pixels wide; atlas fits only the actual skin faces and excludes eyes/mouth.
        HearthwrightProfileQuad.quad(p,vc,light,overlay,argb,64,64,
                new float[][]{{-4,-8,-surface},{-4,0,-surface},{4,0,-surface},{4,-8,-surface}},
                FRONT_UV,0,0,-1);
        HearthwrightProfileQuad.quad(p,vc,light,overlay,argb,64,64,
                new float[][]{{-surface,-8,4},{-surface,0,4},{-surface,0,-4},{-surface,-8,-4}},
                LEFT_UV,-1,0,0);
        HearthwrightProfileQuad.quad(p,vc,light,overlay,argb,64,64,
                new float[][]{{surface,-8,-4},{surface,0,-4},{surface,0,4},{surface,-8,4}},
                RIGHT_UV,1,0,0);
    }
    private static void paper(PoseStack pose,MultiBufferSource buffers,int light,int overlay,float x,float depth) {
        var vc=buffers.getBuffer(RenderType.entityCutoutNoCull(PAPER));
        HearthwrightProfileQuad.quad(pose.last(),vc,light,overlay,0xffffffff,16,32,
                new float[][]{{x-.7f,8.4f,-depth},{x-.7f,11.65f,-depth},
                              {x+.7f,11.65f,-depth},{x+.7f,8.4f,-depth}},
                PAPER_UV,0,0,-1);
    }
}
