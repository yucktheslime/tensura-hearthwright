package local.hearthwright.client;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.conczin.mca.Config;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.client.gui.InteractScreen;
import net.conczin.mca.network.Network;
import net.conczin.mca.network.c2s.InteractionVillagerMessage;
import net.conczin.mca.network.c2s.InteractionDialogueInitMessage;
import net.conczin.mca.client.tts.SpeechManager;
import dev.otectus.mcaconversations.conversation.*;
import dev.otectus.mcaconversations.compat.mca.McaHandles;
import dev.otectus.mcaconversations.client.attention.SpokenLines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Test-only, actual single-player world and native MCA packet, no fake outcomes. */
@Mod("hearthwright_client_smoke")
public final class ClientSmoke {
    private static final String LINE="dialogue.conversations.hwtoi_native_fixture";
    private int phase,ticks,phaseAt; private String screen="";
    private volatile UUID npc; private volatile int hearts, giftCount=-1, afterHearts;
    private volatile boolean sessionReady, giftChecked, memorySeen, audioSent;
    private volatile UtteranceTag.Id voiceId; private volatile SoundInstance queued;
    private volatile boolean earlyBubble,actualOnset;
    private CompletableFuture<Void> reload;
    public ClientSmoke(){
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::queued);
        NeoForge.EVENT_BUS.addListener(this::onset);
        NeoForge.EVENT_BUS.addListener(this::stream);
    }
    private void next(int n){phase=n;phaseAt=ticks;System.out.println("[HWTOI_WORLD] PHASE "+n);}
    private static void require(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
    private static String type(Object x){return x==null?"none":x.getClass().getName();}
    private VillagerEntityMCA clientNpc(Minecraft mc){if(mc.level==null||npc==null)return null;for(Entity e:mc.level.entitiesForRendering())if(e instanceof VillagerEntityMCA v&&npc.equals(v.getUUID()))return v;return null;}
    private void openNpc(Minecraft mc){var v=clientNpc(mc);if(v!=null&&mc.gameMode!=null){var result=mc.gameMode.interactAt(mc.player,v,new net.minecraft.world.phys.EntityHitResult(v,v.position().add(0,1,0)),InteractionHand.MAIN_HAND);System.out.println("[HWTOI_WORLD] NATIVE_INTERACT_AT result="+result+" distance="+mc.player.distanceTo(v));}}
    private static ServerPlayer player(Minecraft mc){return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());}
    private static VillagerEntityMCA actor(ServerPlayer p,UUID uuid){return (VillagerEntityMCA)p.serverLevel().getEntity(uuid);}
    @SuppressWarnings("unchecked")
    private static List<String> memories(ServerPlayer p,UUID npc){
        try {
            Class<?> cls=Class.forName("dev.yucktheslime.tradeofimmersion.memory.ConversationMemoryStore");
            Object store=cls.getMethod("get").invoke(null);
            return (List<String>)cls.getMethod("recentLines",UUID.class,String.class,int.class).invoke(store,npc,"player:"+p.getUUID(),16);
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    public void tick(ClientTickEvent.Post event){
        Minecraft mc=Minecraft.getInstance(); ticks++;
        String state=type(mc.screen)+" overlay="+type(mc.getOverlay())+" level="+(mc.level!=null);
        if(!state.equals(screen)){screen=state;System.out.println("[HWTOI_WORLD] SCREEN "+state);}
        if(phase==0&&mc.screen instanceof TitleScreen&&mc.getOverlay()==null){
            Config.getInstance().enableOnlineTTS=false;Config.getInstance().launchIntoDestiny=false;
            Config.getInstance().allowDestinyCommandOnce=false;
            require(!SpeechManager.INSTANCE.canPreviewVoiceTone(),"Voice pack enabled before text-only gift");
            CreateWorldScreen.openFresh(mc,mc.screen);next(1);
        } else if(phase==1&&mc.screen instanceof CreateWorldScreen&&mc.getOverlay()==null){
            for(var c:mc.screen.children())if(c instanceof Button b&&b.active&&b.getMessage().getContents() instanceof TranslatableContents t&&t.getKey().equals("selectWorld.create")){
                b.onPress();next(2);break;
            }
        } else if(phase==2&&mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null&&mc.getOverlay()==null&&mc.screen==null){
            next(3);
            mc.getSingleplayerServer().execute(()->{
                ServerPlayer p=player(mc);if(p==null)throw new IllegalStateException("No actual integrated server player");
                var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager"));
                require(type!=null,"Missing actual MCA entity");
                var v=(VillagerEntityMCA)type.create(p.serverLevel());require(v!=null,"Native MCA villager creation failed");
                v.moveTo(p.getX()+2,p.getY(),p.getZ());v.setAge(0);v.setAgeState(AgeState.ADULT);v.setNoAi(true);
                v.setCustomName(Component.literal("Native Review Villager"));require(p.serverLevel().addFreshEntity(v),"Native MCA spawn rejected");
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SWORD));
                hearts=v.getVillagerBrain().getMemoriesForPlayer(p).getHearts();npc=v.getUUID();
                System.out.println("[HWTOI_WORLD] REAL_MCA_SPAWN "+npc+" hearts="+hearts);
            });
        } else if(phase==3&&clientNpc(mc)!=null&&mc.screen==null){openNpc(mc);next(4);}
        else if(phase==4&&mc.screen instanceof InteractScreen){System.out.println("[HWTOI_WORLD] NATIVE_GUI_OPEN");Network.sendToServer(new InteractionDialogueInitMessage(npc));next(5);}
        else if(phase==5&&ticks-phaseAt>=40&&mc.screen instanceof InteractScreen){
            mc.getSingleplayerServer().execute(()->{
                ServerPlayer p=player(mc);sessionReady=ConversationSessions.raw(p.getUUID()).filter(s->npc.equals(s.villagerId())).isPresent();
            });
            if(sessionReady){
                require(!SpeechManager.INSTANCE.canPreviewVoiceTone(),"Native text-only mode not established");
                // This is exactly the packet the native Gift interaction sends. Real native action resolves on server.
                Network.sendToServer(new InteractionVillagerMessage("gift",npc));next(6);
                System.out.println("[HWTOI_WORLD] GIFT_PACKET_SENT_ONCE");
            }
        } else if(phase==6&&ticks-phaseAt>=80){
            mc.getSingleplayerServer().execute(()->{
                ServerPlayer p=player(mc);var v=actor(p,npc);giftCount=p.getMainHandItem().getCount();afterHearts=v.getVillagerBrain().getMemoriesForPlayer(p).getHearts();
                var lines=memories(p,npc);memorySeen=lines.stream().anyMatch(l->l.contains("native_side_reply"));
                giftChecked=giftCount==0&&afterHearts>hearts;
            });
            if(giftChecked&&(memorySeen||ticks-phaseAt>=300)){
                System.out.println("[HWTOI_WORLD] GIFT_NATIVE_OUTCOME inventory="+giftCount+" hearts="+hearts+"->"+afterHearts+" delivered_native_memory="+memorySeen);
                require(mc.screen instanceof InteractScreen,"Native Gift did not retain MCA GUI");
                var repo=mc.getResourcePackRepository();repo.reload();
                String pack=repo.getAvailableIds().stream().filter(i->i.contains("hwtoi-voice-fixture")).findFirst().orElseThrow();
                var selected=new ArrayList<>(repo.getSelectedIds());selected.add(pack);repo.setSelected(selected);
                reload=mc.reloadResourcePacks();next(7);
            }
        } else if(phase==7&&reload!=null&&reload.isDone()&&mc.getOverlay()==null){
            require(!reload.isCompletedExceptionally(),"Voice fixture reload failed");
            require(!Config.getInstance().enableOnlineTTS&&SpeechManager.INSTANCE.canPreviewVoiceTone(),"Native test-only voice pack not active");
            System.out.println("[HWTOI_WORLD] NATIVE_VOICEPACK_LOADED");next(8);
        } else if(phase==8){
            if(!(mc.screen instanceof InteractScreen)){if(mc.screen!=null)mc.setScreen(null);openNpc(mc);return;}
            if(ticks-phaseAt<30)return;
            SpokenLines.forget(npc);
            next(9);
            mc.getSingleplayerServer().execute(()->{
                ServerPlayer p=player(mc);
                require(ConversationSessions.raw(p.getUUID()).filter(s->npc.equals(s.villagerId())).isPresent(),"Native GUI session lost");
                Component tagged=UtteranceStamp.stamp(p,Component.translatable(LINE),UtteranceTag.Kind.NPC_LINE,ConversationSession.Frontend.GUI,npc);
                voiceId=UtteranceTag.read(tagged).orElseThrow();require(npc.equals(voiceId.speaker()),"Wrong tag speaker");
                audioSent=McaHandles.sendDialogueLine(p,tagged,false);require(audioSent,"Native send failed");
                System.out.println("[HWTOI_WORLD] NATIVE_TAGGED_SEND "+voiceId);
            });
        } else if(phase==9&&actualOnset){
            require(!earlyBubble,"Exact native spoken bubble existed before channel play");
            var line=SpokenLines.line(npc).orElse(null);
            if(line!=null&&voiceId!=null&&voiceId.equals(line.id())){
                require(audioSent,"No actual native tagged send");System.out.println("[HWTOI_WORLD] NATIVE_AUDIO_ONSET_BUBBLE_PASS "+voiceId);
                require(memorySeen,"Native Gift outcome verified, but delivered TOI memory was not observed");System.out.println("[HWTOI_WORLD] NATIVE_WORLD_PASS");next(10);
            }
        }
        if(phase>=1&&phase<10&&ticks-phaseAt>1600)throw new IllegalStateException("Fixture timed out phase "+phase+" giftCount="+giftCount+" hearts="+afterHearts+" memory="+memorySeen+" audioSent="+audioSent+" actualOnset="+actualOnset);
    }
    private void queued(PlaySoundEvent e){
        var sound=e.getOriginalSound();
        if(phase==9&&sound.getLocation().getNamespace().equals("mca_voices")&&sound.getLocation().getPath().startsWith(LINE)){
            queued=sound;earlyBubble=SpokenLines.line(npc).filter(l->voiceId!=null&&voiceId.equals(l.id())).isPresent();
            System.out.println("[HWTOI_WORLD] SOUND_ENQUEUED exactObject="+System.identityHashCode(sound)+" earlyBubble="+earlyBubble);
        }
    }
    private void onset(PlaySoundSourceEvent e){played(e.getSound());}
    private void stream(PlayStreamingSourceEvent e){played(e.getSound());}
    private void played(SoundInstance sound){
        if(queued==sound){actualOnset=true;System.out.println("[HWTOI_WORLD] ACTUAL_CHANNEL_PLAY exactObject="+System.identityHashCode(sound));}
    }
}
