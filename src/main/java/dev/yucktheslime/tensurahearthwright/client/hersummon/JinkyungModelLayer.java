package dev.yucktheslime.tensurahearthwright.client.hersummon;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemDisplayContext;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import net.conczin.mca.client.model.VillagerEntityModelMCA;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Only Jinkyung's appearance is replaced; the actor remains a real MCA villager with its
 * normal native pose driver, held-item/armor layers, marriage, inventory and family tree.
 * Static sculpted hair has separate authored cuboids, not simulation or entity replacement. */
public final class JinkyungModelLayer extends RenderLayer<VillagerEntityMCA,VillagerEntityModelMCA<VillagerEntityMCA>> {
    private static final List<String> BONES=List.of("head","body","rightArm","leftArm","rightLeg","leftLeg");
    private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/entity/her_summon/jinkyung_geometry.png");
    private static volatile boolean ready;
    private static volatile int styleMask;
    private static final ResourceLocation HD_TEX=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/vfx/her_summon/white.png");
    private static final java.util.Set<String> HD_RENDERED=new java.util.HashSet<>();
    private final JinkyungStyleMesh[] styles=new JinkyungStyleMesh[dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.MAX_TIER];
    private final ModelPart authored;
    private final JinkyungStage1Model stage1;
    public static final float STAGE1_HEAD_SCALE=0.85f;
    public static final float STAGE1_NECK_HEIGHT=8f*(1f-STAGE1_HEAD_SCALE);
    private static final ResourceLocation NECK_TEXTURE=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/entity/her_summon/jinkyung_neck.png");
    private final ModelPart stage1Neck;
    private final JinkyungWindHair windHair;
    private static final java.util.Set<java.util.UUID> RENDERED=new java.util.HashSet<>();
    public JinkyungModelLayer(RenderLayerParent<VillagerEntityMCA,VillagerEntityModelMCA<VillagerEntityMCA>> parent){
        super(parent);
        MeshDefinition neckMesh=new MeshDefinition();
        neckMesh.getRoot().addOrReplaceChild("neck",CubeListBuilder.create().texOffs(0,0)
            .addBox(-1.5f,-STAGE1_NECK_HEIGHT-0.45f,-1.35f,3f,STAGE1_NECK_HEIGHT+0.85f,2.7f),PartPose.ZERO);
        stage1Neck=LayerDefinition.create(neckMesh,16,16).bakeRoot();
        authored=bake();stage1=JinkyungStage1Model.create();windHair=JinkyungWindHair.create();int loaded=0;for(int i=0;i<styles.length;i++){styles[i]=JinkyungStyleMesh.load(i+1);if(styles[i]!=null)loaded|=1<<i;}if(stage1!=null)loaded|=1;styleMask=loaded;ready=authored!=null||stage1!=null||styles[0]!=null;
    }
    public static boolean ready(){return ready;}
    public static boolean hasStyle(int stage){return stage>0&&stage<=stylesCount()&&(styleMask&(1<<(stage-1)))!=0;}
    private static int stylesCount(){return dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.MAX_TIER;}
    private static float[] vec(JsonObject o,String key){
        JsonArray a=o.getAsJsonArray(key);return new float[]{a.get(0).getAsFloat(),a.get(1).getAsFloat(),a.get(2).getAsFloat()};
    }
    private static ModelPart bake(){
        try(var stream=JinkyungModelLayer.class.getResourceAsStream("/assets/tensura_hearthwright/models/entity/jinkyung.json")){
            if(stream==null)throw new IllegalStateException("missing authored mesh");
            JsonObject source=JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
            MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
            for(String name:BONES)root.addOrReplaceChild(name,CubeListBuilder.create(),PartPose.ZERO);
            int count=0;
            for(JsonElement element:source.getAsJsonArray("parts")){
                JsonObject p=element.getAsJsonObject();String bone=p.get("bone").getAsString(),name=p.get("name").getAsString();
                if(!BONES.contains(bone))throw new IllegalArgumentException("Unknown bone "+bone);
                float[] origin=vec(p,"origin"),size=vec(p,"size"),pivot=vec(p,"pivot"),rot=vec(p,"rotation");
                JsonArray uv=p.getAsJsonArray("uv");
                root.getChild(bone).addOrReplaceChild(name,CubeListBuilder.create().texOffs(uv.get(0).getAsInt(),uv.get(1).getAsInt())
                    .addBox(origin[0]-pivot[0],origin[1]-pivot[1],origin[2]-pivot[2],size[0],size[1],size[2]),
                    PartPose.offsetAndRotation(pivot[0],pivot[1],pivot[2],(float)Math.toRadians(rot[0]),(float)Math.toRadians(rot[1]),(float)Math.toRadians(rot[2])));
                count++;
            }
            if(count<30||count>80)throw new IllegalArgumentException("Unexpected mesh cuboids "+count);
            dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.info("HER_SUMMON model baked {} custom articulated cuboids",count);
            return LayerDefinition.create(mesh,source.get("texture_width").getAsInt(),source.get("texture_height").getAsInt()).bakeRoot();
        }catch(Exception ex){
            dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.error("HER_SUMMON custom model unavailable; retaining original skin",ex);return null;
        }
    }
    @Override public void render(PoseStack pose,MultiBufferSource buffer,int light,VillagerEntityMCA actor,float limb,float limbAmount,float delta,float age,float yaw,float pitch){
        int stage=HerSummonModels.stage(actor.getSkin());if(stage==0||actor.isInvisible())return;
        if(stage==1){
            // Native MCA body and skin stay visible. Add a slim neck and the reusable wind hair.
            var hairModel=getParentModel();
            if(hairModel.body.visible&&hairModel.head.visible){
                pose.pushPose();
                hairModel.body.translateAndRotate(pose);
                stage1Neck.render(pose,buffer.getBuffer(RenderType.entityCutoutNoCull(NECK_TEXTURE)),light,
                    LivingEntityRenderer.getOverlayCoords(actor,0));
                pose.popPose();
            }
            windHair.animate(actor, age, limbAmount, JinkyungWindHair.styleFor(stage));
            pose.pushPose();
            hairModel.head.translateAndRotate(pose);
            var hairConsumer=buffer.getBuffer(RenderType.entityCutoutNoCull(JinkyungWindHair.TEXTURE));
            windHair.render(pose, hairConsumer, light, LivingEntityRenderer.getOverlayCoords(actor,0));
            pose.popPose();
            return;
        }
        boolean useStage1=false;JinkyungStyleMesh style=styles[stage-1];if(style==null&&authored==null)return;
        if(RENDERED.add(actor.getUUID())) dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.info("HER_SUMMON custom model rendered actor={}",actor.getUUID());
        var model=getParentModel();
        if(useStage1)stage1.animateHair(age,limb,limbAmount);
        if((useStage1||style!=null)&&HD_RENDERED.add(actor.getUUID()+":"+stage))dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.info("HER_SUMMON style mesh rendered actor={} stage={}",actor.getUUID(),stage);
        var consumer=buffer.getBuffer(RenderType.entityCutoutNoCull(useStage1?JinkyungStage1Model.TEXTURE:(style!=null?ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/entity/her_summon/jinkyung_style_"+stage+".png"):TEXTURE)));
        int overlay=LivingEntityRenderer.getOverlayCoords(actor,0);
        HerSummonVfxClient.Cue cue=HerSummonVfxClient.current(actor.getId());
        // Claude owns the laser's existing gesture/VFX; other skills use native pre-layer choreography.
        boolean laser=cue!=null&&cue.data().kind()==dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.EarthItem.LASER_POINTER;
        float lift=0;
        if(laser){double t=Math.min(1,cue.age()/cue.data().length());double f=cue.data().phase()==0?Math.min(1,t*2.4):Math.min(1,(1-t)*3);lift=(float)(f*f*(3-2*f));}
        for(String bone:BONES){
            ModelPart nativeBone=switch(bone){case "head"->model.head;case "body"->model.body;case "rightArm"->model.rightArm;case "leftArm"->model.leftArm;case "rightLeg"->model.rightLeg;default->model.leftLeg;};
            if(!nativeBone.visible)continue;
            pose.pushPose();
            if(useStage1||style!=null)switch(bone){case "head"->pose.translate(0,-2.3/16,0);case "rightLeg"->pose.translate(-.1/16,-4.75/16,0);case "leftLeg"->pose.translate(.1/16,-4.75/16,0);default->{}}
            nativeBone.translateAndRotate(pose);
            if(laser){
                if(bone.equals("rightArm"))pose.mulPose(Axis.XP.rotationDegrees(-72*lift));
                if(bone.equals("leftArm"))pose.mulPose(Axis.XP.rotationDegrees(-18*lift));
                if(bone.equals("body"))pose.mulPose(Axis.YP.rotationDegrees(-9*lift));
            }
            if(useStage1){ModelPart part=stage1.bone(bone);if(part!=null)part.render(pose,consumer,light,overlay,0xffffffff);}else if(style!=null)style.render(bone,pose.last(),consumer,light,overlay);else authored.getChild(bone).render(pose,consumer,light,overlay,0xffffffff);
            pose.popPose();
        }
        if(JinkyungCombatAnimator.showProp(cue)){
            pose.pushPose();model.rightArm.translateAndRotate(pose);if(laser)pose.mulPose(Axis.XP.rotationDegrees(-72*lift));
            pose.translate(.01,.65,-.04);pose.mulPose(Axis.XP.rotationDegrees(-90));pose.mulPose(Axis.YP.rotationDegrees(180));
            Minecraft.getInstance().getItemRenderer().renderStatic(HerSummonModels.visual(cue.data().kind()),ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,light,overlay,pose,buffer,actor.level(),actor.getId());
            pose.popPose();
        }
    }
}
