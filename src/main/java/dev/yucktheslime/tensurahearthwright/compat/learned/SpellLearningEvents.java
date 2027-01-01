package dev.yucktheslime.tensurahearthwright.compat.learned;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.IronsSpellsBridge;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.combat.McaIronsSpellsGoal;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService;
import dev.yucktheslime.tensurahearthwright.modules.social.HumanoidSocialGate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.Map;
import java.util.WeakHashMap;

/** Server-owned learning. No fake player, no replacement, no interaction interception. */
public final class SpellLearningEvents {
    private SpellLearningEvents() {}
    private static boolean registered;
    private static Method getEventPlayer, getEventSpell, getEventLevel, getEventSource, getDamageSource;
    private static Method getPrePlayer, getPreSpell, getPreSource;
    // At most one actual accepted cast start per live player; weak keys avoid retaining logged-out players.
    private static final Map<ServerPlayer,SpellLessonPolicy.CastAttempt> PENDING = new WeakHashMap<>();
    private static final String SOCIAL_READY = "nativeSocialReady";
    public static void registerOptionalHooks() {
        if(registered)return;registered=true;
        NeoForge.EVENT_BUS.register(SpellLearningEvents.class);
        if(!ModCompat.isIronsSpellbooksLoaded())return;
        try {
            Class<?> raw=Class.forName("io.redspace.ironsspellbooks.api.events.SpellOnCastEvent",false,SpellLearningEvents.class.getClassLoader());
            if(!Event.class.isAssignableFrom(raw))return;
            getEventPlayer=raw.getMethod("getEntity");getEventSpell=raw.getMethod("getSpellId");
            getEventLevel=raw.getMethod("getSpellLevel");getEventSource=raw.getMethod("getCastSource");
            Class<?> pre=Class.forName("io.redspace.ironsspellbooks.api.events.SpellPreCastEvent",false,SpellLearningEvents.class.getClassLoader());
            if(!Event.class.isAssignableFrom(pre))return;
            getPrePlayer=pre.getMethod("getEntity");getPreSpell=pre.getMethod("getSpellId");getPreSource=pre.getMethod("getCastSource");
            @SuppressWarnings("unchecked") Class<Event> pcl=(Class<Event>)pre;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,pcl,SpellLearningEvents::beginPlayerLesson);
            @SuppressWarnings("unchecked") Class<Event> cl=(Class<Event>)raw;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,cl,SpellLearningEvents::witnessCast);
        }catch(Throwable t){TensuraHearthwrightMod.LOGGER.warn("[SpellLearning] Native Iron cast events unavailable; cast observation disabled: {}",t.toString());}
        try {
            Class<?> damage=Class.forName("io.redspace.ironsspellbooks.api.events.SpellDamageEvent",false,SpellLearningEvents.class.getClassLoader());
            getDamageSource=damage.getMethod("getSpellDamageSource");
            @SuppressWarnings("unchecked") Class<Event> dc=(Class<Event>)damage;
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,dc,SpellLearningEvents::protectSpellVictim);
        }catch(Throwable t){TensuraHearthwrightMod.LOGGER.warn("[SpellLearning] Native Iron damage protection hook unavailable: {}",t.toString());}
    }
    static boolean enabled(){
        try{return ModCompat.isIronsSpellbooksLoaded()&&SpellLearningConfig.get(SpellLearningConfig.ENABLED);}
        catch(RuntimeException e){return false;}
    }
    private static boolean validActor(LivingEntity actor) {
        return actor!=null && actor.isAlive() && !(actor instanceof Player) && !actor.level().isClientSide;
    }

    /** True MCA plus a native entity for which the actual social adapter has explicitly been installed.
     * This never pretends a native Tensura actor is a Java MCA villager instance. */
    public static boolean isRecognizedSocialStudent(LivingEntity actor) {
        return validActor(actor) && (McaBridge.isMcaVillager(actor)
            || actor instanceof Mob && actor.getPersistentData().getCompound(SpellLearningLedger.KEY).getBoolean(SOCIAL_READY));
    }
    public static boolean isEligibleSocialStudent(LivingEntity actor) {
        if(!isRecognizedSocialStudent(actor)||actor.isBaby()||!HumanoidSocialGate.canUseHumanoidSocial(actor))return false;
        if(McaBridge.isMcaVillager(actor))return McaBridge.isMcaVillagerAdult(actor);
        // A real promotion is both adapter-ready and still backed by the actual magical naming identity.
        return activeNativeNamer(actor)!=null;
    }
    static boolean adultMca(LivingEntity actor) {return isEligibleSocialStudent(actor);}

    private record NativeName(String name,UUID owner) {}
    private static NativeName nativeNameOf(LivingEntity actor) {
        if(!validActor(actor)||!ModCompat.isTensuraLoaded())return null;
        try {
            Class<?> storages=Class.forName("io.github.manasmods.tensura.storage.TensuraStorages");
            Class<?> existence=Class.forName("io.github.manasmods.tensura.storage.ep.IExistence");
            Object state=storages.getMethod("getExistenceFrom",LivingEntity.class).invoke(null,actor);
            if(state==null)return null;
            Object name=existence.getMethod("getName").invoke(state);
            Object owner=existence.getMethod("getPermanentOwner").invoke(state);
            if(!(name instanceof String s)||s.isBlank()||!(owner instanceof UUID u))return null;
            return new NativeName(s,u);
        }catch(Throwable unavailable){return null;}
    }

    /**
     * Trusted server callback, AFTER successful Tensura magical naming committed native name and permanent owner.
     * Can be called before growing up/promoting; no MCA or Iron dependency. Never calls setName or charges magicules.
     * A canceled event, name tag, arbitrary owner or mismatched expected name cannot write this ledger.
     */
    public static boolean recordMagicalNamer(LivingEntity actor,String canonicalName,UUID actualNamer) {
        NativeName nativeName=nativeNameOf(actor);
        if(nativeName==null||!SpellLessonPolicy.matchesCommittedName(canonicalName,actualNamer,nativeName.name(),nativeName.owner()))return false;
        CompoundTag root=actor.getPersistentData().getCompound(SpellLearningLedger.KEY);
        // Keep learned spells and prior metadata intact; incomplete observations from another teacher cannot carry over.
        if(root.hasUUID("namer")&&!actualNamer.equals(root.getUUID("namer"))) root.remove("study");
        root.putUUID("namer",actualNamer);
        root.putString("nativeName",canonicalName);
        actor.getPersistentData().put(SpellLearningLedger.KEY,root);
        return true;
    }

    /** Trusted social integration callback. Call true only AFTER the adult native actor's actual MCA-style
     * social adapter is operational; call false whenever that adapter or adult eligibility is removed.
     * An unbound actor cannot be marked ready. The entity and all its native data stay unchanged. */
    public static boolean recordNativeSocialReady(LivingEntity actor,boolean ready) {
        if(!validActor(actor)||!(actor instanceof Mob)||McaBridge.isMcaVillager(actor)||DragonHumanizationService.supported(actor))return false;
        if(ready&&(actor.isBaby()||activeNativeNamer(actor)==null||!HumanoidSocialGate.canUseHumanoidSocial(actor)))return false;
        CompoundTag root=actor.getPersistentData().getCompound(SpellLearningLedger.KEY);
        if(ready)root.putBoolean(SOCIAL_READY,true);else root.remove(SOCIAL_READY);
        actor.getPersistentData().put(SpellLearningLedger.KEY,root);
        return true;
    }

    /** Historical confirmed magical namer (also available before adulthood or after bond revocation). */
    public static UUID rememberedNamerOf(LivingEntity actor) {
        if(!validActor(actor))return null;
        CompoundTag root=actor.getPersistentData().getCompound(SpellLearningLedger.KEY);
        return root.hasUUID("namer")?root.getUUID("namer"):null;
    }
    private static UUID activeNativeNamer(LivingEntity actor) {
        UUID remembered=rememberedNamerOf(actor);
        NativeName name=nativeNameOf(actor);
        if(remembered==null||name==null)return null;
        CompoundTag root=actor.getPersistentData().getCompound(SpellLearningLedger.KEY);
        return SpellLessonPolicy.matchesCommittedName(root.getString("nativeName"),remembered,name.name(),name.owner())
            ?remembered:null;
    }
    /** No lazy owner promotion: a legacy recorded namer is accepted only if it still matches live native state. */
    static UUID teacherOf(LivingEntity actor) {
        if(!validActor(actor))return null;
        try{
            if(DragonHumanizationService.supported(actor))return DragonHumanizationService.owner(actor);
            return adultMca(actor)?activeNativeNamer(actor):null;
        }catch(Throwable unavailable){return null;}
    }
    /** Active player who magically named an eligible social student; null for unverified or revoked identity. */
    public static UUID namerOf(LivingEntity actor){return adultMca(actor)?teacherOf(actor):null;}
    public static boolean isProtected(LivingEntity caster,LivingEntity target){
        if(caster==null||target==null||caster==target||caster.isAlliedTo(target)||target.isAlliedTo(caster))return true;
        UUID owner=teacherOf(caster), other=teacherOf(target);
        if(owner!=null&&(owner.equals(target.getUUID())||owner.equals(other)))return true;
        if(owner!=null&&caster.level() instanceof net.minecraft.server.level.ServerLevel sl
            && sl.getEntity(owner) instanceof LivingEntity master
            && (master.isAlliedTo(target)||target.isAlliedTo(master)))return true;
        return false;
    }
    private static void beginPlayerLesson(Event event) {
        if(!enabled())return;
        try{
            if(!(getPrePlayer.invoke(event) instanceof ServerPlayer player)||!player.isAlive()||player.isSpectator())return;
            PENDING.remove(player);
            String source=String.valueOf(getPreSource.invoke(event));
            Object raw=getPreSpell.invoke(event);
            if(!(raw instanceof String id)||!SpellLessonPolicy.acceptedPlayerSource(source)||!IronsSpellsBridge.isExactEnabled(id))return;
            PENDING.put(player,new SpellLessonPolicy.CastAttempt(id,source,player.level(),player.level().getGameTime()));
        }catch(Throwable ignored){}
    }
    /** Iron 3.16.5 fires OnCast in its real castSpell path just before onCast, not on key press.
     * Pair with exactly one accepted SpellPreCastEvent so a continuous cast's pulses cannot count as separate lessons.
     * The public API exposes dispatch, not a post-onCast acknowledgement. */
    private static void witnessCast(Event event){
        if(!enabled())return;
        try{
            if(!(getEventPlayer.invoke(event) instanceof ServerPlayer player)||!player.isAlive()||player.isSpectator())return;
            String kind=String.valueOf(getEventSource.invoke(event));
            Object raw=getEventSpell.invoke(event);
            if(!(raw instanceof String id)||!IronsSpellsBridge.isExactEnabled(id))return;
            int lv=((Number)getEventLevel.invoke(event)).intValue();
            long now=player.level().getGameTime();
            var attempt=PENDING.remove(player);
            if(attempt==null||!attempt.matches(id,kind,player.level(),now))return;
            // Loaded local candidates only, bounded adult students, genuine master UUID.
            player.level().getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(12d),
                mob->mob.isAlive()&&mob.distanceToSqr(player)<=144d
                    &&(adultMca(mob)&&SuperPatchConfig.IRONS_SPELLS_MCA_BRIDGE_ENABLED.get()&&SpellLearningConfig.enabled(SpellLearningConfig.NPC_TEACHING)
                     ||DragonHumanizationService.supported(mob)&&SpellLearningConfig.enabled(SpellLearningConfig.DRAGON_TEACHING)))
                .stream().filter(mob->player.getUUID().equals(teacherOf(mob))&&mob.hasLineOfSight(player))
                .sorted(java.util.Comparator.comparingDouble(mob->mob.distanceToSqr(player))).limit(12)
                
                .forEach(mob->{
                    int before=SpellLearningLedger.studied(mob,player.getUUID(),id);
                    boolean learned=SpellLearningLedger.witness(mob,player.getUUID(),id,lv,now);
                    SpellTeachingTalk.afterLesson(mob,player,id,before,learned);
                });
            SpellTeachingTalk.refusals(player,id);
        }catch(Throwable t){TensuraHearthwrightMod.LOGGER.debug("[SpellLearning] Witness rejected: {}",t.toString());}
    }
    /** The strict native bridge confirms successful NPC cast discharge. Named students may
     * witness their actual NPC namer too; no fake player event or arbitrary owner promotion. */
    public static void witnessNpcCast(LivingEntity caster,String id,int level) {
        if(caster==null||caster instanceof net.minecraft.world.entity.player.Player||caster.level().isClientSide||!enabled()
            ||!caster.isAlive()||!IronsSpellsBridge.isExactEnabled(id))return;
        long now=caster.level().getGameTime();
        caster.level().getEntitiesOfClass(Mob.class,caster.getBoundingBox().inflate(12d),
            mob->mob!=caster&&mob.isAlive()&&mob.distanceToSqr(caster)<=144d
                &&adultMca(mob)&&SuperPatchConfig.IRONS_SPELLS_MCA_BRIDGE_ENABLED.get()
                &&SpellLearningConfig.enabled(SpellLearningConfig.NPC_TEACHING))
            .stream().filter(mob->caster.getUUID().equals(teacherOf(mob))&&mob.hasLineOfSight(caster))
            .sorted(java.util.Comparator.comparingDouble(mob->mob.distanceToSqr(caster))).limit(12)
            .forEach(mob->SpellLearningLedger.witness(mob,caster.getUUID(),id,level,now));
    }

    private static void protectSpellVictim(Event event){
        try{
            if(!(event instanceof net.neoforged.neoforge.event.entity.living.LivingEvent living)
                ||living.getEntity().level().isClientSide
                ||!(event instanceof net.neoforged.bus.api.ICancellableEvent cancel))return;
            Object damage=getDamageSource.invoke(event);
            if(!(damage instanceof net.minecraft.world.damagesource.DamageSource source)
                ||!(source.getEntity() instanceof LivingEntity caster)||caster instanceof net.minecraft.world.entity.player.Player
                ||!(isRecognizedSocialStudent(caster)||DragonHumanizationService.supported(caster)))return;
            LivingEntity target=living.getEntity();
            if(isProtected(caster,target)||dev.yucktheslime.tensurahearthwright.compat.KingdomCompatBridge.areAllied(caster,target)
                ||isRecognizedSocialStudent(caster)&&(
                    McaBridge.isRelativeOf(caster,target.getUUID())||dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge.isColonyCitizen(target)))
                cancel.setCanceled(true);
        }catch(Throwable ignored){}
    }
    @SubscribeEvent public static void onJoin(EntityJoinLevelEvent event){
        if(event.getLevel().isClientSide()||!enabled()||!SuperPatchConfig.IRONS_SPELLS_MCA_BRIDGE_ENABLED.get()||!(event.getEntity() instanceof Mob mob)||!isRecognizedSocialStudent(mob))return;
        ensureGoal(mob);
    }
    private static void ensureGoal(Mob mob){
        if(mob.goalSelector.getAvailableGoals().stream().noneMatch(g->g.getGoal() instanceof McaIronsSpellsGoal))
            mob.goalSelector.addGoal(3,new McaIronsSpellsGoal(mob));
    }
    /** Discover a real unclaimed, pickup-ready scroll on the ground; consume exactly one only on learning. */
    @SubscribeEvent public static void onTick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof Mob mob)||mob.level().isClientSide||!mob.isAlive()
            ||Math.floorMod(mob.tickCount+mob.getId(),100)!=0||!enabled()||!SuperPatchConfig.IRONS_SPELLS_MCA_BRIDGE_ENABLED.get()||!adultMca(mob))return;
        ensureGoal(mob);
        if(!SpellLearningConfig.enabled(SpellLearningConfig.NPC_DISCOVERY))return;
        for(ItemEntity item:mob.level().getEntitiesOfClass(ItemEntity.class,mob.getBoundingBox().inflate(1.5),
                i->i.isAlive()&&!i.hasPickUpDelay()&&i.getOwner()==null)){
            ItemStack stack=item.getItem();
            if(stack.isEmpty())continue;
            var found=readScroll(stack);
            if(found==null||!SpellLearningLedger.learn(mob,found.id(),found.level(),"found_scroll",null))continue;
            SpellTeachingTalk.foundScroll(mob,teacherOf(mob),found.id());
            stack.shrink(1);
            if(stack.isEmpty())item.discard();else item.setItem(stack);
            break;
        }
    }
    public static boolean isNativeScroll(ItemStack stack) {
        if(stack==null||stack.isEmpty()||!ModCompat.isIronsSpellbooksLoaded())return false;
        try{return Class.forName("io.redspace.ironsspellbooks.api.item.IScroll").isInstance(stack.getItem());}
        catch(Throwable missing){return false;}
    }

    /** Exact native spellbook identification for a UI query, including compatible add-on books. */
    public static boolean isNativeSpellbook(ItemStack stack) {
        if(stack==null||stack.isEmpty()||!ModCompat.isIronsSpellbooksLoaded())return false;
        try{return Class.forName("io.redspace.ironsspellbooks.api.item.ISpellbook").isInstance(stack.getItem());}
        catch(Throwable missing){return false;}
    }

    public enum TeachingResult { NOT_APPLICABLE, INELIGIBLE, UNNAMED, OTHER_MASTER, UNREADABLE,
        FORBIDDEN, ALREADY_KNOWN, FULL, LEARNED }
    public record ScrollLesson(TeachingResult result,String spellId,int level) {}
    private static ScrollLesson result(TeachingResult r){return new ScrollLesson(r,"",0);}

    /**
     * Actual inventory-backed lesson for the social UI/interaction adapter. Only main-hand, ordinary right-click;
     * no Sneak+right-click interception, no synthetic scroll, no cast or item consumption on any rejection.
     * Caller handles dialogue and cancellation; this backend never opens a UI or consumes an event.
     */
    public static ScrollLesson teachFromScroll(ServerPlayer player,LivingEntity who,InteractionHand hand) {
        if(player==null||!player.isAlive()||player.isSpectator()||player.isShiftKeyDown()
            ||hand!=InteractionHand.MAIN_HAND||!enabled()||!SpellLearningConfig.enabled(SpellLearningConfig.NPC_TEACHING)
            ||!SuperPatchConfig.IRONS_SPELLS_MCA_BRIDGE_ENABLED.get()||!isRecognizedSocialStudent(who)
            ||who.level()!=player.level()||who.distanceToSqr(player)>36d)return result(TeachingResult.NOT_APPLICABLE);
        ItemStack stack=player.getItemInHand(hand);
        if(!isNativeScroll(stack))return result(TeachingResult.NOT_APPLICABLE);
        if(!adultMca(who))return result(TeachingResult.INELIGIBLE);
        UUID namer=teacherOf(who);
        if(namer==null)return result(TeachingResult.UNNAMED);
        if(!namer.equals(player.getUUID()))return result(TeachingResult.OTHER_MASTER);
        ScrollSpell spell=readScroll(stack);
        if(spell==null)return result(TeachingResult.UNREADABLE);
        String id=spell.id();
        int level=SpellLearningLedger.clampLevel(spell.level());
        if(!IronsSpellsBridge.isVillagerSpellAllowed(id))return new ScrollLesson(TeachingResult.FORBIDDEN,id,level);
        if(SpellLearningLedger.learnedLevel(who,id)>=level)return new ScrollLesson(TeachingResult.ALREADY_KNOWN,id,level);
        if(!SpellLearningLedger.learn(who,id,level,"taught_scroll",player.getUUID()))return new ScrollLesson(TeachingResult.FULL,id,level);
        if(!player.hasInfiniteMaterials())stack.shrink(1);
        return new ScrollLesson(TeachingResult.LEARNED,id,level);
    }

    record ScrollSpell(String id,int level){}
    static ScrollSpell readScroll(ItemStack stack){
        try{
            if(!isNativeScroll(stack))return null;
            Class<?> container=Class.forName("io.redspace.ironsspellbooks.api.spells.ISpellContainer");
            Object c=container.getMethod("get",ItemStack.class).invoke(null,stack);
            if(c==null)return null;
            Object slots=container.getMethod("getActiveSpells").invoke(c);
            if(!(slots instanceof java.util.List<?> values)||values.size()!=1)return null;
            Object slot=values.getFirst();
            Class<?> slotClass=Class.forName("io.redspace.ironsspellbooks.api.spells.SpellSlot");
            Class<?> spellClass=Class.forName("io.redspace.ironsspellbooks.api.spells.AbstractSpell");
            Object spell=slotClass.getMethod("getSpell").invoke(slot);
            String id=String.valueOf(spellClass.getMethod("getSpellResource").invoke(spell));
            int level=((Number)slotClass.getMethod("getLevel").invoke(slot)).intValue();
            // Actual Iron scroll/container proves the object; the downstream registry/policy check decides permission.
            return level>0&&SpellLearningLedger.concrete(id)?new ScrollSpell(id,level):null;
        }catch(Throwable e){return null;}
    }
}
