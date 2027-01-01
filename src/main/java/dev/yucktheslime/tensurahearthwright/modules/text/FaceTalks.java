package dev.yucktheslime.tensurahearthwright.modules.text;

import dev.yucktheslime.tensurahearthwright.network.CinematicTalkPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Direct talk is separate from Social Expansion letters. Both use the actual TOI backend. */
public final class FaceTalks {
    private record Pending(UUID actor,UUID request,long deadline){}
    private static final Map<MinecraftServer,Map<UUID,Pending>> PENDING=new WeakHashMap<>();
    private static final String FAIL="This person is not receiving messages right now. Try again.";
    public static void ask(ServerPlayer p,CinematicTalkPayload.Ask ask){
        Map<UUID,Pending> map=PENDING.computeIfAbsent(p.server,k->new HashMap<>());
        Pending old=map.get(p.getUUID());
        if(ask.cancel()){
            if(old!=null && old.actor.equals(ask.actor()) && old.request.equals(ask.request()))map.remove(p.getUUID());
            return;
        }
        if(old!=null && old.deadline>System.currentTimeMillis() || ask.text().isBlank()){
            send(p,ask,false,FAIL);return;
        }
        var brain=ToiTextBrain.available();
        if(brain==null){send(p,ask,false,FAIL);return;}
        Pending now=new Pending(ask.actor(),ask.request(),System.currentTimeMillis()+brain.timeoutTicks()*50L);
        map.put(p.getUUID(),now);
        java.util.function.BooleanSupplier current=()->p.server.getPlayerList().getPlayer(p.getUUID())==p
            && map.get(p.getUUID())==now && now.deadline>System.currentTimeMillis();
        Runnable failed=()->{if(current.getAsBoolean()){map.remove(p.getUUID());send(p,ask,false,FAIL);}};
        if(!ToiTextBrain.turn(p,ask.actor(),null,ask.text().strip(),true,current,reply->{
            if(!current.getAsBoolean())return false;
            map.remove(p.getUUID());send(p,ask,true,reply);return true;
        },failed))failed.run();
    }
    private static void send(ServerPlayer p,CinematicTalkPayload.Ask a,boolean ok,String text){
        PacketDistributor.sendToPlayer(p,new CinematicTalkPayload(a.actor(),a.request(),ok,text));
    }
}
