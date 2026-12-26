package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.*;

/** Targeted, bounded editor-only data; no entity attachment sync. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,bus=EventBusSubscriber.Bus.MOD)
public record AllegianceEditorPayload(UUID target,UUID request,UUID token,boolean allowed,boolean changed,
        String current,String rank,boolean owner,List<Row> rows) implements CustomPacketPayload {
    public record Row(String id,String name,int state){}
    public static final UUID NONE=new UUID(0,0);
    public static final Type<AllegianceEditorPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"allegiance_editor"));
    public static final StreamCodec<RegistryFriendlyByteBuf,AllegianceEditorPayload> CODEC=StreamCodec.of((b,p)->{
        b.writeUUID(p.target);b.writeUUID(p.request);b.writeUUID(p.token);b.writeBoolean(p.allowed);b.writeBoolean(p.changed);
        b.writeUtf(p.current,80);b.writeUtf(p.rank,16);b.writeBoolean(p.owner);b.writeVarInt(p.rows.size());
        for(Row r:p.rows){b.writeUtf(r.id,80);b.writeUtf(r.name,128);b.writeVarInt(r.state);}
    },b->{
        UUID target=b.readUUID(),request=b.readUUID(),token=b.readUUID();boolean allowed=b.readBoolean(),changed=b.readBoolean();
        String current=b.readUtf(80),rank=b.readUtf(16);boolean owner=b.readBoolean();int count=b.readVarInt();
        if(count<0||count>FactionLedger.MAX_FACTIONS)throw new IllegalArgumentException("Invalid faction rows");
        List<Row> rows=new ArrayList<>();for(int i=0;i<count;i++)rows.add(new Row(b.readUtf(80),b.readUtf(128),b.readVarInt()));
        return new AllegianceEditorPayload(target,request,token,allowed,changed,current,rank,owner,List.copyOf(rows));
    });
    @Override public Type<AllegianceEditorPayload> type(){return TYPE;}
    public record Ask(UUID target,UUID request,UUID token,String action,String faction,String rank) implements CustomPacketPayload {
        public static final Type<Ask> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"allegiance_editor_ask"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Ask> CODEC=StreamCodec.of((b,p)->{
            b.writeUUID(p.target);b.writeUUID(p.request);b.writeUUID(p.token);b.writeUtf(p.action,12);b.writeUtf(p.faction,80);b.writeUtf(p.rank,16);
        },b->new Ask(b.readUUID(),b.readUUID(),b.readUUID(),b.readUtf(12),b.readUtf(80),b.readUtf(16)));
        @Override public Type<Ask> type(){return TYPE;}
    }
    private record Session(UUID target,UUID request,UUID token,long expires,String state){}
    private static final Map<MinecraftServer,Map<UUID,Session>> SESSIONS=new WeakHashMap<>();
    private static final long TTL=1200;
    private static AllegianceEditorPayload denied(Ask a){return new AllegianceEditorPayload(a.target,a.request,NONE,false,false,"","",false,List.of());}
    private static String state(FactionLedger ledger,UUID id){return ledger.affiliation(id).orElse("")+"|"+ledger.member(id).map(m->m.rank().getSerializedName()).orElse("")+"|"+ledger.owner(id).isPresent();}
    /** Exactly the same handler used by packets and runtime probes; no transport in this method. */
    public static AllegianceEditorPayload handle(ServerPlayer p,Ask a){
        if(p==null||a==null)return null;
        var sessions=SESSIONS.computeIfAbsent(p.getServer(),s->new HashMap<>());
        long now=p.getServer().overworld().getGameTime();sessions.values().removeIf(s->s.expires<=now);
        Session previous=sessions.get(p.getUUID());
        if("close".equals(a.action)){
            if(previous!=null&&previous.target.equals(a.target)&&previous.request.equals(a.request))sessions.remove(p.getUUID());
            return null;
        }
        var access=HiddenFactionService.editorLedger(p,a.target);
        if(access.isEmpty()){sessions.remove(p.getUUID());return denied(a);}
        boolean open="open".equals(a.action);boolean changed=false;
        if(!open){
            if(previous==null||!previous.target.equals(a.target)||!previous.request.equals(a.request)||!previous.token.equals(a.token))return denied(a);
            sessions.remove(p.getUUID()); // one use, cannot replay a mutation
            if(!previous.state.equals(state(access.get(),a.target)))return denied(a);
            if(!Set.of("join","leave","claim").contains(a.action))return denied(a);
            changed=HiddenFactionService.editor(p,a.target,a.action,a.faction,a.rank);
            access=HiddenFactionService.editorLedger(p,a.target);
            if(access.isEmpty())return denied(a);
        } else if(!a.token.equals(NONE))return denied(a);
        if(!sessions.containsKey(p.getUUID())&&sessions.size()>=256)return denied(a);
        UUID token=UUID.randomUUID();sessions.put(p.getUUID(),new Session(a.target,a.request,token,now+TTL,state(access.get(),a.target)));
        var ledger=access.get();var member=ledger.member(a.target);var owner=ledger.owner(a.target);
        List<Row> rows=ledger.factions().stream().sorted(Comparator.comparing(FactionLedger.Faction::id))
            .map(x->new Row(x.id(),x.name(),x.fallen()?2:x.owner()==null?0:1)).toList();
        return new AllegianceEditorPayload(a.target,a.request,token,true,changed,ledger.affiliation(a.target).orElse(""),
            member.map(m->m.rank().getSerializedName()).orElse(owner.isPresent()?"general":"none"),owner.isPresent(),rows);
    }
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event){
        var to=event.registrar("1");
        to.playToClient(TYPE,CODEC,(payload,context)->context.enqueueWork(()->dev.yucktheslime.tensurahearthwright.client.mcaeditor.AllegiancePage.receive(payload)));
        to.playToServer(Ask.TYPE,Ask.CODEC,(payload,context)->context.enqueueWork(()->{
            if(context.player() instanceof ServerPlayer p){var result=handle(p,payload);if(result!=null)PacketDistributor.sendToPlayer(p,result);}
        }));
    }
}
