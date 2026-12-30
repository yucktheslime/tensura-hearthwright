package dev.yucktheslime.tensurahearthwright.client.hersummon;

import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.EarthItem;
import net.conczin.mca.client.model.VillagerEntityBaseModelMCA;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Applies the visual choreography to the real native model BEFORE its armor, sleeve and held-item
 * layers render. The previous native pose is restored at the next setupAnim HEAD, including when
 * the same renderer instance is reused for an ordinary villager. No new entity or combat state.
 */
public final class JinkyungCombatAnimator {
    private JinkyungCombatAnimator(){}
    private record PartState(float x,float y,float z,float rx,float ry,float rz) {
        static PartState of(ModelPart p){return new PartState(p.x,p.y,p.z,p.xRot,p.yRot,p.zRot);}
        void restore(ModelPart p){p.x=x;p.y=y;p.z=z;p.xRot=rx;p.yRot=ry;p.zRot=rz;}
    }
    public static final class BasePose {
        private final PartState body,rightArm,leftArm,rightLeg,leftLeg;
        private BasePose(VillagerEntityBaseModelMCA<?> m){
            body=PartState.of(m.body);rightArm=PartState.of(m.rightArm);leftArm=PartState.of(m.leftArm);
            rightLeg=PartState.of(m.rightLeg);leftLeg=PartState.of(m.leftLeg);
        }
        public void restore(VillagerEntityBaseModelMCA<?> m){
            body.restore(m.body);rightArm.restore(m.rightArm);leftArm.restore(m.leftArm);
            rightLeg.restore(m.rightLeg);leftLeg.restore(m.leftLeg);
        }
    }
    private static float lerp(float a,float b,float t){return a+(b-a)*t;}
    private static float clamp(float n){return Math.max(0,Math.min(1,n));}
    private static void arm(ModelPart a,float x,float y,float z,float weight){
        a.xRot=lerp(a.xRot,x,weight);a.yRot=lerp(a.yRot,y,weight);a.zRot=lerp(a.zRot,z,weight);
    }
    private static void shoulder(ModelPart a,ModelPart b,float yaw){
        float x=a.x-b.x,z=a.z-b.z;float c=(float)Math.cos(yaw),s=(float)Math.sin(yaw);
        a.x=b.x+c*x+s*z;a.z=b.z-s*x+c*z;
    }
    public static BasePose apply(VillagerEntityBaseModelMCA<?> m,VillagerEntityMCA actor,int stage,float limbAmount){
        // Snapshot before any edits, including shoulder alignment.
        BasePose base=new BasePose(m);
        var earth=HerSummonVfxClient.current(actor.getId());
        var learned=HerSummonVfxClient.currentLearned(actor.getId());
        boolean laser=earth!=null&&earth.data().kind()==EarthItem.LASER_POINTER;
        boolean armed=!actor.getMainHandItem().isEmpty();
        float guardWeight=actor.isAggressive()?clamp(.92f-limbAmount*.32f):0;
        JinkyungCombatChoreography.Frame frame=null;
        boolean mirror=actor.getMainArm()==HumanoidArm.LEFT;
        if(!laser&&!actor.isPassenger()&&!actor.isBaby()){
            if(earth!=null){
                frame=JinkyungCombatChoreography.earth(earth.data().kind(),earth.data().phase(),earth.age(),earth.data().length());
                // The authored Earth utility is a right-hand visual, irrespective of weapon handedness.
                mirror=false;
            }else if(learned!=null){
                frame=JinkyungCombatChoreography.learned(learned.data().kind(),learned.data().phase(),learned.age(),learned.data().length());
            }
            // Long-lived cast fields do not hide subsequent real sword swings.
            if((frame==null||frame.weight()==0)&&!actor.isUsingItem()&&m.attackTime>0){
                frame=JinkyungCombatChoreography.melee(m.attackTime,armed);
                mirror=actor.getMainArm()==HumanoidArm.LEFT;
            }
            // Blend into the guard rather than popping into it at the end of a cast.
            if(guardWeight>0&&!actor.isUsingItem()){
                var guard=JinkyungCombatChoreography.guard(armed);
                if(actor.getMainArm()==HumanoidArm.LEFT)guard=guard.mirror();
                if(frame==null)frame=new JinkyungCombatChoreography.Frame(guard,guardWeight);
                else frame=new JinkyungCombatChoreography.Frame(guard.blend(mirror?frame.pose().mirror():frame.pose(),frame.weight()),
                    Math.max(guardWeight,frame.weight()));
                mirror=false;
            }
        }
        if(frame!=null&&frame.weight()>0){
            var p=mirror?frame.pose().mirror():frame.pose();
            float w=clamp(frame.weight());
            // Shoulder pivots follow the same torso yaw as the chest mesh, not detached air swings.
            float torsoYaw=lerp(m.body.yRot,p.torsoY(),w);
            float deltaYaw=torsoYaw-m.body.yRot;
            shoulder(m.rightArm,m.body,deltaYaw);shoulder(m.leftArm,m.body,deltaYaw);
            m.body.yRot=torsoYaw;m.body.xRot=lerp(m.body.xRot,p.torsoX(),w);
            arm(m.rightArm,p.rightX(),p.rightY()+torsoYaw*.40f,p.rightZ(),w);
            arm(m.leftArm,p.leftX(),p.leftY()+torsoYaw*.40f,p.leftZ(),w);
            // A planted staggered stance only when stationary and grounded; never fight the run or jump cycle.
            float footWeight=actor.onGround()?w*clamp(1-limbAmount*2.0f):0;
            m.rightLeg.xRot=lerp(m.rightLeg.xRot,p.rightLegX(),footWeight);
            m.leftLeg.xRot=lerp(m.leftLeg.xRot,p.leftLegX(),footWeight);
        }
        // Sculpted mesh shoulder is higher than the standard MCA skin. Apply the same offset directly
        // to the native bones so the actual sword, shield or virtual prop follows the sculpted hand.
        if(JinkyungModelLayer.hasStyle(stage)){
            m.rightArm.x-=.2f;m.rightArm.y-=2.6f;
            m.leftArm.x+=.2f;m.leftArm.y-=2.6f;
        }
        return base;
    }
    public static boolean showProp(HerSummonVfxClient.Cue cue){
        return cue!=null&&JinkyungCombatChoreography.showEarthProp(cue.data().kind(),cue.data().phase(),cue.age(),cue.data().length());
    }
}
