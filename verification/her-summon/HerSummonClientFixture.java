package dev.yucktheslime.tensurahearthwright.client.hersummon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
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
            ItemStack held=actor.getMainHandItem();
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
                // Exercise the authored sword timeline on the actual MCA model, independently of the render recording.
                actor.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
                float[] yaws=new float[3],arms=new float[3];
                float[] progress={.24f,.46f,.68f};
                for(int i=0;i<progress.length;i++){
                    model.attackTime=progress[i];model.prepareMobModel(actor,0,0,0);
                    model.setupAnim(actor,0,0,12,0,0);
                    yaws[i]=model.body.yRot;
                    arms[i]=actor.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?model.rightArm.xRot:model.leftArm.xRot;
                    if(!Float.isFinite(yaws[i])||!Float.isFinite(arms[i]))throw new AssertionError("Invalid authored combat pose");
                }
                if(Math.abs(yaws[0]-yaws[1])<.1f||Math.abs(arms[0]-arms[1])<.1f||Math.abs(arms[1]-arms[2])<.1f)
                    throw new AssertionError("Authored sword windup/contact/recovery not distinct");
                System.out.println("PASS HER_SUMMON authored sword timeline, torso yaw and attack arm differ across phases");
                actor.setItemSlot(EquipmentSlot.MAINHAND,held);
                model.attackTime=.5f;
                // Same real native model with an ordinary skin is a negative control.
                actor.setSkin("minecraft:textures/entity/villager/villager.png");
                if(HerSummonModels.isJinkyung(actor.getSkin()))throw new AssertionError("Control skin not changed");
                model.prepareMobModel(actor,0,0,0);
                model.setupAnim(actor,0,0,12,0,0);
                if(Math.abs(model.rightArm.xRot-expected)<.5f||Math.abs(model.leftArm.xRot)<2f)
                    throw new AssertionError("Ordinary MCA panic animation was suppressed");
                System.out.println("PASS HER_SUMMON native combat arm pose: melee swing preserved; tracked panic unchanged; ordinary MCA wave preserved");
            }finally{actor.setItemSlot(EquipmentSlot.MAINHAND,held);actor.setSkin(skin);tracked.setTrackedValue(panic,old);model.attackTime=swing;}
        }catch(Exception e){throw new IllegalStateException("Her Summon native combat pose regression",e);}
    }
    // Only the disposable showcase client uses this camera, not the mod's players.
    private static void trackShowcase(Minecraft mc){
        VillagerEntityMCA actor=null;
        for(var entity:mc.level.entitiesForRendering()){
            if(entity instanceof VillagerEntityMCA v&&HerSummonModels.isJinkyung(v.getSkin())){actor=v;break;}
        }
        if(actor==null)return;
        Entity enemy=null;double best=28*28;
        for(var entity:mc.level.entitiesForRendering()){
            if(entity instanceof Enemy&&entity.isAlive()){
                double d=actor.distanceToSqr(entity);
                if(d<best){best=d;enemy=entity;}
            }
        }
        Vec3 center=actor.position().add(0,actor.getBbHeight()*.59,0);
        if(enemy!=null)center=center.add(enemy.position().add(0,enemy.getBbHeight()*.59,0)).scale(.5);
        Vec3 delta=center.subtract(mc.player.getEyePosition());
        double horizontal=Math.hypot(delta.x,delta.z);
        if(horizontal<.01)return;
        float yaw=(float)(Math.toDegrees(Math.atan2(delta.z,delta.x))-90);
        float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,horizontal));
        mc.player.setYRot(Mth.rotLerp(.30f,mc.player.getYRot(),yaw));
        mc.player.setXRot(Mth.lerp(.30f,mc.player.getXRot(),pitch));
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
                mc.options.fov().set(55);mc.options.hideGui=true;
                // Suppress the camera operator’s own potion overlay, not target or caster effects.
                mc.player.removeAllEffects();trackShowcase(mc);
            }
        }
    }
}
