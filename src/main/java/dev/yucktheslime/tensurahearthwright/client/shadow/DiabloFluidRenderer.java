package dev.yucktheslime.tensurahearthwright.client.shadow;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Same proven soft-light atlas/additive render state as Shadow; independent Diablo state.
 * Four near grand casts maximum per render pass is enforced by caller. Never renders mobs recursively. */
public final class DiabloFluidRenderer {
    private DiabloFluidRenderer(){}
    private static final GlowMesh MESH=new GlowMesh();
    private static final DiabloFluidScenes SCENE=new DiabloFluidScenes(MESH);
    private static final class Types extends RenderStateShard {
        private Types(){super("hearthwright_diablo",()->{},()->{});}
        static final RenderType LIGHT=RenderType.create("hearthwright_diablo_plasma",DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS,65536,false,false,RenderType.CompositeState.builder()
            .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
            .setTextureState(new TextureStateShard(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/glow.png"),true,false))
            .setTransparencyState(LIGHTNING_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST)
            .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false));
    }
    public static void draw(RenderLevelStageEvent event,CrossReverieCue c,double age,Vec3 actor,Vec3 direction){
        Minecraft mc=Minecraft.getInstance();Vec3 cam=event.getCamera().getPosition();
        if(cam.distanceTo(new Vec3(c.x(),c.y(),c.z()))>160+c.radius()&&cam.distanceTo(actor)>64)return;
        var left=event.getCamera().getLeftVector();var up=event.getCamera().getUpVector();
        MESH.clear();SCENE.camX=cam.x;SCENE.camY=cam.y;SCENE.camZ=cam.z;
        SCENE.rx=-left.x();SCENE.ry=-left.y();SCENE.rz=-left.z();SCENE.ux=up.x();SCENE.uy=up.y();SCENE.uz=up.z();
        int particles=mc.options.particles().get().getId();
        SCENE.quality=(particles==0?.55:particles==1?.42:.28)*(cam.distanceTo(actor)>80?.75:1);
        SCENE.calm=mc.options.hideLightningFlash().get();
        Vec3 flat=direction.multiply(1,0,1);flat=flat.lengthSqr()<1e-5?new Vec3(0,0,1):flat.normalize();
        SCENE.draw(c.page(),c.phase(),c.nonce(),age,c.ticks(),c.radius(),actor.x,actor.y,actor.z,flat.x,flat.z,c.x(),c.y(),c.z());
        int count=Math.min(MESH.quads[GlowMesh.LIGHT],5200)*4;if(count<=0)return;
        var buffers=mc.renderBuffers().bufferSource();VertexConsumer out=buffers.getBuffer(Types.LIGHT);
        Matrix4f m=event.getPoseStack().last().pose();float[] data=MESH.at[GlowMesh.LIGHT];int[] argb=MESH.argb[GlowMesh.LIGHT];
        try{
            for(int i=0,v=0;v<count;v++,i+=5){
                int rgba=argb[v],a=rgba>>>24;if(SCENE.calm)a=(int)(a*.55);
                out.addVertex(m,data[i],data[i+1],data[i+2]).setUv(data[i+3],data[i+4])
                    .setColor((rgba>>16&255)*a/255,(rgba>>8&255)*a/255,(rgba&255)*a/255,255);
            }
        }finally{buffers.endBatch(Types.LIGHT);}
    }
}
