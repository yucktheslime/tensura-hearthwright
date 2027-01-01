package dev.yucktheslime.tensurahearthwright.modules.awareness;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.api.WorldAwareness;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import java.lang.reflect.Proxy;
import java.util.*;

/** Optional MCA: Conversations public API v1 (2.0+). No direct static linkage or fake provider. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class ConversationsAwarenessBridge {
    private ConversationsAwarenessBridge(){}
    private static final String PREFIX="dev.otectus.mcaconversations.api.v1.";
    private static final String TOKEN="tensura_hearthwright:awareness_summary";
    private record Pair(UUID observer,UUID player){}
    private record Cached(long tick,WorldAwareness.Snapshot snapshot){}
    private static final Map<ServerLevel,LinkedHashMap<Pair,Cached>> CACHE=new WeakHashMap<>();
    private static WorldAwareness.Snapshot snapshot(ServerLevel l,ServerPlayer p,LivingEntity observer){
        var map=CACHE.computeIfAbsent(l,key->new LinkedHashMap<>(16,.75f,true));
        var key=new Pair(observer.getUUID(),p.getUUID());long now=l.getGameTime();
        var old=map.get(key);if(old!=null&&now-old.tick>=0&&now-old.tick<=8)return old.snapshot;
        var value=WorldAwareness.snapshot(p,observer);map.put(key,new Cached(now,value));
        if(map.size()>128)map.remove(map.keySet().iterator().next());return value;
    }
    @SubscribeEvent public static void start(ServerStartedEvent event){
        if(!ModList.get().isLoaded("mcaconversations"))return;
        try{
            Class<?> api=Class.forName(PREFIX+"McaConversationsApi");
            if(!Integer.valueOf(1).equals(api.getMethod("apiVersion").invoke(null)))return;
            Object registry=api.getMethod("extensions").invoke(null);
            Class<?> provider=Class.forName(PREFIX+"spi.SocialContextProvider");
            ResourceLocation id=ResourceLocation.parse("tensura_hearthwright:world_awareness");
            Object impl=Proxy.newProxyInstance(provider.getClassLoader(),new Class<?>[]{provider},(proxy,method,args)->switch(method.getName()){
                case "id"->id;
                case "toString"->"Hearthwright actual NPC-local world awareness";
                case "hashCode"->System.identityHashCode(proxy);
                case "equals"->proxy==args[0];
                case "collectContext"->{
                    if(args==null||args.length!=3||!(args[0] instanceof ServerLevel level)||!(args[1] instanceof UUID who)||!(args[2] instanceof ServerPlayer player)
                        ||!level.getServer().isSameThread()||player.level()!=level)yield Map.of();
                    Entity entity=level.getEntity(who);
                    if(!(entity instanceof LivingEntity observer)||observer.distanceToSqr(player)>16*16||!WorldAwareness.mayTalk(observer))yield Map.of();
                    var facts=snapshot(level,player,observer);
                    if(!facts.available())yield Map.of();
                    // String context vars are consumed by the native conversations_say renderer.
                    yield Map.of(TOKEN,facts.spoken(),"tensura_hearthwright:awareness_race",facts.race(),
                        "tensura_hearthwright:awareness_judgment",facts.judgment(),"tensura_hearthwright:awareness_event",facts.witnessed(),
                        "tensura_hearthwright:awareness_reputation",facts.reputationReaction());
                }
                default->throw new UnsupportedOperationException(method.getName());
            });
            registry.getClass().getMethod("registerContextProvider",provider).invoke(registry,impl);
            TensuraHearthwrightMod.LOGGER.info("[Awareness] Registered MCA: Conversations public API v1 context provider.");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            TensuraHearthwrightMod.LOGGER.warn("[Awareness] Optional MCA: Conversations API unavailable; no context registration: {}",e.toString());
        }
    }
}
