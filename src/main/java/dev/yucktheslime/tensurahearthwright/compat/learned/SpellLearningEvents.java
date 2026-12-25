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

/** No fake player, no replacement, no interaction interception. */
public final class SpellLearningEvents {
    private SpellLearningEvents() {}
    private static boolean registered;
    private static Method getEventPlayer, getEventSpell, getEventLevel, getEventSource, getDamageSource;
    public static void registerOptionalHooks() {
        if(registered)return;registered=true;
        NeoForge.EVENT_BUS.register(SpellLearningEvents.class);
        if(!ModCompat.isIronsSpellbooksLoaded())return;
        try {
            Class<?> raw=Class.forName("io.redspace.ironsspellbooks.api.events.SpellOnCastEvent",false,SpellLearningEvents.class.getClassLoader());
            if(!Event.class.isAssignableFrom(raw))return;
            getEventPlayer=raw.getMethod("getEntity");getEventSpell=raw.getMethod("getSpellId");
            getEventLevel=raw.getMethod("getSpellLevel");getEventSource=raw.getMethod("getCastSource");
            @SuppressWarnings("unchecked") Class<Event> cl=(Class<Event>)raw;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,cl,SpellLearningEvents::witnessCast);
            Class<?> damage=Class.forName("io.redspace.ironsspellbooks.api.events.SpellDamageEvent",false,SpellLearningEvents.class.getClassLoader());
            getDamageSource=damage.getMethod("getSpellDamageSource");
            @SuppressWarnings("unchecked") Class<Event> dc=(Class<Event>)damage;
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,dc,SpellLearningEvents::protectSpellVictim);
        }catch(Throwable t){TensuraHearthwrightMod.LOGGER.warn("[SpellLearning] Native Iron cast event unavailable; teaching disabled: {}",t.toString());}
    }
    static boolean enabled(){
        try{return ModCompat.isIronsSpellbooksLoaded()&&SpellLearningConfig.get(SpellLearningConfig.ENABLED);}
        catch(RuntimeException e){return false;}
    }
    static boolean adultMca(LivingEntity e){
        return McaBridge.isMcaVillagerAdult(e)&&HumanoidSocialGate.canUseHumanoidSocial(e);
    }
    /** Permanent Tensura magical naming evidence, not vanilla name tag, following, or temporary summon. */
    static UUID teacherOf(LivingEntity actor){
        try {
            if (DragonHumanizationService.supported(actor)) return DragonHumanizationService.owner(actor);
            if(!adultMca(actor)||!ModCompat.isTensuraLoaded())return null;
            Class<?> storages=Class.forName("io.github.manasmods.tensura.storage.TensuraStorages");
            Class<?> existence=Class.forName("io.github.manasmods.tensura.storage.ep.IExistence");
            Object state=storages.getMethod("getExistenceFrom",LivingEntity.class).invoke(null,actor);
            if(state==null)return null;
            Object name=existence.getMethod("getName").invoke(state);
            Object uuid=existence.getMethod("getPermanentOwner").invoke(state);
            if(!(name instanceof String s)||s.isBlank()||!(uuid instanceof UUID u))return null;
            // Verified native naming writes both name and permanent owner only on success.
            // Keep a real per-villager namer field, never reassociate after ordinary owner changes.
            var persistent=actor.getPersistentData().getCompound(SpellLearningLedger.KEY);
            if(!persistent.hasUUID("namer")||!s.equals(persistent.getString("nativeName"))){
                persistent.putUUID("namer",u);persistent.putString("nativeName",s);
                actor.getPersistentData().put(SpellLearningLedger.KEY,persistent);
            }
            return u.equals(persistent.getUUID("namer"))?u:null;
        }catch(Throwable e){return null;}
    }
    /** The player who gave this villager a magical name, or null. */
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
    private static void witnessCast(Event event){
        if(!enabled())return;
        try{
            if(!(getEventPlayer.invoke(event) instanceof ServerPlayer player)||!player.isAlive()||player.isSpectator())return;
            String kind=String.valueOf(getEventSource.invoke(event));
            if(!kind.equals("SPELLBOOK")&&!kind.equals("SCROLL")&&!kind.equals("SWORD"))return;
            Object raw=getEventSpell.invoke(event);
            if(!(raw instanceof String id)||!IronsSpellsBridge.isExactEnabled(id))return;
            int lv=((Number)getEventLevel.invoke(event)).intValue();
            long now=player.level().getGameTime();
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
                ||!(McaBridge.isMcaVillager(caster)||DragonHumanizationService.supported(caster)))return;
            LivingEntity target=living.getEntity();
            if(isProtected(caster,target)||dev.yucktheslime.tensurahearthwright.compat.KingdomCompatBridge.areAllied(caster,target)
                ||(McaBridge.isMcaVillager(caster)&&(
                    McaBridge.isRelativeOf(caster,target.getUUID())||dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge.isColonyCitizen(target))))
                cancel.setCanceled(true);
        }catch(Throwable ignored){}
    }
    @SubscribeEvent public static void onJoin(EntityJoinLevelEvent event){
        if(event.getLevel().isClientSide()||!enabled()||!SuperPatchConfig.IRONS_SPELLS_MCA_BRIDGE_ENABLED.get()||!(event.getEntity() instanceof Mob mob)||!McaBridge.isMcaVillager(mob))return;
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
        teacherOf(mob); // snapshots confirmed magical name/namer on the next staggered tick
        if(!SpellLearningConfig.enabled(SpellLearningConfig.NPC_DISCOVERY)||SpellLearningLedger.getLearnedSpellIds(mob).size()>=SpellLearningLedger.MAX_LEARNED)return;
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
    record ScrollSpell(String id,int level){}
    static ScrollSpell readScroll(ItemStack stack){
        try{
            Class<?> scroll=Class.forName("io.redspace.ironsspellbooks.api.item.IScroll");
            if(!scroll.isInstance(stack.getItem()))return null;
            Class<?> container=Class.forName("io.redspace.ironsspellbooks.api.spells.ISpellContainer");
            Object c=container.getMethod("get",ItemStack.class).invoke(null,stack);
            if(c==null)return null;
            Object slots=container.getMethod("getActiveSpells").invoke(c);
            if(!(slots instanceof java.util.List<?> values)||values.size()!=1)return null;
            Object slot=values.getFirst();
            Object spell=slot.getClass().getMethod("getSpell").invoke(slot);
            String id=String.valueOf(spell.getClass().getMethod("getSpellResource").invoke(spell));
            int level=((Number)slot.getClass().getMethod("getLevel").invoke(slot)).intValue();
            return IronsSpellsBridge.isExactEnabled(id)?new ScrollSpell(id,level):null;
        }catch(Throwable e){return null;}
    }
}
