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

import static dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReveriePoseTimeline.Frame;

/** Cosmetic-only native model arm animation keyed to real server CrossReverieCue packets.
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
        final String page=cue.page().id();
        if(!CrossReveriePoseTimeline.supports(page))return;
        if(!validPhase(cue.phase()))return;
        long now=level.getGameTime();
        prune(level,now);
        var entity=level.getEntity(cue.caster());
        if(!(entity instanceof Player player)||!player.isAlive())return;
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
            if(current!=null&&!matching)return;
            Frame start=matching?current.frame(now):null;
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

    /** Run only from the end of the native setupAnim pass, at most once per model pass.
     * Interpolate from the model's already-computed pose; legs/body/head remain native.
     * Existing Shadow blade flourish takes precedence if both cues ever overlap.
     */
    public static boolean applyModel(HumanoidModel<?> model, LivingEntity entity){
        if(!(entity instanceof Player p))return false;
        Frame frame=frameFor(p,Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        if(frame==null)return false;
        if(ShadowChargePose.applyModel(model,entity))return false;

        var physical=frame.pose().forRightDominant(p.getMainArm()==HumanoidArm.RIGHT);
        applyArm(model.rightArm,physical.dominant(),frame.weight());
        applyArm(model.leftArm,physical.support(),frame.weight());
        if(model instanceof PlayerModel<?> playerModel){
            playerModel.rightSleeve.copyFrom(model.rightArm);
            playerModel.leftSleeve.copyFrom(model.leftArm);
        }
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

    private static float blendAngle(float normal,double target,double weight){
        if(!Float.isFinite(normal)||!Double.isFinite(target)||!Double.isFinite(weight))return normal;
        double delta=target-normal;
        // Shortest-arc interpolation prevents a 360-degree arm flip at a wrap boundary.
        return (float)(normal+Math.atan2(Math.sin(delta),Math.cos(delta))*Math.max(0,Math.min(1,weight)));
    }
}
