package dev.yucktheslime.tensurahearthwright.modules.dragon;

import dev.yucktheslime.tensurahearthwright.config.DragonHumanizationConfig;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonIdentityData;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonFormAdapter;
import dev.yucktheslime.tensurahearthwright.modules.boss.PactPath;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationRules.*;
import dev.yucktheslime.tensurahearthwright.modules.social.HumanoidSocialGate;
import dev.yucktheslime.tensurahearthwright.network.SyncWyvernAscensionPayload;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import java.util.UUID;

/** All progression on same entity. Server-side trusted call points only. */
public final class DragonHumanizationService {
    private DragonHumanizationService(){}
    private static final long APTITUDE_SALT=0x5F205CF796AC1E13L;
    public enum RitualResult { SUCCESS, DISABLED, INVALID_DRAGON, NOT_OWNER_OR_TRUSTED, NO_CONSENT, NO_CORRIDOR,
        NO_EMPTY_VESSEL, ALREADY_BOUND, NOT_ASCENDED, GEOMETRY_PENDING }
    /** Real IAF humanoid renderer/hitbox/AI adapter must explicitly install this projection bridge.
     * A smaller dragon is NOT a humanoid; a missing adapter never claims transformation. */
    public interface HumanoidProjection {
        boolean supports(LivingEntity actor);
        /** Apply model/physics/control change in-place, no replace/spawn; false must be side-effect free. */
        boolean apply(LivingEntity actor,boolean humanoid);
    }
    private static volatile HumanoidProjection projection;
    public static void installIafProjection(HumanoidProjection p){projection=p;}
    private static boolean server(LivingEntity e){return e!=null&&e.isAlive()&&e.level() instanceof ServerLevel;}
    public static boolean supported(LivingEntity e){return e!=null&&(DragonState.isNativeTrueDragon(e)||IafWyvernAscension.isIafWyvern(e));}
    public static Aptitude ensureAptitude(LivingEntity e){
        if(!server(e)||!supported(e))return null;
        var prior=DragonState.aptitude(e);if(prior!=null)return prior;
        var p=DragonHumanizationConfig.policy();if(!p.aptitudeEnabled())return null;
        // IAF only rolls aptitude once selected at Stage 5 or ascended.
        if(IafWyvernAscension.isIafWyvern(e)&&DragonState.ascension(e)!=Ascension.CHOSEN
                &&!IafWyvernAscension.permanentlyAscended(e))return null;
        var a=DragonHumanizationRules.aptitude(DragonHumanizationRules.roll(e.getUUID(),APTITUDE_SALT),p.selfWeight(),p.vesselWeight());
        var d=DragonState.read(e);d.putString("aptitude",a.name());DragonState.write(e,d);return a;
    }
    private static DragonIdentityData identity(LivingEntity e){
        return e.hasData(ModAttachments.DRAGON_IDENTITY.get())?e.getData(ModAttachments.DRAGON_IDENTITY.get()):DragonIdentityData.EMPTY;
    }
    public static UUID owner(LivingEntity e){
        if(IafWyvernAscension.isIafWyvern(e))return IafWyvernAscension.realOwner(e);
        if(!DragonState.isNativeTrueDragon(e))return null;
        var id=identity(e);
        return id.isPresent()&&PactPath.fromId(id.pactPath())!=PactPath.NONE?id.ownerUuidParsed().orElse(null):null;
    }
    private static int trust(LivingEntity e){
        if(DragonState.isNativeTrueDragon(e))return identity(e).trustScore();
        var d=DragonState.read(e);UUID owner=owner(e);
        if(owner==null)return 0;
        if(d.hasUUID("trustOwner")&&owner.equals(d.getUUID("trustOwner"))&&d.contains("trust"))
            return Math.max(0,Math.min(100,d.getInt("trust")));
        return DragonHumanizationConfig.policy().iafInitialTrust();
    }
    public static void recordIafTrust(LivingEntity e,int trust){
        if(!server(e)||!IafWyvernAscension.isIafWyvern(e)||owner(e)==null)return;
        var d=DragonState.read(e);d.putUUID("trustOwner",owner(e));d.putInt("trust",Math.max(0,Math.min(100,trust)));DragonState.write(e,d);
    }
    private static boolean trusted(LivingEntity e){return owner(e)!=null&&trust(e)>=DragonHumanizationConfig.policy().minimumTrust();}
    private static boolean actorValid(LivingEntity e,ServerPlayer actor){
        return server(e)&&actor!=null&&actor.isAlive()&&e.level()==actor.level()
            &&actor.getUUID().equals(owner(e))&&trusted(e)
            &&e.distanceToSqr(actor)<=Math.pow(DragonHumanizationConfig.policy().ritualRange(),2);
    }
    static boolean canPerformRitual(LivingEntity e,ServerPlayer actor){return supported(e)&&actorValid(e,actor);}
    /** Runs before the dragon's own right-click (mounting, pact), which would otherwise swallow the vessel. */
    @net.neoforged.bus.api.SubscribeEvent public static void useVessel(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event){
        if(!event.getItemStack().is(DragonHumanizationItems.EMPTY_SOUL_VESSEL.get()))return;
        var target=event.getTarget() instanceof net.neoforged.neoforge.entity.PartEntity<?> part?part.getParent():event.getTarget();
        if(!(target instanceof LivingEntity dragon)||!supported(dragon))return;
        event.setCanceled(true);event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        if(event.getEntity() instanceof ServerPlayer actor&&!actor.getCooldowns().isOnCooldown(event.getItemStack().getItem())){
            actor.getCooldowns().addCooldown(event.getItemStack().getItem(),20);
            MagiculePourRitual.use(dragon,actor,event.getHand());
        }
    }
    private static boolean ownerMatches(LivingEntity e,String key){
        var d=DragonState.read(e);UUID o=owner(e);return o!=null&&d.hasUUID(key)&&o.equals(d.getUUID(key));
    }
    public static boolean hasSoulCorridor(LivingEntity e){return ownerMatches(e,"corridorOwner");}
    public static boolean hasBoundVessel(LivingEntity e){return ownerMatches(e,"vesselOwner");}
    private static boolean ritualEligible(LivingEntity e){
        if(DragonState.isNativeTrueDragon(e))return true;
        if(!IafWyvernAscension.isIafWyvern(e)||!DragonHumanizationConfig.policy().iafEnabled())return false;
        if(IafWyvernAscension.permanentlyAscended(e))return true;
        return IafSoftAccess.stage(e)>=5&&DragonState.ascension(e)==Ascension.CHOSEN;
    }
    /** Consent is supplied only by the existing server-side pact/ritual UI, never a client boolean. */
    public static RitualResult establishSoulCorridor(LivingEntity e,ServerPlayer actor,boolean verifiedDragonConsent){
        var p=DragonHumanizationConfig.policy();
        if(!p.aptitudeEnabled()||!p.corridorEnabled())return RitualResult.DISABLED;
        if(!supported(e)||!server(e))return RitualResult.INVALID_DRAGON;
        if(!ritualEligible(e))return RitualResult.NOT_ASCENDED;
        if(!actorValid(e,actor))return RitualResult.NOT_OWNER_OR_TRUSTED;
        if(!verifiedDragonConsent)return RitualResult.NO_CONSENT;
        if(ensureAptitude(e)==null)return RitualResult.DISABLED;
        var d=DragonState.read(e);d.putUUID("corridorOwner",actor.getUUID());DragonState.write(e,d);
        return RitualResult.SUCCESS;
    }
    /** Empty vessel in the owner's actual hand is consumed once on success. No occupied body or fake name accepted. */
    public static RitualResult bindEmptyVessel(LivingEntity e,ServerPlayer actor,InteractionHand hand){
        var p=DragonHumanizationConfig.policy();
        if(!p.aptitudeEnabled()||!p.corridorEnabled()||!p.vesselEnabled())return RitualResult.DISABLED;
        if(!supported(e)||!server(e))return RitualResult.INVALID_DRAGON;
        if(!ritualEligible(e))return RitualResult.NOT_ASCENDED;
        if(!actorValid(e,actor))return RitualResult.NOT_OWNER_OR_TRUSTED;
        if(!hasSoulCorridor(e))return RitualResult.NO_CORRIDOR;
        if(hasBoundVessel(e))return RitualResult.ALREADY_BOUND;
        if(hand==null)return RitualResult.NO_EMPTY_VESSEL;
        var stack=actor.getItemInHand(hand);
        if(stack.isEmpty()||!stack.is(DragonHumanizationItems.EMPTY_SOUL_VESSEL.get()))return RitualResult.NO_EMPTY_VESSEL;
        if(IafWyvernAscension.isIafWyvern(e)&&!IafWyvernAscension.permanentlyAscended(e)){
            // Only a pre-selected Stage 5 winner may be triggered. No chance bypass, not even a ritual.
            if(!p.ritualCanTriggerChosenAscension()||!IafWyvernAscension.tryCommitAscension(e))return RitualResult.GEOMETRY_PENDING;
        }
        var d=DragonState.read(e);
        d.putUUID("vesselOwner",actor.getUUID());
        if(p.ritualStabilizes()&&IafWyvernAscension.permanentlyAscended(e))d.putBoolean("ritualStabilized",true);
        stack.shrink(1);DragonState.write(e,d);
        return RitualResult.SUCCESS;
    }
    public static boolean mayEnterHumanoid(LivingEntity e){
        if(!server(e)||!supported(e))return false;
        var p=DragonHumanizationConfig.policy();
        if(!p.aptitudeEnabled())return DragonState.isNativeTrueDragon(e); // native legacy pass-through only
        boolean ascended=DragonState.isNativeTrueDragon(e)||(p.iafEnabled()&&IafWyvernAscension.permanentlyAscended(e));
        if(IafWyvernAscension.isIafWyvern(e)&&!hasIafProjection(e))return false;
        return DragonHumanizationRules.mayHumanize(ensureAptitude(e),trusted(e)||owner(e)==null,ascended,hasSoulCorridor(e),hasBoundVessel(e),
            p.selfShaperEnabled(),p.corridorEnabled()&&p.vesselEnabled());
    }
    static boolean hasIafProjection(LivingEntity e){
        var p=projection;return p!=null&&p.supports(e);
    }
    /** Actor-facing safe request. Direct native adapters also receive the canEnter guard via supplied patch. */
    public static DragonFormAdapter.TransitionResult requestForm(LivingEntity e,ServerPlayer actor,boolean humanoid){
        if(!supported(e)||!actorValid(e,actor))return rejected("Owner/trust/range validation failed");
        if(humanoid&&!mayEnterHumanoid(e))return rejected("Humanization prerequisites or actual projection unavailable");
        if(IafWyvernAscension.isIafWyvern(e)&&!hasIafProjection(e))return rejected("IAF humanoid adapter unavailable");
        if(!identity(e).isPresent()){
            if(DragonState.isNativeTrueDragon(e))return rejected("Native dragon identity not initialized");
            var affinity=IafWyvernAscension.affinity(e);
            // This attachment is a visual/ability identity projection only. Native owner, race and inventory stay authoritative.
            var data=DragonIdentityData.createFresh(e.getUUID(),affinity.id(),affinity);
            e.setData(ModAttachments.DRAGON_IDENTITY.get(),data);
        }
        return DragonFormAdapter.transitionEntity((ServerLevel)e.level(),e,humanoid);
    }
    /** For testing: this one shapes itself, without a vessel. */
    public static void letShapeItself(LivingEntity e){
        if(!server(e)||!supported(e)||ensureAptitude(e)==null)return;
        var d=DragonState.read(e);d.putString("aptitude",Aptitude.SELF_SHAPER.name());DragonState.write(e,d);
    }
    /** The dragon's own decision, not a player's. A wild one that shapes itself needs nobody; an owned one still needs trust and what else applies. */
    public static boolean changeByItself(LivingEntity e,boolean humanoid){
        if(!server(e)||!supported(e)||e.isVehicle()||e.isPassenger()||humanoid&&!mayEnterHumanoid(e))return false;
        if(e instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity d){d.ensureIdentityAttachment();return d.triggerFormShift(humanoid).success();}
        if(!hasIafProjection(e))return false;
        if(!identity(e).isPresent()){
            var a=IafWyvernAscension.affinity(e);
            e.setData(ModAttachments.DRAGON_IDENTITY.get(),DragonIdentityData.createFresh(e.getUUID(),a.id(),a));
        }
        return DragonFormAdapter.transitionEntity((ServerLevel)e.level(),e,humanoid).success();
    }
    private static DragonFormAdapter.TransitionResult rejected(String reason){
        return new DragonFormAdapter.TransitionResult(false,false,"",DragonIdentityData.EMPTY,reason);
    }
    /** Invoked by the existing adapter BEFORE committing a canonical form. */
    public static boolean applyProjection(LivingEntity e,boolean humanoid){
        if(!server(e)||!supported(e))return false;
        if(humanoid&&!mayEnterHumanoid(e))return false;
        if(IafWyvernAscension.isIafWyvern(e)){
            var p=projection;return p!=null&&p.supports(e)&&p.apply(e,humanoid);
        }
        // v0.4.2 native setter is public; reflection avoids loading the GeckoLib-linked entity class.
        try{e.getClass().getMethod("setHumanoidForm",boolean.class).invoke(e,humanoid);return true;}
        catch(ReflectiveOperationException|LinkageError ex){return false;}
    }
    /** Invoked AFTER real form commit; never promotes a beast merely from selecting a new render skin. */
    public static void afterFormCommit(LivingEntity e,boolean humanoid){
        if(!server(e)||!supported(e))return;
        if(IafWyvernAscension.isIafWyvern(e)){
            var d=DragonState.read(e);d.putBoolean("humanoidProjection",humanoid);DragonState.write(e,d);
            HumanoidSocialGate.recordForm(e,humanoid);e.refreshDimensions();SyncWyvernAscensionPayload.broadcast(e);
        }else HumanoidSocialGate.recordForm(e,humanoid);
    }
    public static void syncSocialBond(LivingEntity e){
        if(server(e)&&IafWyvernAscension.permanentlyAscended(e))HumanoidSocialGate.recordSubordination(e,owner(e)!=null);
    }
    public static void recordAscensionForSocialGate(LivingEntity e){
        HumanoidSocialGate.markMonsterOrigin(e);
        HumanoidSocialGate.recordSubordination(e,owner(e)!=null);
        HumanoidSocialGate.recordEvolution(e,true,false);
        // No magical name is inferred; canonical Tensura naming callback remains required.
    }
    @net.neoforged.bus.api.SubscribeEvent public static void nativeTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event){
        if(event.getEntity() instanceof LivingEntity e&&server(e)&&DragonState.isNativeTrueDragon(e)&&e.tickCount%20==0)ensureAptitude(e);
    }
}
