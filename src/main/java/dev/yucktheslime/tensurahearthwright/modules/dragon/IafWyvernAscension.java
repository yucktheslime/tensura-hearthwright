package dev.yucktheslime.tensurahearthwright.modules.dragon;

import dev.yucktheslime.tensurahearthwright.config.DragonHumanizationConfig;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationRules.*;
import dev.yucktheslime.tensurahearthwright.modules.boss.ElementalAffinity;
import dev.yucktheslime.tensurahearthwright.network.SyncWyvernAscensionPayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import java.util.UUID;

/** Exactly three registry IDs, no native age/race/type/owner/name mutation. */
public final class IafWyvernAscension {
    private IafWyvernAscension(){}
    private static final long ASCENSION_SALT=0x2BF910AD5C074DF1L;
    public static boolean isIafWyvern(LivingEntity e){return DragonState.species(e)!=null && IafSoftAccess.installed();}
    public static boolean permanentlyAscended(LivingEntity e){return isIafWyvern(e)&&DragonState.ascension(e)==Ascension.ASCENDED;}
    public static boolean hasTrueDragonAbilities(LivingEntity e){
        var p=DragonHumanizationConfig.policy();
        return p.iafEnabled() && p.abilityEnabled() && permanentlyAscended(e);
    }
    public static ElementalAffinity affinity(LivingEntity e) {
        var s=DragonState.species(e);
        return s==null?ElementalAffinity.ELEMENTAL:ElementalAffinity.fromId(s.affinity);
    }
    /** Authoritative client visual snapshot; never used for server decisions. */
    public record Visual(boolean rename,boolean ascended,float renderSize,boolean humanoid) {}
    public static Visual visual(LivingEntity e){
        if(e.level().isClientSide){
            var c=DragonState.visual(e);
            return new Visual(c.getBoolean("rename"),c.getBoolean("ascended"),c.getFloat("renderSize"),c.getBoolean("humanoid"));
        }
        var p=DragonHumanizationConfig.policy();
        boolean on=p.iafEnabled()&&isIafWyvern(e);
        boolean asc=on&&permanentlyAscended(e);
        var d=DragonState.read(e);
        return new Visual(on&&p.renameEnabled(),asc,asc?validSize(d.getFloat("permanentSize")):0,
            on&&d.getBoolean("humanoidProjection"));
    }
    private static float validSize(float s){return Float.isFinite(s)&&s>=31&&s<=45?s:37.5f;}
    public static Component displayName(LivingEntity e,Component original){
        if(!isIafWyvern(e))return original;
        Visual v=visual(e);if(!v.rename())return original;
        String title=v.ascended()?"True Dragon":DragonState.species(e).wyvernTitle;
        return e.hasCustomName()?original.copy().append(Component.literal(" ("+title+")")):Component.literal(title);
    }
    public static float adjustRenderSize(LivingEntity e,float original){
        if(!isIafWyvern(e)) return original;
        var v=visual(e);
        return v.ascended()&&!v.humanoid()?DragonHumanizationRules.ascendedRenderSize(original,v.renderSize()):original;
    }
    public static float adjustBodyScale(LivingEntity e,float original){
        if(!isIafWyvern(e))return original;
        var v=visual(e);
        return v.ascended()&&!v.humanoid()?DragonHumanizationRules.ascendedBodyScale(original,v.renderSize()):original;
    }
    public static void acceptVisual(LivingEntity e,Visual v){
        if(!e.level().isClientSide||!isIafWyvern(e))return;
        CompoundTag d=new CompoundTag();d.putBoolean("rename",v.rename());d.putBoolean("ascended",v.ascended());
        d.putFloat("renderSize",v.ascended()?validSize(v.renderSize()):0);d.putBoolean("humanoid",v.humanoid());
        e.getPersistentData().put(DragonState.CLIENT,d);
        e.refreshDimensions();
    }

    /** One persisted selection only. An already permanent dragon is never demoted, even if age is edited. */
    public static void observeStageFive(LivingEntity e){
        var p=DragonHumanizationConfig.policy();
        if(e==null||!(e.level() instanceof ServerLevel)||!p.iafEnabled()||!p.ascensionEnabled()||!isIafWyvern(e)
            ||!IafSoftAccess.aliveDragon(e))return;
        var previous=DragonState.ascension(e);
        var next=DragonHumanizationRules.evaluateRoll(previous,true,IafSoftAccess.stage(e),
            DragonHumanizationRules.roll(e.getUUID(),ASCENSION_SALT),p.chance());
        if(next!=previous){var d=DragonState.read(e);d.putString("ascension",next.name());DragonState.write(e,d);}
    }
    private static boolean roomToGrow(LivingEntity e,float target){
        if(e.isVehicle()||e.isPassenger()||!e.onGround())return false;
        // Native CE body dimensions scale .35 * actual render size; exact entity base dimensions from registry.
        double factor=target*0.35;
        double half=e.getType().getDimensions().width()*factor/2.0;
        double h=e.getType().getDimensions().height()*factor;
        // Room for the body itself. Wings and tail may reach over a hill or a tree, or it would only ever work on flat ground.
        half*=0.4;
        AABB space=new AABB(e.getX()-half,e.getY()+Math.min(2.5,h*0.3),e.getZ()-half,e.getX()+half,e.getY()+h*0.8,e.getZ()+half);
        return e.level().noCollision(e,space);
    }
    public static boolean tryCommitAscension(LivingEntity e){
        var p=DragonHumanizationConfig.policy();
        if(e==null||!(e.level() instanceof ServerLevel)||!p.iafEnabled()||!p.ascensionEnabled()||!isIafWyvern(e)
            ||!IafSoftAccess.aliveDragon(e)||DragonState.ascension(e)!=Ascension.CHOSEN||IafSoftAccess.stage(e)<5)return false;
        // Never claim a large dragon if the optional geometry hooks could not apply.
        if(!(e instanceof WyvernGeometryAccess access)||!access.hearthwright$geometryReady())return false;
        if(DragonThrones.takenBy((ServerLevel)e.level(),DragonState.species(e).affinity,e.getUUID())!=null)return false; // waits its turn
        float size=(float)p.renderSize();
        if(!roomToGrow(e,size))return false;
        CompoundTag d=DragonState.read(e);
        d.putString("ascension",Ascension.ASCENDED.name());d.putFloat("permanentSize",size);
        DragonState.write(e,d);
        e.refreshDimensions();
        float tested=IafSoftAccess.renderSize(e);
        if(!Float.isFinite(tested)||tested<size-0.01f){
            d.putString("ascension",Ascension.CHOSEN.name());d.remove("permanentSize");DragonState.write(e,d);e.refreshDimensions();return false;
        }
        // No race API, setAgeInDays, entity replacement, or setCustomName is used.
        DragonHumanizationService.ensureAptitude(e);
        applyBuffs(e,true);
        DragonHumanizationService.recordAscensionForSocialGate(e);
        DragonThrones.claim((ServerLevel)e.level(),DragonState.species(e).affinity,e);
        SyncWyvernAscensionPayload.broadcast(e);
        return true;
    }
    /** Only for the operator command: grows it to stage 5 and skips the 1 in 100. Null when it worked, otherwise what is in the way. */
    public static String ascendForTesting(LivingEntity e){
        if(!(e.level() instanceof ServerLevel level)||!isIafWyvern(e)||!IafSoftAccess.aliveDragon(e))return "That isn't a living Ice and Fire dragon.";
        if(IafSoftAccess.stage(e)<5){
            try{e.getClass().getMethod("setAgeInDays",int.class).invoke(e,125);}
            catch(ReflectiveOperationException|RuntimeException x){return "It could not be grown to stage 5: "+x;}
            e.refreshDimensions();
        }
        if(IafSoftAccess.stage(e)<5)return "It is still stage "+IafSoftAccess.stage(e)+". It has to be 5.";
        var seat=DragonThrones.takenBy(level,DragonState.species(e).affinity,e.getUUID());
        if(seat!=null)return "There already is a True Dragon of that kind: "+seat.name()+". Use /hearthwright dragon thrones clear "+DragonState.species(e).affinity;
        var d=DragonState.read(e);d.putString("ascension",Ascension.CHOSEN.name());DragonState.write(e,d);
        if(tryCommitAscension(e))return null;
        if(!(e instanceof WyvernGeometryAccess access)||!access.hearthwright$geometryReady())return "This Ice and Fire version doesn't let us change its size. Try again in a few seconds.";
        return e.onGround()?"There isn't enough open space around it.":"It has to stand on the ground.";
    }
    private static void modifier(LivingEntity e, Holder<Attribute> attribute,String key,double amount,boolean enabled) {
        var instance=e.getAttribute(attribute);if(instance==null)return;
        var id=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","iaf_ascension_"+key);
        var old=instance.getModifier(id);
        if(!enabled||amount==0){if(old!=null)instance.removeModifier(id);return;}
        if(old!=null&&Math.abs(old.amount()-amount)<1e-8)return;
        if(old!=null)instance.removeModifier(id);
        instance.addPermanentModifier(new AttributeModifier(id,amount,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    public static void applyBuffs(LivingEntity e,boolean first){
        if(!isIafWyvern(e)||e.level().isClientSide)return;
        var p=DragonHumanizationConfig.policy();
        boolean active=p.iafEnabled()&&p.statBuffs()&&permanentlyAscended(e);
        float oldMax=e.getMaxHealth(),oldHealth=e.getHealth();
        modifier(e,Attributes.MAX_HEALTH,"health",p.healthBonus(),active);
        modifier(e,Attributes.ATTACK_DAMAGE,"attack",p.attackBonus(),active);
        modifier(e,Attributes.ARMOR,"armor",p.armorBonus(),active);
        // First-time growth preserves health fraction. Reload/config toggles never refill the dragon.
        if(first&&oldMax>0)e.setHealth(Math.min(e.getMaxHealth(),e.getMaxHealth()*oldHealth/oldMax));
        else if(e.getHealth()>e.getMaxHealth())e.setHealth(e.getMaxHealth());
    }
    public static UUID realOwner(LivingEntity e){
        return e instanceof TamableAnimal tame && tame.isTame()?tame.getOwnerUUID():null;
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof LivingEntity e)||!(e.level() instanceof ServerLevel)||!isIafWyvern(e))return;
        if(e.tickCount%20==0 && IafSoftAccess.aliveDragon(e)){
            observeStageFive(e);tryCommitAscension(e);applyBuffs(e,false);
            if(permanentlyAscended(e)) DragonHumanizationService.syncSocialBond(e);
        }
        // Sync after spawn/late tracking/reloads and changed config; no gameplay evidence is sent.
        if(e.tickCount%100==0)SyncWyvernAscensionPayload.broadcast(e);
    }
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event){
        if(event.getEntity() instanceof ServerPlayer p&&event.getTarget() instanceof LivingEntity e&&isIafWyvern(e))
            SyncWyvernAscensionPayload.send(p,e);
    }
}
