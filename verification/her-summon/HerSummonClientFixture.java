package dev.yucktheslime.tensurahearthwright.client.hersummon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.brain.VillagerBrain;
import net.conczin.mca.client.render.VillagerEntityMCARenderer;
import net.conczin.mca.util.network.datasync.CDataParameter;
import net.conczin.mca.util.network.datasync.CTrackedEntity;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.nio.file.Files;
import java.nio.file.Path;

/** Disposable graphical fixture. Never included in production JAR. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,value=Dist.CLIENT)
public final class HerSummonClientFixture {
    private static boolean poseChecked;
    @SuppressWarnings("unchecked")
    private static void checkCombatPose(Minecraft mc,VillagerEntityMCA actor){
        try{
            var field=VillagerBrain.class.getDeclaredField("PANICKING");field.setAccessible(true);
            var panic=(CDataParameter<Boolean>)field.get(null);
            var tracked=(CTrackedEntity)actor;
            boolean old=actor.getVillagerBrain().isPanicking();
            String skin=actor.getSkin();
            var renderer=(VillagerEntityMCARenderer)mc.getEntityRenderDispatcher().getRenderer(actor);
            var model=renderer.getModel();
            float swing=model.attackTime;
            try{
                model.attackTime=0;
                tracked.setTrackedValue(panic,false);
                model.prepareMobModel(actor,0,0,0);
                model.setupAnim(actor,0,0,12,0,0);
                float idle=model.rightArm.xRot,idleLeft=model.leftArm.xRot;
                model.attackTime=.5f;
                model.prepareMobModel(actor,0,0,0);
                model.setupAnim(actor,0,0,12,0,0);
                float expected=model.rightArm.xRot,expectedLeft=model.leftArm.xRot;
                if(Math.max(Math.abs(expected-idle),Math.abs(expectedLeft-idleLeft))<.1f)throw new AssertionError("Native melee swing missing");
                tracked.setTrackedValue(panic,true);
                if(!actor.getVillagerBrain().isPanicking())throw new AssertionError("MCA panic control not active");
                model.prepareMobModel(actor,0,0,0);
                model.setupAnim(actor,0,0,12,0,0);
                if(Math.abs(model.rightArm.xRot-expected)>.0001f||Math.abs(model.leftArm.xRot-expectedLeft)>.0001f||!actor.getVillagerBrain().isPanicking())
                    throw new AssertionError("Jinkyung panic override still replaces melee");
                // Same real native model with an ordinary skin is a negative control.
                actor.setSkin("minecraft:textures/entity/villager/villager.png");
                if(HerSummonModels.isJinkyung(actor.getSkin()))throw new AssertionError("Control skin not changed");
                model.prepareMobModel(actor,0,0,0);
                model.setupAnim(actor,0,0,12,0,0);
                if(Math.abs(model.rightArm.xRot-expected)<.5f||Math.abs(model.leftArm.xRot)<2f)
                    throw new AssertionError("Ordinary MCA panic animation was suppressed");
                System.out.println("PASS HER_SUMMON native combat arm pose: melee swing preserved; tracked panic unchanged; ordinary MCA wave preserved");
            }finally{actor.setSkin(skin);tracked.setTrackedValue(panic,old);model.attackTime=swing;}
        }catch(Exception e){throw new IllegalStateException("Her Summon native combat pose regression",e);}
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null&&mc.level!=null){
            if(mc.screen!=null)mc.setScreen(null);
            if(Files.exists(Path.of("her-photo.flag"))){
                if(!poseChecked)for(var entity:mc.level.entitiesForRendering()){
                    if(entity instanceof VillagerEntityMCA actor&&HerSummonModels.isJinkyung(actor.getSkin())){
                        checkCombatPose(mc,actor);poseChecked=true;break;
                    }
                }
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.fov().set(45);mc.options.hideGui=true;
            }
        }
    }
}
