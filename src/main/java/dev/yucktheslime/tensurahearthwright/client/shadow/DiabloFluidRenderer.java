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
    /** The three spells with a cutscene. */
    private static final BusterScenes BUSTER=new BusterScenes(MESH);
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
        static final RenderType DARK=RenderType.create("hearthwright_diablo_dark",DefaultVertexFormat.POSITION_TEX_COLOR,VertexFormat.Mode.QUADS,1536,false,false,RenderType.CompositeState.builder()
            .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
            .setTextureState(new TextureStateShard(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/glow.png"),true,false))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false));
        static final RenderType THRONE_SKY=RenderType.create("hearthwright_throne_sky",DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS,65536,false,false,RenderType.CompositeState.builder()
            .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
            .setTextureState(new TextureStateShard(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/cross_reverie/abyssal_throne_sky.png"),true,false))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST)
            .setWriteMaskState(COLOR_DEPTH_WRITE).setCullState(NO_CULL).createCompositeState(false));
        private static RenderType make(String name,boolean additive){return RenderType.create(name,DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS,65536,false,false,RenderType.CompositeState.builder()
            .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
            .setTextureState(new TextureStateShard(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/glow.png"),true,false))
            .setTransparencyState(additive?LIGHTNING_TRANSPARENCY:TRANSLUCENT_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST)
            .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false));}
    }
    public static void draw(RenderLevelStageEvent event,CrossReverieCue c,double age,Vec3 actor,Vec3 direction,java.util.List<FreeziaFrostSurface.Face> frost){
        Minecraft mc=Minecraft.getInstance();Vec3 cam=event.getCamera().getPosition();
        if(cam.distanceTo(new Vec3(c.x(),c.y(),c.z()))>160+c.radius()&&cam.distanceTo(actor)>64&&!dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCinematics.filming(c.caster(),c.nonce()))return;
        var left=event.getCamera().getLeftVector();var up=event.getCamera().getUpVector();
        MESH.clear();SCENE.camX=cam.x;SCENE.camY=cam.y;SCENE.camZ=cam.z;
        SCENE.rx=-left.x();SCENE.ry=-left.y();SCENE.rz=-left.z();SCENE.ux=up.x();SCENE.uy=up.y();SCENE.uz=up.z();
        int particles=mc.options.particles().get().getId();
        SCENE.quality=(particles==0?.55:particles==1?.42:.28)*(cam.distanceTo(actor)>80?.75:1);
        SCENE.calm=mc.options.hideLightningFlash().get()||mc.options.screenEffectScale().get()<.35;
        Vec3 flat=direction.multiply(1,0,1);flat=flat.lengthSqr()<1e-5?new Vec3(0,0,1):flat.normalize();
        SCENE.staffHeld=mc.level!=null&&mc.level.getEntity(c.caster()) instanceof net.minecraft.world.entity.LivingEntity holder
            &&(holder.getMainHandItem().is(dev.yucktheslime.tensurahearthwright.registry.ModItems.CROSS_REVERIE_STAFF.get())||holder.getOffhandItem().is(dev.yucktheslime.tensurahearthwright.registry.ModItems.CROSS_REVERIE_STAFF.get()));
        SCENE.pngSeals=true;
        SCENE.closeIce=false;
        if(c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.FREEZE_ZONE&&c.phase()==CrossReverieCue.CHARGE&&mc.level!=null){
            var caster=mc.level.getEntity(c.caster());
            SCENE.closeIce=caster!=null&&dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieSealRenderer.closeTarget(caster);
        }
        SCENE.victimRadius=.5;
        SCENE.chainVictims=dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.abyssChain(c.page())&&c.phase()!=CrossReverieCue.CHARGE?dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieHitVfx.chainVictims(c.caster(),c.nonce(),event.getPartialTick().getGameTimeDeltaPartialTick(false)):new double[0][];
        if(mc.level!=null&&c.phase()!=CrossReverieCue.CHARGE&&dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.darkFamily(c.page())){
            Vec3 at=new Vec3(c.x(),c.y(),c.z());
            SCENE.victimRadius=victimRadius(mc.level,at,c.caster());
        }
        if(c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.ABYSSAL_THRONE){
            SCENE.throneSky=dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_SKY);SCENE.throneChasm=dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_CHASM);
            SCENE.throneMeteors=dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_METEORS);SCENE.throneShadow=dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_SHADOW);
            SCENE.throneChains=dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_CHAINS);SCENE.throneShatter=dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_SHATTER);
            SCENE.throneSpace=dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_SPACE)&&dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCinematics.throneFilm(c.caster(),c.nonce());
            SCENE.throneVictims=c.phase()==CrossReverieCue.DESCENT&&mc.level!=null?throneVictims(mc.level,c,event.getPartialTick().getGameTimeDeltaPartialTick(false)):new double[0][];
        }
        Vec3 aimAt=new Vec3(c.x(),c.y(),c.z());
        if(c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.DARK_ARC_SEEK&&c.phase()==CrossReverieCue.IMPACT&&c.radius()>0&&c.radius()<2&&!dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCombatVfx.isGateArrow(c)&&mc.level!=null){
            double best=36;Vec3 fixed=aimAt;
            for(var e:mc.level.entitiesForRendering()){
                if(!(e instanceof net.minecraft.world.entity.monster.Enemy)||!e.isAlive())continue;
                Vec3 mid=e.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false)).add(0,e.getBbHeight()*.5,0);
                double d=mid.distanceToSqr(fixed);if(d<best){best=d;aimAt=mid;}
            }
        }
        SCENE.copies=c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.MULTIPLEX_MAGIC?dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCombatVfx.copies(c.caster(),c.nonce()):new double[0][];
        SCENE.sinceSplit=c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.MULTIPLEX_MAGIC?dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCombatVfx.sinceSplit(c.caster(),c.nonce(),event.getPartialTick().getGameTimeDeltaPartialTick(false)):-1;
        SCENE.virtualCopies=dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCombatVfx.virtualCopies(c.caster(),c.nonce());
        SCENE.liveCopies=c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.MULTIPLEX_MAGIC&&c.phase()!=CrossReverieCue.CHARGE?dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCombatVfx.liveCopies(c.caster(),c.nonce(),event.getPartialTick().getGameTimeDeltaPartialTick(false)):new double[0][][];
        SCENE.ladderRelease=c.phase()==CrossReverieCue.DESCENT&&dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCombatVfx.ladderRelease(c.caster(),c.nonce());
        SCENE.gateArrows=dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCombatVfx.gateArrows(c,event.getPartialTick().getGameTimeDeltaPartialTick(false));
        boolean buster=BusterScenes.draws(c.page(),c.phase());
        if(buster){
            BUSTER.camX=cam.x;BUSTER.camY=cam.y;BUSTER.camZ=cam.z;BUSTER.rx=SCENE.rx;BUSTER.ry=SCENE.ry;BUSTER.rz=SCENE.rz;BUSTER.ux=SCENE.ux;BUSTER.uy=SCENE.uy;BUSTER.uz=SCENE.uz;
            BUSTER.dims=dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCinematics.filming(c.caster(),c.nonce());
            BUSTER.quality=(particles==0?1:particles==1?.7:.4)*(!BUSTER.dims&&cam.distanceTo(actor)>80?.6:1);BUSTER.calm=SCENE.calm;
            if(c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.ABYSSAL_THRONE){BUSTER.sky=SCENE.throneSky;BUSTER.chasm=SCENE.throneChasm;BUSTER.meteors=SCENE.throneMeteors;BUSTER.shadow=SCENE.throneShadow;BUSTER.chains=SCENE.throneChains;BUSTER.shatter=SCENE.throneShatter;BUSTER.space=SCENE.throneSpace;BUSTER.victims=SCENE.throneVictims;}
            BUSTER.struck=SCENE.chainVictims;
            BUSTER.draw(c.page(),c.phase(),c.nonce(),age,c.ticks(),c.radius(),actor.x,actor.y,actor.z,flat.x,flat.z,aimAt.x,aimAt.y,aimAt.z);
        }else SCENE.draw(c.page(),c.phase(),c.nonce(),age,c.ticks(),c.radius(),actor.x,actor.y,actor.z,flat.x,flat.z,aimAt.x,aimAt.y,aimAt.z);
        SIGIL_MESH.clear();
        SIGILS.camX=cam.x;SIGILS.camY=cam.y;SIGILS.camZ=cam.z;
        SIGILS.rx=SCENE.rx;SIGILS.ry=SCENE.ry;SIGILS.rz=SCENE.rz;SIGILS.ux=SCENE.ux;SIGILS.uy=SCENE.uy;SIGILS.uz=SCENE.uz;
        SIGILS.quality=SCENE.quality;SIGILS.calm=SCENE.calm;
        // Pages with their own texture seal, and the restored V48 dark family, skip procedural sigils.
        boolean ownSeal=c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.HEAVENS_FALL||c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.MULTIPLEX_MAGIC
            ||dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.darkFamily(c.page())
            ||dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieSealRenderer.replaces(dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieSealRenderer.shown(c.page(),c.phase(),age));
        if(c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.FREEZE_ZONE&&c.phase()==CrossReverieCue.CHARGE)ownSeal=true;
        if(!ownSeal)SIGILS.draw(c.page(),c.phase(),c.nonce(),age,c.ticks(),c.radius(),actor.x,actor.y,actor.z,flat.x,flat.z,c.x(),c.y(),c.z());
        if(!frost.isEmpty()){
            boolean blizzard=c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.CROSS_BLIZZARD;
            double front=blizzard?c.radius()*Math.max(0,Math.min(1,(age-10)/12)):16*Math.min(1,age/32),fade=Math.min(1,Math.max(0,(100-age)/20.0));
            int max=particles==2?700:particles==1?1100:1600,n=0;
            if(blizzard)max=Math.min(max,Math.max(0,2200-MESH.quads[GlowMesh.SOLID]));
            for(var face:frost){
                if(face.distance()>front||n++>=max)break;
                double opacity=Math.min(1,Math.max(0,(front-face.distance())*.7))*fade;
                SCENE.frostFace(face.x(),face.y(),face.z(),face.face(),opacity);
            }
        }
        var buffers=mc.renderBuffers().bufferSource(); Matrix4f m=event.getPoseStack().last().pose();
        if(c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.ABYSSAL_THRONE&&c.phase()==CrossReverieCue.DESCENT&&SCENE.throneSky){
            double T=age*dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.THRONE_DURATION/Math.max(1,c.ticks());
            if(!(SCENE.throneSpace&&T>=dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.THRONE_SPACE&&T<dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.THRONE_VERDICT))throneDome(buffers,m,c,cam,T);
        }
        submit(buffers,m,MESH,c,SCENE.calm);
        submit(buffers,m,SIGIL_MESH,c,SIGILS.calm);
    }
    /** Dithered gradient dome, so the dark red sky shows no vertex-color banding. */
    private static void throneDome(net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers,Matrix4f m,CrossReverieCue c,Vec3 cam,double T){
        double q=Math.max(0,Math.min(1,T/dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.THRONE_CLOSED));
        double reach=Math.PI*.5*q*q*(3-2*q);
        if(reach<=0)return;
        double r=Math.max(8,Math.min(64,c.radius()>0?c.radius():48));
        double x=c.x()-cam.x,y=c.y()-1-cam.y,z=c.z()-cam.z;
        float fogStart=com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart();
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        VertexConsumer out=buffers.getBuffer(Types.THRONE_SKY);
        int n=48,rows=16;
        try{
            for(int j=0;j<rows;j++){
                double l0=Math.PI*.5*j/rows;if(l0>=reach)break;
                double l1=Math.min(reach,Math.PI*.5*(j+1)/rows);
                for(int i=0;i<n;i++){
                    double u0=i/(double)n,u1=(i+1)/(double)n;
                    domeVertex(out,m,x,y,z,r,l0,u0);domeVertex(out,m,x,y,z,r,l1,u0);domeVertex(out,m,x,y,z,r,l1,u1);domeVertex(out,m,x,y,z,r,l0,u1);
                }
            }
        }finally{buffers.endBatch(Types.THRONE_SKY);com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(fogStart);}
    }
    private static void domeVertex(VertexConsumer out,Matrix4f m,double x,double y,double z,double r,double lat,double u){
        double o=u*Math.PI*2,cl=Math.cos(lat)*r;
        out.addVertex(m,(float)(x+Math.cos(o)*cl),(float)(y+Math.sin(lat)*r),(float)(z+Math.sin(o)*cl))
            .setUv((float)u,(float)Math.max(.002,Math.min(.998,1-lat/(Math.PI*.5)))).setColor(255,255,255,255);
    }
    /** Hostile creatures the client sees inside the domain: x, y, z, width, height. */
    public static double[][] throneVictims(net.minecraft.client.multiplayer.ClientLevel level,CrossReverieCue c,float partial){
        var list=new java.util.ArrayList<double[]>();
        Vec3 at=new Vec3(c.x(),c.y(),c.z());double r=c.radius();
        for(var e:level.entitiesForRendering()){
            if(e.getId()==c.caster()||!(e instanceof net.minecraft.world.entity.monster.Enemy)||!e.isAlive())continue;
            Vec3 q=e.getPosition(partial);
            if(q.distanceToSqr(at)>r*r)continue;
            list.add(new double[]{q.x,q.y,q.z,e.getBbWidth(),e.getBbHeight()});
            if(list.size()>=12)break;
        }
        return list.toArray(new double[0][]);
    }
    public static void drawStoneSeal(RenderLevelStageEvent event,CrossReverieCue c,Vec3 actor,Vec3 direction,double age,double a){
        Minecraft mc=Minecraft.getInstance();Vec3 cam=event.getCamera().getPosition();
        var left=event.getCamera().getLeftVector();var up=event.getCamera().getUpVector();
        MESH.clear();SCENE.camX=cam.x;SCENE.camY=cam.y;SCENE.camZ=cam.z;
        SCENE.rx=-left.x();SCENE.ry=-left.y();SCENE.rz=-left.z();SCENE.ux=up.x();SCENE.uy=up.y();SCENE.uz=up.z();
        SCENE.quality=.55;SCENE.calm=mc.options.hideLightningFlash().get()||mc.options.screenEffectScale().get()<.35;
        SCENE.stoneSealDraw(actor.x,actor.y,actor.z,direction.x,direction.z,age,a);
        submit(mc.renderBuffers().bufferSource(),event.getPoseStack().last().pose(),MESH,c,SCENE.calm);
    }
    /** Half-width of the creature standing where a dark spell lands. */
    public static double victimRadius(net.minecraft.client.multiplayer.ClientLevel level,Vec3 at,int caster){
        double best=4,r=.5;
        for(var e:level.entitiesForRendering()){
            if(e.getId()==caster||!(e instanceof net.minecraft.world.entity.LivingEntity))continue;
            double d=e.getBoundingBox().getCenter().distanceToSqr(at);
            if(d<best){best=d;r=Math.max(.5,e.getBbWidth()*.75+.25);}
        }
        return Math.min(r,4);
    }
    private static void submit(net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers,Matrix4f m,GlowMesh mesh,CrossReverieCue c,boolean calm){
        boolean buster=mesh==MESH&&BusterScenes.draws(c.page(),c.phase());
        if(buster&&mesh.quads[GlowMesh.DARK]>0){
            VertexConsumer out=buffers.getBuffer(Types.DARK);float[] data=mesh.at[GlowMesh.DARK];int[] argb=mesh.argb[GlowMesh.DARK];
            try{for(int i=0,v=0;v<mesh.quads[GlowMesh.DARK]*4;v++,i+=5)out.addVertex(m,data[i],data[i+1],data[i+2]).setUv(data[i+3],data[i+4]).setColor(argb[v]);}finally{buffers.endBatch(Types.DARK);}
        }
        for(int list: new int[]{GlowMesh.SOLID,GlowMesh.LIGHT}){
            int count=Math.min(mesh.quads[list],buster?list==GlowMesh.SOLID?5000:12000:list==GlowMesh.SOLID?2200:5200)*4;
            if(count<=0)continue;
            boolean additive=list==GlowMesh.LIGHT;
            boolean emissive=buster||c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.ABYSSAL_THRONE||c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.WHITE_NOVA||c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.APOCALYPSE_ABYSS||c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.ANNIHILATION_SPHERE||c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.CROSS_BLIZZARD||c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.MATOI_IZUNA||c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.MAGIC_MINE||c.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.ABSOLUTE_ZERO&&c.radius()<16;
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
        int hitSeed=dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.abyssChain(c.page())
            ?c.nonce()^Integer.rotateLeft(c.uuid().hashCode(),11):c.nonce();
        HIT_SCENE.playerVictim=mc.level!=null&&mc.level.getEntity(c.target()) instanceof net.minecraft.world.entity.player.Player;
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
