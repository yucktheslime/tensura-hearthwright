package dev.yucktheslime.tensurahearthwright.client.hersummon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import net.conczin.mca.client.model.VillagerEntityModelMCA;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * Adds reusable per-stage wind hair and virtual Earth-utility props on top of the native
 * MCA villager body and authored 64x64 skin for all Jinkyung stages (1-9).
 * The actor remains a real MCA villager with native pose driver, armor, held items, marriage and family tree.
 */
public final class JinkyungModelLayer extends RenderLayer<VillagerEntityMCA,VillagerEntityModelMCA<VillagerEntityMCA>> {
    public static final float STAGE1_HEAD_SCALE=0.85f;
    private static volatile boolean ready;
    private final JinkyungWindHair[] windHairByStage=new JinkyungWindHair[HerSummonContract.MAX_TIER];

    public JinkyungModelLayer(RenderLayerParent<VillagerEntityMCA,VillagerEntityModelMCA<VillagerEntityMCA>> parent){
        super(parent);
        for(int i=0;i<windHairByStage.length;i++) windHairByStage[i]=JinkyungWindHair.forStage(i+1);
        ready=true;
    }

    public static boolean ready(){return ready;}
    public static boolean hasStyle(int stage){return false;}

    @Override public void render(PoseStack pose,MultiBufferSource buffer,int light,VillagerEntityMCA actor,float limb,float limbAmount,float delta,float age,float yaw,float pitch){
        int stage=HerSummonModels.stage(actor.getSkin());
        if(stage==0||actor.isInvisible())return;
        var model=getParentModel();
        JinkyungWindHair hair=windHairByStage[Math.min(windHairByStage.length,stage)-1];
        hair.animate(actor, age, limbAmount, JinkyungWindHair.styleFor(stage));
        pose.pushPose();
        model.head.translateAndRotate(pose);
        var hairConsumer=buffer.getBuffer(RenderType.entityCutoutNoCull(JinkyungWindHair.TEXTURE));
        int overlay=LivingEntityRenderer.getOverlayCoords(actor,0);
        hair.render(pose, hairConsumer, light, overlay);
        pose.popPose();

        HerSummonVfxClient.Cue cue=HerSummonVfxClient.current(actor.getId());
        if(JinkyungCombatAnimator.showProp(cue)){
            boolean laser=cue.data().kind()==HerSummonContract.EarthItem.LASER_POINTER;
            float lift=0;
            if(laser){
                double t=Math.min(1,cue.age()/cue.data().length());
                double f=cue.data().phase()==0?Math.min(1,t*2.4):Math.min(1,(1-t)*3);
                lift=(float)(f*f*(3-2*f));
            }
            pose.pushPose();
            model.rightArm.translateAndRotate(pose);
            if(laser)pose.mulPose(Axis.XP.rotationDegrees(-72*lift));
            pose.translate(.01,.65,-.04);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            Minecraft.getInstance().getItemRenderer().renderStatic(
                HerSummonModels.visual(cue.data().kind()),
                ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                light, overlay, pose, buffer, actor.level(), actor.getId());
            pose.popPose();
        }
    }
}
