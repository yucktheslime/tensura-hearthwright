package local.hearthwright.compat.nativebridge;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.*;
import dev.otectus.mcaconversations.conversation.*;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid=Addon.ID)
public final class ServerBridge {
    private static final DeliveryBook RECEIPTS=new DeliveryBook(512);
    private static final Set<UUID> TEXT_ONLY=new HashSet<>();
    private static final Map<UUID,Pending> PENDING=new HashMap<>();
    private static final long TTL=200; // game ticks
    record Pending(UUID player,UUID speaker,UUID session,MutableComponent original,String action,BooleanSupplier stillPartner,Function<MutableComponent,Boolean> send) {}
    private static long now(ServerPlayer p){return p.getServer().getTickCount();}
    private static UUID session(ServerPlayer p,UUID speaker){
        return ConversationSessions.raw(p.getUUID()).filter(s->speaker.equals(s.villagerId())).map(ConversationSession::sessionNonce).orElse(null);
    }
    private static VillagerEntityMCA villager(ServerPlayer p,UUID id){
        return p.serverLevel().getEntity(id) instanceof VillagerEntityMCA v&&v.isAlive()&&p.isAlive()&&p.distanceToSqr(v)<=64? v:null;
    }
    private static boolean valid(ServerPlayer p){return p!=null&&!(p instanceof net.neoforged.neoforge.common.util.FakePlayer)&&p.getServer()!=null&&p.getServer().isSameThread()&&!p.hasDisconnected()&&Toi.active();}
    public static void receive(ServerPlayer p,Wire.Packet packet){
        if(!valid(p))return;
        if(packet.kind()==0||packet.kind()==1){
            if(packet.kind()==1)TEXT_ONLY.add(p.getUUID());else TEXT_ONLY.remove(p.getUUID());
            return;
        }
        if(packet.kind()!=2)return;
        UUID session=session(p,packet.speaker()); if(session==null||villager(p,packet.speaker())==null)return;
        DeliveryBook.Line line=RECEIPTS.consume(new DeliveryBook.Key(p.getUUID(),packet.identity(),packet.seq(),packet.speaker()),session,now(p));
        if(line!=null)Toi.record(p,villager(p,packet.speaker()),line.receipt(),line.action(),line.text());
    }
    private static void stage(ServerPlayer p,UUID id,long seq,UUID speaker,String action,String text){
        UUID session=session(p,speaker);
        if(!valid(p)||p.connection==null||session==null||villager(p,speaker)==null||text==null||text.isBlank()||text.length()>400)return;
        var key=new DeliveryBook.Key(p.getUUID(),id,seq,speaker);
        if(RECEIPTS.stage(new DeliveryBook.Line(key,UUID.nameUUIDFromBytes((p.getUUID()+":"+session+":"+id+":"+seq+":"+speaker).getBytes(java.nio.charset.StandardCharsets.UTF_8)),session,action,text,now(p)+TTL),now(p)))
            PacketDistributor.sendToPlayer(p,new Wire.Packet(3,id,seq,speaker));
    }
    public static void nativeBefore(ServerPlayer p,Component line){
        if(!valid(p)||line==null||p.connection==null)return;
        var tag=UtteranceTag.locate(line).orElse(null);
        if(tag==null||tag.id().kind()!=UtteranceTag.Kind.NPC_LINE||tag.id().speaker()==null||session(p,tag.id().speaker())==null||villager(p,tag.id().speaker())==null)return;
        PacketDistributor.sendToPlayer(p,new Wire.Packet(4,tag.id().identity(),tag.id().seq(),tag.id().speaker()));
    }
    // Called after the exact native send succeeded; never changes the native text, outcome or voice.
    public static void nativeSent(ServerPlayer p,Component line){
        if(!valid(p)||line==null)return;
        var tag=UtteranceTag.locate(line).orElse(null);
        if(tag==null||tag.id().kind()!=UtteranceTag.Kind.NPC_LINE||tag.id().speaker()==null)return;
        Component carrier=UtteranceTag.speechCarrier(line);
        if(carrier==null)return;
        String text=carrier.getString();
        stage(p,tag.id().identity(),tag.id().seq(),tag.id().speaker(),"native_dialogue",text);
    }
    // Only for the existing untagged GUI side-reply path, after the native action is resolved.
    public static boolean rewriteSideReply(ServerPlayer p,UUID id,MutableComponent original,BooleanSupplier stillPartner,Function<MutableComponent,Boolean> send){
        if(!valid(p)||!TEXT_ONLY.contains(p.getUUID())||!stillPartner.getAsBoolean()||PENDING.size()>=128)return false;
        VillagerEntityMCA v=villager(p,id); UUID session=session(p,id);
        if(v==null||session==null||original==null)return false;
        String base=original.getString();if(base.isBlank()||base.length()>400)return false;
        // Native translation keys themselves are not natural text. Don't rewrite a missing server translation.
        if(original.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t&&base.equals(t.getKey()))return false;
        Pending before=PENDING.remove(p.getUUID());
        if(before!=null){finish(p,before,before.original().getString(),false);return false;}
        Pending pending=new Pending(p.getUUID(),id,session,original.copy(),"native_side_reply",stillPartner,send);
        PENDING.put(p.getUUID(),pending);
        try {
            Toi.rewrite(p,v,pending.action(),base).completeOnTimeout(base,2500,TimeUnit.MILLISECONDS)
                .whenComplete((text,error)->p.getServer().execute(()->{
                    if(PENDING.remove(p.getUUID(),pending)) finish(p,pending,error==null?text:base,true);
                }));
            return true;
        } catch(RuntimeException|LinkageError e){PENDING.remove(p.getUUID(),pending);return false;}
    }
    private static void finish(ServerPlayer p,Pending a,String proposed,boolean allowRewrite){
        if(!valid(p))return;
        boolean current=a.session().equals(session(p,a.speaker()))&&villager(p,a.speaker())!=null&&a.stillPartner().getAsBoolean();
        if(!current){p.sendSystemMessage(a.original());return;} // no stale screen replacement
        String base=a.original().getString();
        String text=allowRewrite&&TEXT_ONLY.contains(p.getUUID())&&proposed!=null&&!proposed.isBlank()&&proposed.length()<=400?proposed:base;
        boolean changed=!text.equals(base);
        MutableComponent display=changed?Component.literal(text):a.original().copy();
        UUID nonce=UUID.randomUUID();
        display.withStyle(s->s.withInsertion("hwtoi:"+nonce));
        // Native side-reply is deliberately untagged; don't corrupt Conversations' offer sequence.
        if(a.send().apply(display)) stage(p,nonce,-1,a.speaker(),a.action(),text);
        else p.sendSystemMessage(a.original());
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p){TEXT_ONLY.remove(p.getUUID());PENDING.remove(p.getUUID());RECEIPTS.clearPlayer(p.getUUID());}}
    @SubscribeEvent public static void stop(ServerStoppedEvent e){TEXT_ONLY.clear();PENDING.clear();RECEIPTS.clear();}
}
