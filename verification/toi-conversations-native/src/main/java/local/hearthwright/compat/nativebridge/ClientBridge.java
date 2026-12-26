package local.hearthwright.compat.nativebridge;
import java.util.*;
import dev.otectus.mcaconversations.conversation.UtteranceTag;
import dev.otectus.mcaconversations.client.dialogue.ClientUtteranceLedger;
import net.conczin.mca.client.tts.SpeechManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid=Addon.ID,value=Dist.CLIENT)
public final class ClientBridge {
    record Key(UUID identity,long seq,UUID speaker){}
    private static final LinkedHashMap<Key,Long> MARKED=new LinkedHashMap<>(),DISPLAYED=new LinkedHashMap<>();
    private static Boolean mode;
    private static long tick;
    private static void remember(Map<Key,Long> m,Key k){
        m.put(k,tick+100);
        while(m.size()>128)m.remove(m.keySet().iterator().next());
    }
    public static void receive(Wire.Packet packet){
        if(Minecraft.getInstance().player==null)return;
        if(packet.kind()==4){NativeAudio.plan(packet.identity(),packet.seq(),packet.speaker());return;}
        if(packet.kind()!=3)return;
        Key k=new Key(packet.identity(),packet.seq(),packet.speaker());
        remember(MARKED,k);
        if(k.seq()>=0){
            var id=new UtteranceTag.Id(k.identity(),k.seq(),UtteranceTag.Kind.NPC_LINE,k.speaker());
            if(ClientUtteranceLedger.get().entry(id).filter(e->e.seenBy(ClientUtteranceLedger.Surface.SCREEN)).isPresent())remember(DISPLAYED,k);
        }
        ack(k);
    }
    public static void displayed(UtteranceTag.Id id,ClientUtteranceLedger.Surface surface){
        if(id==null||surface!=ClientUtteranceLedger.Surface.SCREEN||id.kind()!=UtteranceTag.Kind.NPC_LINE||id.speaker()==null)return;
        Key k=new Key(id.identity(),id.seq(),id.speaker());remember(DISPLAYED,k);ack(k);
    }
    public static void sideDisplayed(UUID speaker,Component component){
        if(speaker==null||component==null)return;
        String i=component.getStyle().getInsertion();
        if(i==null||!i.startsWith("hwtoi:"))return;
        try{Key k=new Key(UUID.fromString(i.substring(6)),-1,speaker);remember(DISPLAYED,k);ack(k);}catch(IllegalArgumentException ignored){}
    }
    private static void ack(Key k){
        if(!MARKED.containsKey(k)||!DISPLAYED.containsKey(k))return;
        MARKED.remove(k);DISPLAYED.remove(k);
        PacketDistributor.sendToServer(new Wire.Packet(2,k.identity(),k.seq(),k.speaker()));
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        Minecraft mc=Minecraft.getInstance();if(mc.player==null)return;
        tick++;NativeAudio.tick();MARKED.values().removeIf(v->v<tick);DISPLAYED.values().removeIf(v->v<tick);
        // No alternate voice provider. If native online or voice-pack TTS is possible, leave native text/speech untouched.
        if(mode!=null&&tick%20!=0)return;
        boolean textOnly;
        try{textOnly=!net.conczin.mca.Config.getInstance().enableOnlineTTS&&!SpeechManager.INSTANCE.canPreviewVoiceTone();}catch(RuntimeException|LinkageError ex){textOnly=false;}
        if(mode==null||mode!=textOnly){mode=textOnly;PacketDistributor.sendToServer(new Wire.Packet(textOnly?1:0,Wire.ZERO,0,Wire.ZERO));}
    }
    @SubscribeEvent public static void clone(ClientPlayerNetworkEvent.Clone e){MARKED.clear();DISPLAYED.clear();NativeAudio.clear();mode=null;tick=0;}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){MARKED.clear();DISPLAYED.clear();NativeAudio.clear();mode=null;tick=0;}
}
