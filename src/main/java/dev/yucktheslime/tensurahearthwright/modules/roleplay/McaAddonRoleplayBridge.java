package dev.yucktheslime.tensurahearthwright.modules.roleplay;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import java.util.*;

/**
 * Optional public API adapters only; no static references to any MCA companion mod.
 * Quests owns objectives/turn-ins/rewards when present; Conversations owns its native dialogue UI.
 * Never fall back to a second quest payout ledger if a present add-on fails to bind.
 */
public final class McaAddonRoleplayBridge {
    private static final String MOD="tensura_hearthwright";
    private static final String QUESTS="dev.otectus.mcaquests.api.McaQuestsApi";
    private static final Set<String> warned=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private McaAddonRoleplayBridge(){}
    public static boolean questsInstalled(){return ModList.get().isLoaded("mcaquests");}
    public static boolean conversationsInstalled(){return ModList.get().isLoaded("mcaconversations");}
    public static boolean useStandaloneQuestEngine(){return !questsInstalled()&&!conversationsInstalled();}
    private static Class<?> api(String name)throws ClassNotFoundException {
        return Class.forName(name,false,McaAddonRoleplayBridge.class.getClassLoader());
    }
    private static void warn(String hook,Throwable t){
        if(warned.add(hook))TensuraHearthwrightMod.LOGGER.warn("[Roleplay] optional {} unavailable: {}",hook,t.toString());
    }
    /** Native Quests is the single authority for this quest when installed. */
    public static boolean openNativeCommission(ServerPlayer player,Entity npc,String tree){
        if(!questsInstalled() || tree==null)return false;
        try{
            ResourceLocation id=ResourceLocation.fromNamespaceAndPath(MOD,DialogueTree.identifier(tree));
            Object result=api(QUESTS).getMethod("openCommissionMenu",ServerPlayer.class,Entity.class,Set.class)
                .invoke(null,player,npc,Set.of(id));
            return Boolean.TRUE.equals(result);
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){warn("quests commission",ex);return false;}
    }
    /** A quest giver is explicitly bound by an operator, or later by an actual Hearthwright world event.
     * Opens the event itself (mcaquests/circumstances/watch_patrol.json). Publishing an event type is not enough: MCA: Quests 2.0.6
     * makes offers for open circumstances only, and never reads a story archetype's trigger_events.
     * Do not fabricate witnessed danger, relationships or settlement IDs. */
    public static NativePatrolPublication publishPatrolRequest(ServerLevel level, Entity npc){
        if(!QuestsLink.ready())return NativePatrolPublication.UNAVAILABLE;
        OptionalInt village=mcaVillageId(npc);
        if(village.isEmpty())return NativePatrolPublication.NO_VILLAGE;
        try{
            UUID event=QuestsLink.open(level,MOD+":watch_patrol","safety",village.getAsInt(),npc.getUUID(),72000L,"watch_patrol/"+npc.getUUID());
            return event==null?NativePatrolPublication.DROPPED_BACKPRESSURE:NativePatrolPublication.QUEUED;
        }catch(RuntimeException ex){warn("quests circumstance",ex);return NativePatrolPublication.UNAVAILABLE;}
    }
    private static OptionalInt mcaVillageId(Entity npc){
        try{
            Object residency=npc.getClass().getMethod("getResidency").invoke(npc);
            Object value=residency.getClass().getMethod("getHomeVillage").invoke(residency);
            if(value instanceof Optional<?> opt&&opt.isPresent()){
                Object village=opt.get();
                int id=(Integer)village.getClass().getMethod("getId").invoke(village);
                if(id>=0)return OptionalInt.of(id);
            }
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){warn("MCA village ID",ex);}
        return OptionalInt.empty();
    }
    /** Kingdoms controls civic identity; only copy public settlement identifiers for event routing. */
    public static Map<String,String> kingdomContext(ServerLevel level,Entity npc){
        if(!ModList.get().isLoaded("mcakingdoms"))return Map.of();
        try{
            Object service=api("dev.otectus.mcakingdoms.api.McaKingdomsApi").getMethod("get",MinecraftServer.class).invoke(null,level.getServer());
            Class<?> iface=api("dev.otectus.mcakingdoms.api.KingdomsService");
            Object residence=iface.getMethod("getResidence",Entity.class).invoke(service,npc);
            if(!(residence instanceof Optional<?> opt)||opt.isEmpty())
                residence=iface.getMethod("getSettlementAt",ServerLevel.class,BlockPos.class).invoke(service,level,npc.blockPosition());
            if(residence instanceof Optional<?> opt && opt.isPresent()){
                Object settlement=opt.get();Class<?> view=api("dev.otectus.mcakingdoms.api.SettlementView");
                return Map.of("kingdom_id",view.getMethod("kingdomId").invoke(settlement).toString(),
                    "settlement_uuid",view.getMethod("id").invoke(settlement).toString());
            }
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){warn("kingdom civic identity",ex);}
        return Map.of();
    }
    /** Read a public wanted flag; the Crime add-on has no QUEST ServiceKind in 1.0.6.
     * Do not pretend a trade refusal is a quest ban, or expose private case history to an NPC. */
    public static Optional<Boolean> crimeWanted(ServerPlayer player){
        if(!ModList.get().isLoaded("mcacrime"))return Optional.empty();
        try{
            Object result=api("dev.otectus.mcacrime.api.McaCrimeApi")
                .getMethod("isWanted",ServerPlayer.class).invoke(null,player);
            return result instanceof Boolean value?Optional.of(value):Optional.empty();
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){warn("crime wanted status",ex);return Optional.empty();}
    }
}
