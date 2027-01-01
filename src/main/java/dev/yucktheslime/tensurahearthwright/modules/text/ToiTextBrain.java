package dev.yucktheslime.tensurahearthwright.modules.text;

import dev.yucktheslime.tensurahearthwright.api.TextBrain;
import dev.yucktheslime.tensurahearthwright.api.TextContact;
import dev.yucktheslime.tensurahearthwright.api.WorldAwareness;
import dev.yucktheslime.tensurahearthwright.modules.social.HumanoidSocialGate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.*;

/** Optional adapter for the actual TOI 0.6.2 backend; no synthetic offline or quiet fallback. */
public final class ToiTextBrain implements TextBrain {
    private static final String TOI = "dev.yucktheslime.tradeofimmersion.";
    private static final ToiTextBrain INSTANCE = new ToiTextBrain();

    public static TextBrain available() {
        return ModList.get().isLoaded("tradeofimmersion") ? INSTANCE : null;
    }

    private static Class<?> t(String type) throws ClassNotFoundException { return Class.forName(TOI + type); }
    private static Object call(String type,String name,Class<?>[] sig,Object target,Object... args) throws ReflectiveOperationException {
        return t(type).getMethod(name,sig).invoke(target,args);
    }
    private static Object stat(String type,String name) throws ReflectiveOperationException {
        return call(type,name,new Class<?>[0],null);
    }
    private static Object config() throws ReflectiveOperationException { return stat("config.ToiConfig","get"); }
    private static Object provider() throws ReflectiveOperationException {
        Object cfg = config();
        if (!cfg.getClass().getField("enabled").getBoolean(cfg)) return null;
        Object b = stat("ai.CompanionBrain","backend");
        return b == null || t("ai.MockBackend").isInstance(b) ? null : b;
    }
    @Override public boolean requestCorrelated() { return true; }
    @Override public int timeoutTicks() {
        try {
            Object cfg = config();
            return (int)Math.max(600, Math.min(2400, (cfg.getClass().getField("aiTimeoutSeconds").getInt(cfg)+15L)*20));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) { return 1200; }
    }
    @Override public boolean ready(ServerPlayer p,UUID id) {
        try { return provider()!=null && contact(p,id)!=null; }
        catch (ReflectiveOperationException | LinkageError | RuntimeException e) { return false; }
    }
    @Override public boolean typed(ServerPlayer p,UUID id,String line) { return false; }
    @Override public boolean typed(ServerPlayer p,UUID id,String line,UUID request) {
        TextContact c = contact(p,id);
        if(c==null) return false;
        return turn(p,id,c,line,false,()->Texts.isPending(p,id,request),
            reply->Texts.deliver(p,id,request,c.name(),reply),()->Texts.fail(p,id,request));
    }

    private static TextContact contact(ServerPlayer p,UUID id) {
        TextContact c=Texts.about(p,id);
        if(c==null) return null;
        try {
            Class<?> roster=Class.forName("com.joelj.mcasocial.social.ContactRosterService");
            if(Boolean.TRUE.equals(roster.getMethod("isDeceased",net.minecraft.server.MinecraftServer.class,UUID.class).invoke(null,p.server,id))) return null;
        } catch(ReflectiveOperationException | LinkageError | RuntimeException e) { return null; }
        return c;
    }
    private static Entity find(ServerPlayer p,UUID id) {
        for(ServerLevel l:p.server.getAllLevels()) { Entity e=l.getEntity(id); if(e!=null) return e; }
        return null;
    }
    private static Entity visible(ServerPlayer p,UUID id) {
        Entity e=p.serverLevel().getEntity(id);
        return e!=null && p.distanceToSqr(e)<=576 ? e : null;
    }
    private static String limit(Object s) {
        String x=Objects.toString(s,""); return x.length()>200?x.substring(0,200):x;
    }

    /** Shared real-provider turn; contact optional only for face-to-face requests. No second mana, NPC, or backend. */
    @SuppressWarnings({"rawtypes","unchecked"})
    public static boolean turn(ServerPlayer p,UUID id,TextContact c,String line,boolean face,
            BooleanSupplier current,Predicate<String> accepted,Runnable failed) {
        try {
            Object b=provider();
            if(b==null || line==null || line.isBlank() || !current.getAsBoolean()) return false;
            Class<?> vill=tMca();
            Entity e=face? visible(p,id):find(p,id);
            if(face && (e==null || !vill.isInstance(e))) return false;
            if(e!=null && (!vill.isInstance(e) || !(e instanceof LivingEntity living) || !living.isAlive()
                    || !HumanoidSocialGate.canUseHumanoidSocial(living)
                    || !Boolean.TRUE.equals(call("util.McaVillagerUtil","canTalk",new Class<?>[]{vill},null,e)))) return false;
            if(!face && c==null) return false;
            String name=e!=null?e.getName().getString():c.name();
            String who=p.getGameProfile().getName();
            Object cfg=config();
            Object memory=stat("memory.ConversationMemoryStore","get");
            List<?> prior=(List<?>)call("memory.ConversationMemoryStore","recentLines",new Class<?>[]{UUID.class,String.class,int.class},memory,id,who,cfg.getClass().getField("historyLinesInPrompt").getInt(cfg));
            Map<String,String> ctx=new LinkedHashMap<>();
            ctx.put("speaker_owner",limit(who));ctx.put("speaker_kind","player");
            ctx.put("channel",face?"spoken conversation":"letter");
            String profile="";
            String gender="neutral";
            if(e!=null){
                Object prof=call("util.McaVillagerUtil","profile",new Class<?>[]{vill,Player.class},null,e,p);
                profile=Objects.toString(prof.getClass().getMethod("describe").invoke(prof),"");
                for(String key:List.of("profession","personality","mood"))
                    ctx.put(key,limit(prof.getClass().getMethod(key).invoke(prof)));
                gender=Objects.toString(prof.getClass().getMethod("gender").invoke(prof),"neutral");
            } else {
                ctx.put("personality",limit(c.personality()));
                ctx.put("relationship",limit("friendship "+c.friendship()+", trust "+c.trust()+", romance "+c.romance()+", family "+c.family()+", spouse "+c.spouse()));
                profile="Personality: "+c.personality()+". Relationship: "+ctx.get("relationship");
            }
            if(c!=null && c.minor()) ctx.put("age","minor; keep age-appropriate");
            // A face-to-face NPC need not already be a Social Expansion contact.
            // The native visible, living, humanoid and canTalk checks above authorize this observer.
            // Remote letters still use the authoritative Social contact gate and never force-load.
            if(face && e instanceof LivingEntity observer){
                for(var fact:WorldAwareness.providerFacts(p,observer).entrySet()){
                    if(ctx.size()>=10)break;
                    if(!fact.getValue().isBlank())ctx.putIfAbsent(fact.getKey(),limit(fact.getValue()));
                }
            }else if(!face){
                for(var fact:WorldAwareness.providerFacts(p,id).entrySet()){
                    if(ctx.size()>=10)break;
                    if(!fact.getValue().isBlank())ctx.putIfAbsent(fact.getKey(),limit(fact.getValue()));
                }
            }
            if(face){
                call("budget.AiBudget","noteInteraction",new Class<?>[]{UUID.class},null,id);
                if(!Boolean.TRUE.equals(call("budget.AiBudget","isActive",new Class<?>[]{Entity.class},null,e))) return false;
            }
            if(!Boolean.TRUE.equals(stat("ai.CompanionBrain","trySlot"))) return false;
            String system="You are "+name+", an MCA villager in Minecraft. "+profile+"\n"+who+" is "+(face?"speaking to you":"writing to you")+". Respond in character, plain text, at most "+cfg.getClass().getField("villagerReplyMaxWords").getInt(cfg)+" words. Never mention being an AI.";
            String user="Earlier conversation:\n"+String.join("\n",prior.stream().map(Object::toString).toList())+"\n\n"+who+" says: "+line+"\nYour reply:";
            Class<?> reqType=t("ai.VillagerRequest");
            Object req=reqType.getConstructor(String.class,String.class,String.class,String.class,String.class,String.class,Map.class).newInstance(id.toString(),name,who,system,user,line,ctx);
            Object queue=stat("budget.LlmQueue","get");
            String voiceHint=gender.isBlank()?"neutral":gender;
            Supplier<CompletableFuture<String>> start=()->{
                CompletableFuture<String> out=new CompletableFuture<>();
                p.server.execute(()->{
                    try {
                        if(!current.getAsBoolean() || provider()!=b || (face && visible(p,id)==null) || (!face && contact(p,id)==null)) {out.completeExceptionally(new IllegalStateException("request expired"));return;}
                        CompletableFuture<String> inner=(CompletableFuture<String>)call("ai.AiBackend","villagerLine",new Class<?>[]{reqType},b,req);
                        inner.whenComplete((v,x)->{if(x!=null)out.completeExceptionally(x);else out.complete(v);});
                    }catch(ReflectiveOperationException | LinkageError | RuntimeException x){out.completeExceptionally(x);}
                });
                return out;
            };
            CompletableFuture<String> future=(CompletableFuture<String>)call("budget.LlmQueue","submit",new Class<?>[]{Supplier.class},queue,start);
            future.whenComplete((reply,error)->p.server.execute(()->{
                if(!current.getAsBoolean()) return;
                if(error!=null || reply==null || reply.isBlank() || (face && visible(p,id)==null) || (!face && contact(p,id)==null)){failed.run();return;}
                String clean=reply.strip().replaceAll("^\\\"|\\\"$","").strip();
                if(clean.isEmpty()){failed.run();return;}
                if(clean.length()>600) clean=clean.substring(0,600);
                if(!accepted.test(clean)) return;
                try {
                    Class<?> speaker=t("memory.ConversationMemoryStore$Speaker");
                    Class<?>[] signature={UUID.class,String.class,String.class,speaker,String.class,long.class};
                    long tick=p.server.overworld().getGameTime();
                    call("memory.ConversationMemoryStore","append",signature,memory,id,name,who,Enum.valueOf((Class)speaker,"COMPANION"),line,tick);
                    call("memory.ConversationMemoryStore","append",signature,memory,id,name,who,Enum.valueOf((Class)speaker,"VILLAGER"),clean,tick);
                    Entity live=face?visible(p,id):null;
                    if(live!=null){
                        String npcId=(String)call("ai.KagrenacBackend","villagerId",new Class<?>[]{String.class},null,id.toString());
                        call("voice.VoiceSync","spoke",new Class<?>[]{Entity.class,String.class,String.class,String.class,String.class},null,live,npcId,clean,"",voiceHint);
                    }
                }catch(ReflectiveOperationException | LinkageError | RuntimeException ignored){}
            }));
            return true;
        }catch(ReflectiveOperationException | LinkageError | RuntimeException e){return false;}
    }
    private static Class<?> tMca() throws ClassNotFoundException {return Class.forName("net.conczin.mca.entity.VillagerEntityMCA");}
}
