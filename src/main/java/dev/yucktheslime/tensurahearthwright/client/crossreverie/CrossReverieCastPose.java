package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.client.shadow.ShadowChargePose;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import static dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReveriePoseTimeline.Frame;

/** Cosmetic-only native model casting choreography keyed to real server CrossReverieCue packets.
 * The model setupAnim hook is the only writer. No renderer re-entry, entity swaps, movement,
 * flight capability, camera or equipment mutations. Vanilla and MCA use the same timeline.
 */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,value=Dist.CLIENT)
public final class CrossReverieCastPose {
    private CrossReverieCastPose() {}

    private static final int MAX_ACTIVE=32, MAX_RECENT=192;
    private enum Stage {CHARGE, CANCEL, RELEASE}
    private record CastKey(int caster,int nonce,String page,UUID uuid) {}
    private static final class Seen {
        int mask;
        long stamp;
        Seen(long stamp){this.stamp=stamp;}
    }
    private static final class Active {
        final CastKey key;
        final Stage stage;
        final long start;
        final int length, chargeTicks;
        final Frame from;
        Active(CastKey key,Stage stage,long start,int length,int chargeTicks,Frame from){
            this.key=key;this.stage=stage;this.start=start;
            this.length=length;this.chargeTicks=chargeTicks;this.from=from;
        }
        double age(double time){return Math.max(0,time-start);}
        Frame frame(double time){
            double age=age(time);
            return switch(stage){
                case CHARGE -> CrossReveriePoseTimeline.charge(key.page(),age,chargeTicks);
                case CANCEL -> CrossReveriePoseTimeline.cancel(age,from);
                case RELEASE -> CrossReveriePoseTimeline.release(key.page(),age,from);
            };
        }
    }
    private static final Map<Integer,Active> ACTIVE=new LinkedHashMap<>();
    private static final Map<CastKey,Seen> RECENT=new LinkedHashMap<>();
    // Model instances are shared across entities. Keep weak model keys (only float snapshots as
    // values), and undo our own changed rotations before the next native setupAnim invocation.
    // This also prevents additive torso/leg rotation accumulating across frames.
    private static final Map<HumanoidModel<?>,SavedPose> SAVED_MODELS=new WeakHashMap<>();
    private record Rotation(float x,float y,float z){
        static Rotation capture(ModelPart part){
            return part==null?null:new Rotation(part.xRot,part.yRot,part.zRot);
        }
        void restoreOwn(ModelPart part,Rotation written){
            if(part==null||written==null)return;
            part.xRot=CrossReveriePoseTimeline.restoreAxis(x,written.x,part.xRot);
            part.yRot=CrossReveriePoseTimeline.restoreAxis(y,written.y,part.yRot);
            part.zRot=CrossReveriePoseTimeline.restoreAxis(z,written.z,part.zRot);
        }
    }
    private record SavedPose(Rotation[] before,Rotation[] after){}
    private static ClientLevel lastLevel;
    private static long lastTick=Long.MIN_VALUE;

    private static void reset(ClientLevel level,long now){
        ACTIVE.clear();
        RECENT.clear();
        lastLevel=level;
        lastTick=now;
    }
    private static void prune(ClientLevel level,long now) {
        if(level!=lastLevel || now<lastTick){reset(level,now);return;}
        lastTick=now;
        if(level==null)return;
        ACTIVE.values().removeIf(a-> {
            if(now-a.start>=a.length)return true;
            var entity=level.getEntity(a.key.caster());
            return !(entity instanceof Player p) || !p.isAlive() || !p.getUUID().equals(a.key.uuid());
        });
        RECENT.entrySet().removeIf(e->now-e.getValue().stamp>500);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        ClientLevel level=Minecraft.getInstance().level;
        prune(level,level==null?0:level.getGameTime());
    }

    /** Call from the existing queued-main-thread cue receiver, before the unrelated sigil art filter. */
    public static void receive(CrossReverieCue cue){
        ClientLevel level=Minecraft.getInstance().level;
        if(level==null||cue==null||cue.page()==null)return;
        String page=cue.page().id();
        if(!CrossReveriePoseTimeline.supports(page))return;
        if(!validPhase(cue.phase()))return;
        long now=level.getGameTime();
        prune(level,now);
        var entity=level.getEntity(cue.caster());
        if(!(entity instanceof Player player)||!player.isAlive())return;
        Active prior=ACTIVE.get(cue.caster());
        if(page.equals("freeze_zone")){
            // A close target turns this charge into Absolute Zero, so it takes the wrist brace.
            if(prior!=null&&prior.key.nonce()==cue.nonce()&&prior.key.page().equals("absolute_zero"))page="absolute_zero";
            else if(cue.phase()==CrossReverieCue.CHARGE&&CrossReverieSealRenderer.closeTarget(player))page="absolute_zero";
        }
        CastKey key=new CastKey(cue.caster(),cue.nonce(),page,player.getUUID());
        Active current=ACTIVE.get(cue.caster());
        boolean matching=current!=null&&key.equals(current.key);
        Seen seen=RECENT.computeIfAbsent(key,k->new Seen(now));
        int bit=1<<cue.phase();
        if((seen.mask&bit)!=0)return;
        int earlier=seen.mask;
        seen.mask|=bit;
        seen.stamp=now;
        while(RECENT.size()>MAX_RECENT)RECENT.remove(RECENT.keySet().iterator().next());

        if(cue.phase()==CrossReverieCue.CHARGE){
            // Never resurrect an old nonce after its stop/release/impact was already observed.
            if(earlier!=0||cue.ticks()<=0)return;
            ACTIVE.remove(cue.caster());
            ACTIVE.put(cue.caster(),new Active(key,Stage.CHARGE,now,Math.min(200,cue.ticks()),
                Math.max(1,cue.page().chargeTicks),null));
        }else if(cue.phase()==CrossReverieCue.STOP){
            if(!matching)return;
            Frame currentFrame=current.frame(now);
            ACTIVE.put(cue.caster(),new Active(key,Stage.CANCEL,now,6,current.chargeTicks,currentFrame));
        }else {
            // A delayed impact must not play a second release flourish after its descent.
            if((earlier&((1<<CrossReverieCue.DESCENT)|(1<<CrossReverieCue.IMPACT)))!=0)return;
            // Ignore a stale nonce if a different cast is already active on this player.
            boolean rapid=cue.page().rapid()&&cue.phase()==CrossReverieCue.DESCENT
                &&current!=null&&current.key.page().equals(page);
            boolean continuation=current!=null&&current.key.nonce()==cue.nonce();
            if(current!=null&&!matching&&!rapid&&!continuation)return;
            Frame start=matching||rapid||continuation?current.frame(now):null;
            ACTIVE.remove(cue.caster());
            ACTIVE.put(cue.caster(),new Active(key,Stage.RELEASE,now,
                CrossReveriePoseTimeline.releaseLength(page),Math.max(1,cue.page().chargeTicks),start));
        }
        while(ACTIVE.size()>MAX_ACTIVE)ACTIVE.remove(ACTIVE.keySet().iterator().next());
    }

    private static boolean validPhase(int phase){
        return phase==CrossReverieCue.CHARGE||phase==CrossReverieCue.STOP||
               phase==CrossReverieCue.DESCENT||phase==CrossReverieCue.IMPACT;
    }

    /**
     * Run at the native setupAnim HEAD before any subsequent pose calculation, including a
     * different entity. Restore only fields still equal to our own write; a later legitimate
     * modification by another renderer/mod is never overwritten. Model positions/scales untouched.
     */
    public static boolean restoreModel(HumanoidModel<?> model){
        SavedPose saved=SAVED_MODELS.remove(model);
        if(saved==null)return false;
        ModelPart[] parts=poseParts(model);
        for(int i=0;i<Math.min(parts.length,saved.before().length);i++){
            Rotation before=saved.before()[i];
            if(before!=null)before.restoreOwn(parts[i],saved.after()[i]);
        }
        return true;
    }

    private static ModelPart[] poseParts(HumanoidModel<?> m){
        if(m instanceof PlayerModel<?> p)return new ModelPart[]{
            m.head,m.body,m.rightArm,m.leftArm,m.rightLeg,m.leftLeg,m.hat,
            p.rightSleeve,p.leftSleeve,p.rightPants,p.leftPants,p.jacket};
        return new ModelPart[]{m.head,m.body,m.rightArm,m.leftArm,m.rightLeg,m.leftLeg,m.hat};
    }
    private static Rotation[] capture(ModelPart[] parts){
        Rotation[] result=new Rotation[parts.length];
        for(int i=0;i<parts.length;i++)result[i]=Rotation.capture(parts[i]);
        return result;
    }
    /** Apply only rotation channels to matching layer parts. Native skin scales/positions remain. */
    private static void syncAngles(ModelPart wear,ModelPart base){
        if(wear==null||base==null)return;
        wear.xRot=base.xRot;
        wear.yRot=base.yRot;
        wear.zRot=base.zRot;
    }

    /**
     * Run once at the end of the native setupAnim pass. Arms have authored trajectories;
     * torso/head/stance are modest additive animation over native movement. A moving or airborne
     * player retains its native legs, and gliding/swimming/riding retain their essential posture.
     * Existing Shadow blade flourish takes precedence if a compatible mod overlaps cues.
     */
    public static boolean applyModel(HumanoidModel<?> model,LivingEntity entity){
        if(!(entity instanceof Player p))return false;
        Frame frame=frameFor(p,Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        if(frame==null)return false;
        if(ShadowChargePose.applyModel(model,entity))return false;

        // No native physics/input changes. Horizontal movement informs the visual stance only.
        var influence=CrossReveriePoseTimeline.influence(p.onGround()&&!p.getAbilities().flying,
            p.isFallFlying(),p.isSwimming(),p.isPassenger(),p.isCrouching(),
            Math.sqrt(p.getDeltaMovement().horizontalDistanceSqr()));
        ModelPart[] parts=poseParts(model);
        Rotation[] before=capture(parts);
        var physical=frame.pose().forRightDominant(p.getMainArm()==HumanoidArm.RIGHT);
        double w=frame.weight();
        applyArm(model.rightArm,physical.dominant(),w*influence.arms());
        applyArm(model.leftArm,physical.support(),w*influence.arms());
        addRelative(model.body,physical.torso(),w*influence.torso());
        addRelative(model.head,physical.head(),w*influence.head());
        // Head and torso are independent root joints; keep these accents small so shoulders
        // meet their body on both vanilla and MCA model widths, without pivot translations.
        addRelative(model.rightLeg,physical.dominantLeg(),w*influence.legs());
        addRelative(model.leftLeg,physical.supportLeg(),w*influence.legs());
        syncAngles(model.hat,model.head);
        if(model instanceof PlayerModel<?> playerModel){
            syncAngles(playerModel.rightSleeve,model.rightArm);
            syncAngles(playerModel.leftSleeve,model.leftArm);
            syncAngles(playerModel.rightPants,model.rightLeg);
            syncAngles(playerModel.leftPants,model.leftLeg);
            syncAngles(playerModel.jacket,model.body);
        }
        SAVED_MODELS.put(model,new SavedPose(before,capture(parts)));
        return true;
    }

    /** Same read-only sample for a genuinely held first-person staff. */
    static Frame frameFor(Player p,float partial){
        if(!p.isAlive()||p.isSleeping()||p.isSpectator())return null;
        ClientLevel level=Minecraft.getInstance().level;
        if(level==null||level!=lastLevel||p.level()!=level)return null;
        Active a=ACTIVE.get(p.getId());
        if(a==null||!a.key.uuid().equals(p.getUUID()))return null;
        double now=level.getGameTime()+(Float.isFinite(partial)?Math.max(0,Math.min(1,partial)):0);
        if(now<a.start||a.age(now)>=a.length)return null;
        Frame frame=a.frame(now);
        return frame.weight()<=0?null:frame;
    }

    private static void applyArm(ModelPart part,CrossReveriePoseTimeline.Arm arm,double weight){
        part.xRot=blendAngle(part.xRot,Math.toRadians(arm.pitch()),weight);
        part.yRot=blendAngle(part.yRot,Math.toRadians(arm.yaw()),weight);
        part.zRot=blendAngle(part.zRot,Math.toRadians(arm.roll()),weight);
    }

    private static void addRelative(ModelPart part,CrossReveriePoseTimeline.Arm accent,double weight){
        if(weight<=0||!Double.isFinite(weight))return;
        part.xRot=addAngle(part.xRot,accent.pitch(),weight);
        part.yRot=addAngle(part.yRot,accent.yaw(),weight);
        part.zRot=addAngle(part.zRot,accent.roll(),weight);
    }
    private static float addAngle(float normal,double degrees,double weight){
        if(!Float.isFinite(normal)||!Double.isFinite(degrees)||!Double.isFinite(weight))return normal;
        return (float)(normal+Math.toRadians(degrees)*Math.max(0,Math.min(1,weight)));
    }

    private static float blendAngle(float normal,double target,double weight){
        if(!Float.isFinite(normal)||!Double.isFinite(target)||!Double.isFinite(weight))return normal;
        double delta=target-normal;
        // Shortest-arc interpolation prevents a 360-degree arm flip at a wrap boundary.
        return (float)(normal+Math.atan2(Math.sin(delta),Math.cos(delta))*Math.max(0,Math.min(1,weight)));
    }
}

