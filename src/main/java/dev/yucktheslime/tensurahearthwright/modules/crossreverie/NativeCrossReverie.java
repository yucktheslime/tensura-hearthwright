package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.architectury.event.EventResult;
import dev.architectury.registry.registries.RegistrySupplier;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.SkillHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Real optional Manas/Tensura registry linkage, following NativeShadow's exact installed API calls. */
public final class NativeCrossReverie {
    private NativeCrossReverie(){}
    private static RegistrySupplier<ManasSkill> FRAUD,FACADE,DEMON_LORD;
    public static void register(){
        FRAUD=SkillAPI.getSkillRegistry().register(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"totally_not_a_fraud"),()->new CrossReverieSkill(false));
        FACADE=SkillAPI.getSkillRegistry().register(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"sovereigns_facade"),()->new CrossReverieSkill(true));
        DEMON_LORD=SkillAPI.getSkillRegistry().register(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"demon_lord_from_another_world"),DemonLordSkill::new);
        SkillEvents.UNLOCK_SKILL.register((instance,who,message)->{
            if(instance.getSkill() instanceof DemonLordSkill)return who instanceof ServerPlayer p&&demonLord(p)?EventResult.pass():EventResult.interruptFalse();
            if(!(instance.getSkill() instanceof CrossReverieSkill skill))return EventResult.pass();
            return who instanceof ServerPlayer p&&entitled(p,skill.facade())?EventResult.pass():EventResult.interruptFalse();
        });
        SkillEvents.ACTIVATE_SKILL.register((skill,who,key,mode)->{
            // The onPressed handler independently checks entitlement and selected mode server-side.
            return who instanceof ServerPlayer p&&CrossReverieChoice.protectedNow(p)?EventResult.interruptFalse():EventResult.pass();
        });
        NeoForge.EVENT_BUS.register(NativeCrossReverie.class);
        NeoForge.EVENT_BUS.register(CrossReverieEarly.class);
        NeoForge.EVENT_BUS.register(CrossReverieChoice.class);
        NeoForge.EVENT_BUS.register(CrossReverieSpells.class);
        NeoForge.EVENT_BUS.register(CrossReverieReflection.class);
        CrossReverieArsAdapter.registerOptional();
        NeoForge.EVENT_BUS.register(CrossReverieEarned.class);
    }
    static boolean entitled(ServerPlayer p,boolean facade){
        return CrossReverieAuthority.current(p).filter(s->facade?s.ownsFacade():s.ownsFraud()).isPresent();
    }
    /** Only the Cross Reverie owner who has become a True Demon Lord. */
    static boolean demonLord(ServerPlayer p){
        return dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_ENABLED)
            &&entitled(p,false)&&TensuraBridge.isTrueDemonLord(p);
    }
    private static void give(ServerPlayer p,ManasSkill skill) {
        if(SkillAPI.getSkillsFrom(p).getSkill(skill).isPresent())return;
        var gift=skill.createDefaultInstance();gift.getOrCreateTag().putBoolean("NoMagiculeCost",true);
        SkillHelper.learnSkill(p,gift);
    }
    /** Reconcile both independent native skills; do not remove or evolve the first. A copied skill
     * on another actor cannot activate, and the unlock gate blocks acquisition.
     */
    public static void reconcile(ServerPlayer p){
        if(FRAUD==null||FACADE==null||!p.serverLevel().getServer().isSameThread()||!entitled(p,false))return;
        give(p,FRAUD.get());
        if(DEMON_LORD!=null&&demonLord(p))give(p,DEMON_LORD.get());
        if(entitled(p,true)){
            var facade=FACADE.get();
            give(p,facade);
            if(p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&SkillAPI.getSkillsFrom(p).getSkill(facade).isPresent()){
                var data=CrossReverieSavedData.get(p);
                var ring=CrossReverieRules.Relic.DEMON_LORD_RING;
                if(!data.claimedRelic(ring)&&data.claimRelic(p,ring,new net.minecraft.world.item.ItemStack(dev.yucktheslime.tensurahearthwright.registry.ModItems.DEMON_LORDS_RING.get())))
                    p.displayClientMessage(net.minecraft.network.chat.Component.literal("Demon Lord’s Ring unlocked. Equip it for Magic Reflection."),false);
            }
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||p.tickCount%20!=0||!p.isAlive())return;
        var state=CrossReverieAuthority.current(p);
        if(state.isEmpty())return;
        // No Cross Reverie gear or EP-granting effect exists at the first-kit stage. Once
        // Facade unlocks, progression waits for the actual equipment-free native EP adapter.
        if(!state.get().ownsFacade()&&!p.isCreative()&&!p.isSpectator()){
            double ep=TensuraBridge.getEp(p).orElse(Double.NaN);
            CrossReverieSavedData.get(p).update(p.getUUID(),s->s.measureBareEp(ep));
        }
        reconcile(p);
        // Deliberately not maintained every tick: a Lesser Daemon owner may still use native
        // Possession, which leaves the body in spiritual form on purpose.
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event){
        if(event.getEntity() instanceof ServerPlayer p)CrossReverieAuthority.maintainDaemonOwnerBody(p);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event){
        if(event.getEntity() instanceof ServerPlayer p){reconcile(p);CrossReverieAuthority.maintainDaemonOwnerBody(p);}
    }
    /** A Lesser Daemon respawns in Hell, a spiritual world, so the respawn hook cannot embody the owner.
     * Restore the owner's physical body when they later travel out of a spiritual world. */
    @SubscribeEvent public static void travel(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer p){
            CrossReverieAuthority.maintainDaemonOwnerBody(p);
        }
    }
}
