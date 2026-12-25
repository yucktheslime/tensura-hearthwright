package dev.yucktheslime.tensurahearthwright.modules.roleplay;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Optional public API adapters only; no static references to any MCA companion mod.
 * Quests owns objectives/turn-ins/rewards when present; Conversations owns its native dialogue UI.
 * Never fall back to a second quest payout ledger if a present add-on fails to bind.
 */
public final class McaAddonRoleplayBridge {
    private static final String MOD="tensura_hearthwright";
    private static final String QUESTS="dev.otectus.mcaquests.api.McaQuestsApi";
    private static final String NARRATIVE="dev.otectus.mcaquests.api.narrative.NarrativeApi";
    private static final ResourceLocation PATROL_EVENT=ResourceLocation.fromNamespaceAndPath(MOD,"watch_patrol_requested");
    private static final Set<String> warned=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static volatile boolean eventRegistered;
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
    /** Before native narrative reload: register a real, deduplicated event type. */
    public static synchronized void prepareNativeEvents(){
        if(!questsInstalled() || eventRegistered)return;
        try{
            api(NARRATIVE).getMethod("registerEventType",ResourceLocation.class,int.class,String.class,long.class,long.class,boolean.class)
                .invoke(null,PATROL_EVENT,1,"safety",48000L,24000L,true);
            eventRegistered=true;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){warn("quests narrative registration",ex);}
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
     * Do not fabricate witnessed danger, relationships or settlement IDs. */
    public static NativePatrolPublication publishPatrolRequest(ServerLevel level, Entity npc, UUID requestingPlayer){
        if(!questsInstalled())return NativePatrolPublication.UNAVAILABLE;
        OptionalInt village=mcaVillageId(npc);
        if(village.isEmpty())return NativePatrolPublication.NO_VILLAGE;
        prepareNativeEvents();
        if(!eventRegistered)return NativePatrolPublication.UNAVAILABLE;
        try{
            Map<String,String> payload=new HashMap<>(kingdomContext(level,npc));
            payload.put("event_family","watch_patrol");
            payload.put("request_origin","hearthwright_explicit_offer");
            Method publish=api(NARRATIVE).getMethod("publishEvent",MinecraftServer.class,ResourceLocation.class,String.class,
                    boolean.class,ResourceLocation.class,OptionalInt.class,BlockPos.class,List.class,List.class,Map.class,
                    UUID.class,UUID.class,String.class);
            String result=(String)publish.invoke(null,level.getServer(),PATROL_EVENT,MOD,true,level.dimension().location(),
                    village,npc.blockPosition(),List.of(npc.getUUID()),
                    requestingPlayer==null?List.of():List.of(requestingPlayer),Map.copyOf(payload),npc.getUUID(),null,
                    "hearthwright:watch_patrol:"+npc.getUUID());
            return NativePatrolPublication.fromNative(result);
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){warn("quests narrative publication",ex);return NativePatrolPublication.UNAVAILABLE;}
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
