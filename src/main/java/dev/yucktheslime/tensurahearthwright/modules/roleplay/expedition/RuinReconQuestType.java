package dev.yucktheslime.tensurahearthwright.modules.roleplay.expedition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import java.lang.reflect.*;
import java.util.*;

/** Optional public MCA quest interfaces, bound only when the pinned API is actually available. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,bus=EventBusSubscriber.Bus.MOD)
public final class RuinReconQuestType {
    static final String QUEST="tensura_hearthwright:adventurer_ruin_recon";
    private static final String BASE="dev.otectus.mcaquests.";
    private static volatile Calls calls;
    private static volatile Object objectiveType;
    private static boolean warned;
    private RuinReconQuestType(){}
    private static Class<?> type(String name)throws ClassNotFoundException{return Class.forName(BASE+name,false,RuinReconQuestType.class.getClassLoader());}
    private static Method method(String owner,String name,Class<?>... args)throws ReflectiveOperationException{return type(owner).getMethod(name,args);}
    private static final class Calls {
        final Class<?> active=type("state.ActiveQuest"),data=type("state.PlayerQuestData"),def=type("quest.QuestDefinition");
        final Method registry=method("api.McaQuestsApi","registerObjective",ResourceLocation.class,MapCodec.class);
        final Method capability=method("state.QuestCapabilities","get",Player.class);
        final Method list=method("state.PlayerQuestData","active");
        final Method id=method("state.ActiveQuest","questId"), giver=method("state.ActiveQuest","villagerUuid"), instance=method("state.ActiveQuest","instance"), start=method("state.ActiveQuest","startGameTime");
        final Method contextPlayer=method("quest.condition.QuestContext","player"),contextNpc=method("quest.condition.QuestContext","villager");
        final Method resolve=method("quest.situation.QuestDefinitions","resolve",ResourceLocation.class);
        final Method count=method("quest.objective.ObjectiveProgress","count"),setCount=method("quest.objective.ObjectiveProgress","setCount",int.class);
        final Method menu=method("api.McaQuestsApi","openCommissionMenu",ServerPlayer.class,Entity.class,Set.class);
        final Method marker=method("quest.guidance.GuidanceTarget","ofPos",net.minecraft.core.BlockPos.class,ServerLevel.class,type("quest.guidance.GuidanceKind"),Component.class,int.class,boolean.class);
        Calls()throws ReflectiveOperationException{}
    }
    @SubscribeEvent public static void setup(FMLCommonSetupEvent event){event.enqueueWork(RuinReconQuestType::register);}
    private static void register(){
        if(!ModList.get().isLoaded("mcaquests")||objectiveType!=null)return;
        try{
            Calls c=new Calls();
            Class<?> face=type("api.PollingObjective");
            MapCodec<Object> codec=Codec.STRING.fieldOf("text").xmap(text->Proxy.newProxyInstance(face.getClassLoader(),new Class<?>[]{face},new Objective(text)),
                proxy->((Objective)Proxy.getInvocationHandler(proxy)).text());
            Object registered=c.registry.invoke(null,ResourceLocation.parse("tensura_hearthwright:ruin_recon_arrival"),codec);
            if(registered!=null){calls=c;objectiveType=registered;}
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){warn(ex);}
    }
    private static void warn(Throwable ex){
        if(!warned){warned=true;TensuraHearthwrightMod.LOGGER.warn("[Ruin reconnaissance] MCA native quest type unavailable: {}",ex.toString());}
    }
    static boolean ready(){return calls!=null&&objectiveType!=null;}
    static boolean definitionLoaded(){
        if(!ready())return false;
        try{return calls.resolve.invoke(null,ResourceLocation.parse(QUEST)) instanceof Optional<?> o&&o.isPresent();}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ex){warn(ex);return false;}
    }
    static boolean menu(ServerPlayer player,Entity npc){
        if(!ready())return false;
        try{return Boolean.TRUE.equals(calls.menu.invoke(null,player,npc,Set.of(ResourceLocation.parse(QUEST))));}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ex){warn(ex);return false;}
    }
    record Held(UUID giver,UUID instance,long start,Object quest,Object data){}
    /** Null only when the exact native quest is not held or the optional API is inaccessible. */
    static Held held(ServerPlayer player,UUID npc){
        if(!ready())return null;
        try{
            Optional<?> cap=(Optional<?>)calls.capability.invoke(null,player);
            if(cap.isEmpty())return null;
            Held found=null;
            for(Object q:(List<?>)calls.list.invoke(cap.get())){
                if(!QUEST.equals(calls.id.invoke(q).toString())||!npc.equals(calls.giver.invoke(q)))continue;
                if(found!=null)return null; // never choose between multiple ambiguous copies
                found=new Held(npc,(UUID)calls.instance.invoke(q),(long)calls.start.invoke(q),q,cap.get());
            }
            return found;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){warn(ex);return null;}
    }
    static boolean hasAny(ServerPlayer player){
        if(!ready())return true;
        try{
            Optional<?> cap=(Optional<?>)calls.capability.invoke(null,player);
            if(cap.isEmpty())return true;
            for(Object q:(List<?>)calls.list.invoke(cap.get()))if(QUEST.equals(calls.id.invoke(q).toString()))return true;
            return false;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){warn(ex);return true;}
    }
    /** Native failure path, no manual mutation/removal/reward. Built-in deadline is also configured. */
    @SuppressWarnings({"rawtypes","unchecked"})
    static void fail(ServerPlayer p,Held h,Entity npc){
        if(h==null||!ready())return;
        try{
            Optional<?> definition=(Optional<?>)calls.resolve.invoke(null,ResourceLocation.parse(QUEST));
            if(definition.isEmpty())return;
            Class<?> reason=type("api.event.QuestFailedEvent$Reason");
            Object time=Enum.valueOf((Class)reason,"TIME_LIMIT");
            method("quest.QuestManager","tryFailQuest",ServerPlayer.class,calls.active,calls.def,reason,Entity.class,calls.data)
                .invoke(null,p,h.quest(),definition.get(),time,npc,h.data());
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){warn(ex);}
    }
    private record Objective(String text) implements InvocationHandler {
        @Override public Object invoke(Object proxy,Method method,Object[] a)throws Throwable{
            if(method.getDeclaringClass()==Object.class)return switch(method.getName()){
                case "hashCode"->text.hashCode();
                case "equals"->a[0]!=null&&Proxy.isProxyClass(a[0].getClass())&&Proxy.getInvocationHandler(a[0]) instanceof Objective o&&text.equals(o.text());
                default->text;
            };
            Calls c=calls;
            return switch(method.getName()){
                case "type"->objectiveType;
                case "describe"->Component.literal(text);
                case "required"->1;
                case "current"->NativeRuinRecon.done((ServerPlayer)a[0])?1:0;
                case "isSatisfied"->NativeRuinRecon.done((ServerPlayer)a[0]);
                case "unofferableReason"->NativeRuinRecon.canOffer((ServerPlayer)c.contextPlayer.invoke(a[0]),(Entity)c.contextNpc.invoke(a[0]))
                    ?Optional.empty():Optional.of(Component.literal("No verified generated-structure survey invitation from this adventurer."));
                case "poll"->{
                    NativeRuinRecon.observe((ServerPlayer)a[0]);
                    boolean changed=(int)c.count.invoke(a[2])==0&&NativeRuinRecon.done((ServerPlayer)a[0]);
                    if(changed)c.setCount.invoke(a[2],1);
                    yield changed;
                }
                case "guidance"->{
                    ServerPlayer p=(ServerPlayer)a[0];ServerLevel level=(ServerLevel)a[3];
                    var t=ReconData.get(p.serverLevel()).of(p.getUUID());
                    if(t==null||t.phase()!=ReconData.Phase.ACTIVE||!t.evidence().dimension().equals(level.dimension().location().toString()))yield Optional.empty();
                    net.minecraft.core.BlockPos point=t.evidence().witness();
                    if(!dev.yucktheslime.tensurahearthwright.modules.roleplay.structures.LoadedStructureProof.verify(level,t.evidence()))yield Optional.empty();
                    Object kind=null;for(Object k:type("quest.guidance.GuidanceKind").getEnumConstants())if(((Enum<?>)k).name().equals("LOCATION"))kind=k;
                    yield kind==null?Optional.empty():Optional.ofNullable(c.marker.invoke(null,point,level,kind,Component.literal("Verified reconnaissance witness"),6,true));
                }
                default->InvocationHandler.invokeDefault(proxy,method,a);
            };
        }
    }
}
