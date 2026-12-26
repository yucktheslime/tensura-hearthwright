package local.hearthwright.compat.nativebridge;
import java.util.*;
import java.util.function.Supplier;
import dev.otectus.mcaconversations.McaConversationsConfig;
import dev.otectus.mcaconversations.conversation.UtteranceTag;
import dev.otectus.mcaconversations.client.ClientPresentation;
import net.conczin.mca.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;

/** Exact managed GUI voice-pack only. Native provider and native sound instance unchanged. */
@EventBusSubscriber(modid=Addon.ID,value=Dist.CLIENT)
public final class NativeAudio {
    record Key(UUID identity,long seq,UUID speaker){}
    static final class Scope {
        final Key key; final UtteranceTag.Id id; final Component component; boolean deferred,captured;
        Scope(Key k,UtteranceTag.Id i,Component c){key=k;id=i;component=c;}
        Key key(){return key;} UtteranceTag.Id id(){return id;} Component component(){return component;}
    }
    record Pending(Scope scope,long deadline){}
    private static final LinkedHashMap<Key,Long> PLANS=new LinkedHashMap<>();
    private static final IdentityHashMap<SoundInstance,Pending> SOUNDS=new IdentityHashMap<>();
    private static final LinkedHashMap<Key,Long> COMPLETED=new LinkedHashMap<>();
    private static final ThreadLocal<Scope> CURRENT=new ThreadLocal<>();
    private static long tick;
    private static boolean replaying;
    public static void plan(UUID identity,long seq,UUID speaker){
        Key k=new Key(identity,seq,speaker);
        if(!COMPLETED.containsKey(k)){PLANS.put(k,tick+100);while(PLANS.size()>128)PLANS.remove(PLANS.keySet().iterator().next());}
    }
    private static Key key(UtteranceTag.Id id){return new Key(id.identity(),id.seq(),id.speaker());}
    public static <T> T scope(Component text,UUID speaker,Supplier<T> action){
        var id=UtteranceTag.read(text).orElse(null);
        if(id==null||id.kind()!=UtteranceTag.Kind.NPC_LINE||!speaker.equals(id.speaker())||!McaConversationsConfig.spokenLineBubbles()||Config.getInstance().enableOnlineTTS||!net.conczin.mca.client.tts.SpeechManager.INSTANCE.canPreviewVoiceTone())return action.get();
        Key k=key(id);
        if(PLANS.remove(k)==null||COMPLETED.containsKey(k))return action.get();
        Scope previous=CURRENT.get(), current=new Scope(k,id,text.copy()); CURRENT.set(current);
        try{return action.get();}finally{if(previous==null)CURRENT.remove();else CURRENT.set(previous);if(current.deferred&&!current.captured)show(current);}
    }
    // Runs within the exact native invocation; no async filename or speaker-only correlation.
    public static void nativeSound(SoundInstance sound,UUID speaker){
        Scope s=CURRENT.get();
        if(s==null||!s.key().speaker().equals(speaker)||Config.getInstance().enableOnlineTTS||!McaConversationsConfig.spokenLineBubbles()||SOUNDS.size()>=32)return;
        s.captured=true;SOUNDS.put(sound,new Pending(s,tick+100));
    }
    // Only the exact captured utterance, never another speaker line; GUI display itself remains untouched.
    public static boolean delay(UtteranceTag.Id id){
        if(id==null||replaying)return false;
        Key k=key(id);
        Scope current=CURRENT.get(); if(current!=null&&current.key().equals(k)){current.deferred=true;return true;}
        return SOUNDS.values().stream().anyMatch(v->v.scope().key().equals(k));
    }
    @SubscribeEvent public static void sound(PlaySoundSourceEvent e){onset(e.getSound());}
    @SubscribeEvent public static void stream(PlayStreamingSourceEvent e){onset(e.getSound());}
    private static void onset(SoundInstance sound){Minecraft.getInstance().execute(()->{
        Pending pending=SOUNDS.remove(sound);
        if(pending!=null)show(pending.scope());
    });}
    private static void show(Scope s){
        if(COMPLETED.putIfAbsent(s.key(),tick+200)!=null)return;
        while(COMPLETED.size()>128)COMPLETED.remove(COMPLETED.keySet().iterator().next());
        if(!McaConversationsConfig.spokenLineBubbles()||Minecraft.getInstance().level==null)return;
        replaying=true;try{ClientPresentation.spokenLine(s.id(),s.component());}finally{replaying=false;}
    }
    public static void tick(){
        tick++;PLANS.values().removeIf(x->x<tick);COMPLETED.values().removeIf(x->x<tick);
        // No onset: text-only fallback when native channel did not begin within the bound.
        List<Scope> expired=new ArrayList<>();
        SOUNDS.values().removeIf(v->{if(v.deadline()>=tick)return false;expired.add(v.scope());return true;});
        expired.forEach(NativeAudio::show);
    }
    public static void clear(){PLANS.clear();SOUNDS.clear();COMPLETED.clear();CURRENT.remove();replaying=false;tick=0;}
}
