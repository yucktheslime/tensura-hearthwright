package dev.yucktheslime.tensurahearthwright.client.shadow;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieHitCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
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
    private static final GlowMesh SIGIL_MESH=new GlowMesh();
    private static final DiabloSigilScenes SIGILS=new DiabloSigilScenes(SIGIL_MESH);
    private static final GlowMesh HIT_MESH=new GlowMesh();
    private static final DiabloHitScenes HIT_SCENE=new DiabloHitScenes(HIT_MESH);
    private static final class Types extends RenderStateShard {
        private Types(){super("hearthwright_diablo",()->{},()->{});}
        // Entity emissive pipeline is the one actually producing neutral white on the approved
        // sigils under Iris. PositionTexColor inherits the warm ambient palette in MakeUp.
        static final RenderType SOLID=RenderType.entityTranslucentEmissive(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/glow.png"));
        static final RenderType MATERIAL=RenderType.entityTranslucent(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/glow.png"));
        static final RenderType LIGHT=make("hearthwright_diablo_plasma",true);
        private static RenderType make(String name,boolean additive){return RenderType.create(name,DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS,65536,false,false,RenderType.CompositeState.builder()
            .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
            .setTextureState(new TextureStateShard(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/glow.png"),true,false))
            .setTransparencyState(additive?LIGHTNING_TRANSPARENCY:TRANSLUCENT_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST)
            .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false));}
    }
    public static void draw(RenderLevelStageEvent event,CrossReverieCue c,double age,Vec3 actor,Vec3 direction,java.util.List<FreeziaFrostSurface.Face> frost){
        Minecraft mc=Minecraft.getInstance();Vec3 cam=event.getCamera().getPosition();
        if(cam.distanceTo(new Vec3(c.x(),c.y(),c.z()))>160+c.radius()&&cam.distanceTo(actor)>64)return;
        var left=event.getCamera().getLeftVector();var up=event.getCamera().getUpVector();
        MESH.clear();SCENE.camX=cam.x;SCENE.camY=cam.y;SCENE.camZ=cam.z;
        SCENE.rx=-left.x();SCENE.ry=-left.y();SCENE.rz=-left.z();SCENE.ux=up.x();SCENE.uy=up.y();SCENE.uz=up.z();
        int particles=mc.options.particles().get().getId();
        SCENE.quality=(particles==0?.55:particles==1?.42:.28)*(cam.distanceTo(actor)>80?.75:1);
        SCENE.calm=mc.options.hideLightningFlash().get()||mc.options.screenEffectScale().get()<.35;
        Vec3 flat=direction.multiply(1,0,1);flat=flat.lengthSqr()<1e-5?new Vec3(0,0,1):flat.normalize();
        SCENE.comboBeamEndpoint=null;SCENE.comboEyeHeight=1.62;
        if(c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.MULTIPLEX_MAGIC&&mc.level!=null){
            var caster=mc.level.getEntity(c.caster());
            if(caster!=null){
                SCENE.comboEyeHeight=caster.getEyeHeight();
                if(c.phase()==CrossReverieCue.DESCENT&&age>=100&&age<112){
                    var g=DiabloFluidScenes.comboGeometry(actor.x,actor.y,actor.z,SCENE.comboEyeHeight,flat.x,flat.z,c.x(),c.y(),c.z());
                    double[] w=g.well(),f=g.end();Vec3 well=new Vec3(w[0],w[1],w[2]),far=new Vec3(f[0],f[1],f[2]);
                    // Like the server, never draw the opaque beam through an unloaded
                    // stretch or a physical block, and clip from the raised well.
                    Vec3 delta=far.subtract(well);int steps=Math.max(1,(int)Math.ceil(delta.length()*2));
                    for(int i=0;i<=steps;i++){
                        Vec3 at=well.add(delta.scale(i/(double)steps));
                        if(!mc.level.hasChunkAt(net.minecraft.core.BlockPos.containing(at))){
                            far=well.add(delta.scale(Math.max(0,i-1)/(double)steps));break;
                        }
                    }
                    var hit=mc.level.clip(new net.minecraft.world.level.ClipContext(well,far,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,caster));
                    Vec3 end=hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS?far:hit.getLocation();
                    SCENE.comboBeamEndpoint=new double[]{end.x,end.y,end.z};
                }
            }
        }
        SCENE.draw(c.page(),c.phase(),c.nonce(),age,c.ticks(),c.radius(),actor.x,actor.y,actor.z,flat.x,flat.z,c.x(),c.y(),c.z());
        SIGIL_MESH.clear();
        SIGILS.camX=cam.x;SIGILS.camY=cam.y;SIGILS.camZ=cam.z;
        SIGILS.rx=SCENE.rx;SIGILS.ry=SCENE.ry;SIGILS.rz=SCENE.rz;SIGILS.ux=SCENE.ux;SIGILS.uy=SCENE.uy;SIGILS.uz=SCENE.uz;
        SIGILS.quality=SCENE.quality;SIGILS.calm=SCENE.calm;
        SIGILS.draw(c.page(),c.phase(),c.nonce(),age,c.ticks(),c.radius(),actor.x,actor.y,actor.z,flat.x,flat.z,c.x(),c.y(),c.z());
        if(!frost.isEmpty()){
            double front=16*Math.min(1,age/(c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.CROSS_BLIZZARD?20:32)),fade=Math.min(1,Math.max(0,(100-age)/20.0));
            int max=particles==2?700:particles==1?1100:1600,n=0;
            for(var face:frost){
                if(face.distance()>front||n++>=max)break;
                double opacity=Math.min(1,Math.max(0,(front-face.distance())*.7))*fade;
                SCENE.frostFace(face.x(),face.y(),face.z(),face.face(),opacity);
            }
        }
        var buffers=mc.renderBuffers().bufferSource(); Matrix4f m=event.getPoseStack().last().pose();
        submit(buffers,m,MESH,c,SCENE.calm);
        submit(buffers,m,SIGIL_MESH,c,SIGILS.calm);
    }
    private static void submit(net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers,Matrix4f m,GlowMesh mesh,CrossReverieCue c,boolean calm){
        for(int list: new int[]{GlowMesh.SOLID,GlowMesh.LIGHT}){
            int count=Math.min(mesh.quads[list],list==GlowMesh.SOLID?2200:5200)*4;
            if(count<=0)continue;
            boolean additive=list==GlowMesh.LIGHT;
            boolean emissive=c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.WHITE_NOVA||c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.APOCALYPSE_ABYSS||c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.MATOI_IZUNA||c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.MAGIC_MINE;
            var type=additive?Types.LIGHT:emissive?Types.SOLID:Types.MATERIAL;
            VertexConsumer out=buffers.getBuffer(type);float[] data=mesh.at[list];int[] argb=mesh.argb[list];
            try{
                for(int i=0,v=0;v<count;v++,i+=5){
                    int rgba=argb[v],a=rgba>>>24;if(calm&&(additive||!dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.darkFamily(c.page())))a=(int)(a*.55);
                    int k=additive?a:255;
                    var vertex=out.addVertex(m,data[i],data[i+1],data[i+2]).setUv(data[i+3],data[i+4])
                        .setColor((rgba>>16&255)*k/255,(rgba>>8&255)*k/255,(rgba&255)*k/255,additive?255:a);
                    if(!additive)vertex.setOverlay(OverlayTexture.NO_OVERLAY).setLight(emissive?LightTexture.FULL_BRIGHT:LightTexture.pack(9,12)).setNormal(0,1,0);
                }
            }finally{buffers.endBatch(type);}
        }
    }
    /** Additional short target effects; at most 8 nearby victims and 320 quads each.
     * Uses the established atlas and no extra full-screen effects. */
    public static int drawHit(RenderLevelStageEvent event,CrossReverieHitCue c,double age,Vec3 target){
        Minecraft mc=Minecraft.getInstance();Vec3 cam=event.getCamera().getPosition();
        var left=event.getCamera().getLeftVector();var up=event.getCamera().getUpVector();
        HIT_MESH.clear();HIT_SCENE.camX=cam.x;HIT_SCENE.camY=cam.y;HIT_SCENE.camZ=cam.z;
        HIT_SCENE.rx=-left.x();HIT_SCENE.ry=-left.y();HIT_SCENE.rz=-left.z();HIT_SCENE.ux=up.x();HIT_SCENE.uy=up.y();HIT_SCENE.uz=up.z();
        int particles=mc.options.particles().get().getId();
        HIT_SCENE.quality=(particles==0?.46:particles==1?.32:.18)*(cam.distanceTo(target)>32?.7:1);
        HIT_SCENE.calm=mc.options.hideLightningFlash().get()||mc.options.screenEffectScale().get()<.35;
        // The same cast nonce covers multiple corridor targets; mix a stable UUID
        // only for Gravity Abyss so each victim has its own reproducible wound.
        int hitSeed=c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.MULTIPLEX_MAGIC
            ?c.nonce()^Integer.rotateLeft(c.uuid().hashCode(),11):c.nonce();
        HIT_SCENE.draw(c.page(),hitSeed,age,target.x,target.y,target.z,c.width(),c.height(),c.survived(),c.coldTicks());
        int total=0;
        var buffers=mc.renderBuffers().bufferSource();
        Matrix4f m=event.getPoseStack().last().pose();
        for(int list:new int[]{GlowMesh.SOLID,GlowMesh.LIGHT}){
            boolean additive=list==GlowMesh.LIGHT;
            int quads=Math.min(HIT_MESH.quads[list],320-total); if(quads<=0)continue;
            total+=quads;
            var type=additive?Types.LIGHT:Types.MATERIAL;
            VertexConsumer out=buffers.getBuffer(type);
            float[] data=HIT_MESH.at[list];int[] argb=HIT_MESH.argb[list];
            try {
                for(int i=0,v=0;v<quads*4;v++,i+=5){
                    int rgba=argb[v],a=rgba>>>24;
                    if(HIT_SCENE.calm&&additive)a=(int)(a*.45);
                    int k=additive?a:255;
                    var vertex=out.addVertex(m,data[i],data[i+1],data[i+2]).setUv(data[i+3],data[i+4]).setColor((rgba>>16&255)*k/255,(rgba>>8&255)*k/255,(rgba&255)*k/255,additive?255:a);
                    if(!additive)vertex.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.pack(9,12)).setNormal(0,1,0);
                }
            }finally{buffers.endBatch(type);}
        }
        return total;
    }
}
