package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import java.util.LinkedHashMap;
import java.util.Map;

/** Read-only positional, original Diablo effects. Existing cue phases remain authoritative.
 * SoundSource.PLAYERS respects vanilla's player/master sliders; no music channel or external audio.
 */
public final class CrossReverieSpellAudio {
    private static final int MAX_TRACKS=24, MAX_TOKENS=192;
    private static final boolean DEBUG=Boolean.getBoolean("hearthwright.diablo.audio.debug");
    private static final System.Logger LOG=System.getLogger("hearthwright.diablo.audio");
    private record Token(int caster,int nonce,Page page){}
    private static final class Record {
        int phaseMask;
        long expiry, lastStop=Long.MIN_VALUE;
        Clip charge,release,impact;
        Record(long now){expiry=now+400;}
        void stopAll(){end(charge);end(release);end(impact);}
    }
    private static final Map<Token,Record> TOKENS=new LinkedHashMap<>();
    private static ClientLevel context;
    private static boolean registered;
    private CrossReverieSpellAudio(){}
    public static void register(){
        if(registered)return;
        registered=true;
        NeoForge.EVENT_BUS.addListener(CrossReverieSpellAudio::tick);
    }
    private static void reset(ClientLevel level){
        for(Record r:TOKENS.values())r.stopAll();
        TOKENS.clear();context=level;
    }
    private static void end(Clip clip){if(clip!=null)clip.finish();}
    private static void debug(Token token,String event){
        if(DEBUG)LOG.log(System.Logger.Level.INFO,"diablo-audio "+token.page().id()+" "+event+" caster="+token.caster()+" nonce="+token.nonce());
    }
    private static void tick(ClientTickEvent.Post event){
        ClientLevel level=Minecraft.getInstance().level;
        if(level!=context)reset(level);
        if(level==null)return;
        long now=level.getGameTime();
        TOKENS.entrySet().removeIf(entry->{
            if(entry.getValue().expiry>now)return false;
            entry.getValue().stopAll();return true;
        });
    }
    private static void trim(){
        while(TOKENS.size()>MAX_TOKENS){
            Token key=TOKENS.keySet().iterator().next();TOKENS.remove(key).stopAll();
        }
        int n=0;
        for(Record r:TOKENS.values()){
            if(r.charge!=null&&!r.charge.isStopped())n++;
            if(r.release!=null&&!r.release.isStopped())n++;
            if(r.impact!=null&&!r.impact.isStopped())n++;
        }
        if(n<=MAX_TRACKS)return;
        for(Record r:TOKENS.values()){
            if(n<=MAX_TRACKS)break;
            if(r.charge!=null&&!r.charge.isStopped()){end(r.charge);n--;}
            if(n<=MAX_TRACKS)break;
            if(r.release!=null&&!r.release.isStopped()){end(r.release);n--;}
            if(n<=MAX_TRACKS)break;
            if(r.impact!=null&&!r.impact.isStopped()){end(r.impact);n--;}
        }
    }
    public static void receive(CrossReverieCue cue){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level!=context)reset(mc.level);
        if(mc.level==null||cue.page()==Page.FLIGHT)return;
        Token token=new Token(cue.caster(),cue.nonce(),cue.page());
        long now=mc.level.getGameTime();
        Record r=TOKENS.computeIfAbsent(token,k->new Record(now));
        r.expiry=now+400;
        int phase=cue.phase();
        // First STOP is release/cancellation of gathering. A STOP during flight cancels that flight.
        // A later STOP cancels an active impact tail, and STOP cannot suppress a subsequent valid descent.
        if(phase==CrossReverieCue.STOP){
            if(r.lastStop==now)return;
            r.lastStop=now;
            end(r.charge);
            if((r.phaseMask&(1<<CrossReverieCue.DESCENT))!=0)end(r.release);
            if((r.phaseMask&(1<<CrossReverieCue.IMPACT))!=0)end(r.impact);
            debug(token,"stop");
            return;
        }
        if((r.phaseMask&(1<<phase))!=0)return;
        r.phaseMask|=1<<phase;
        if(phase==CrossReverieCue.CHARGE){
            if((r.phaseMask&((1<<CrossReverieCue.DESCENT)|(1<<CrossReverieCue.IMPACT)))!=0)return;
            r.charge=start(mc,token,cue,"charge",true);
        }else if(phase==CrossReverieCue.DESCENT){
            end(r.charge);
            if((r.phaseMask&(1<<CrossReverieCue.IMPACT))!=0)return;
            r.release=start(mc,token,cue,"release",false);
        }else if(phase==CrossReverieCue.IMPACT){
            end(r.charge);end(r.release);
            r.impact=start(mc,token,cue,"impact",false);
        }
        trim();
    }
    private static Clip start(Minecraft mc,Token token,CrossReverieCue cue,String phase,boolean follows){
        Clip clip=new Clip(mc.level,token,cue,phase,follows);
        // Native audio engine handles distance and volume; never resubmit repeating cue packets.
        mc.getSoundManager().play(clip);
        debug(token,"submitted "+phase);
        return clip;
    }
    private static final class Clip extends AbstractTickableSoundInstance {
        private final ClientLevel level;
        private final Token token;
        private final String phase;
        private final boolean follows;
        private final Vec3 from,to;
        private final long began;
        private final int lifetime, travel;
        private final boolean filmed;
        private boolean loggedActive;
        Clip(ClientLevel level,Token token,CrossReverieCue cue,String phase,boolean follows){
            super(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"diablo_"+token.page().id()+"_"+phase)),SoundSource.PLAYERS,RandomSource.create());
            this.level=level;this.token=token;this.phase=phase;this.follows=follows;
            began=level.getGameTime();
            to=new Vec3(cue.x(),cue.y(),cue.z());
            var caster=level.getEntity(token.caster());
            boolean projectile=switch(token.page()){
                case HEAVENS_FALL, DARK_BULLET, DARK_ARC_SEEK, BLACK_HOLE_ARROW, SHINING_LANCE, DARKNESS_LANCE, FREEZE_ZONE, LIGHTNING_BULLET->true;
                default->false;
            };
            boolean falling=token.page()==Page.WHITE_NOVA;
            from=caster==null?to:caster.position().add(0,token.page()==Page.WHITE_NOVA?1.52:1,0);
            travel=(projectile||falling)?Math.max(1,cue.ticks()):1;
            lifetime=switch(phase){
                case "charge"->Math.max(1,cue.ticks());
                case "release"->Math.max(1,Math.min(cue.ticks(),token.page()==Page.ABYSSAL_THRONE?200:token.page()==Page.WHITE_NOVA?64:token.page()==Page.GRAVITY_ABYSS?144:token.page()==Page.APOCALYPSE_ABYSS?160:token.page()==Page.ANNIHILATION_SPHERE?80:token.page()==Page.MATOI_IZUNA?58:42));
                default->token.page().rapid()?8:token.page()==Page.GRAVITY_ABYSS?130:85;
            };
            Vec3 start=phase.equals("impact")||phase.equals("release")&&travel<=1?to:from;
            x=start.x;y=start.y;z=start.z;
            relative=false;attenuation=SoundInstance.Attenuation.LINEAR;
            // In his film the camera flies far away, even into space, and the sound has to stay with the picture.
            filmed=!phase.equals("charge")&&(CrossReverieCinematics.filming(token.caster(),token.nonce())
                ||token.page()==Page.GRAVITY_ABYSS&&Minecraft.getInstance().player!=null&&Minecraft.getInstance().player.getId()==token.caster()); // its film begins in the middle of the sound
            if(filmed){relative=true;attenuation=SoundInstance.Attenuation.NONE;x=y=z=0;}
            looping=false;delay=0;pitch=token.page()==Page.HEAVENS_FALL?.70f:token.page()==Page.DARK_BULLET?1.35f:token.page()==Page.MATOI_IZUNA?.78f:1f;
            volume=switch(phase){
                case "charge"->token.page().grand?.78f:.68f;
                case "release"->token.page()==Page.HEAVENS_FALL?.62f:token.page()==Page.DARK_BULLET?.42f:token.page()==Page.WHITE_NOVA?.9f:(token.page()==Page.MULTIPLEX_MAGIC||token.page()==Page.GRAVITY_ABYSS)?.90f:token.page().grand?.95f:.86f;
                default->token.page()==Page.HEAVENS_FALL?.88f:token.page()==Page.DARK_BULLET?.58f:token.page()==Page.MATOI_IZUNA?1.15f:token.page()==Page.WHITE_NOVA?1.18f:(token.page()==Page.MULTIPLEX_MAGIC||token.page()==Page.GRAVITY_ABYSS)?1.16f:token.page().grand?1.08f:.96f;
            };
        }
        void finish(){stop();}
        @Override public void tick(){
            Minecraft mc=Minecraft.getInstance();
            long age=level.getGameTime()-began;
            if(mc.level!=level||age<0||age>=lifetime){stop();return;}
            if(DEBUG&&!loggedActive&&mc.getSoundManager().isActive(this)){
                loggedActive=true;debug(token,"active "+phase);
            }
            if(filmed)return;
            if(follows){
                var entity=level.getEntity(token.caster());
                if(entity==null||!entity.isAlive()){stop();return;}
                x=entity.getX();y=entity.getY()+1;z=entity.getZ();
            }else if(phase.equals("release")&&travel>1){
                Vec3 at=from.lerp(to,Math.min(1,age/(double)travel));
                if(token.page()==Page.WHITE_NOVA){
                    double[] p=dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.whiteNovaPath(age,travel,from.x,from.y,from.z,to.x,to.y,to.z);
                    at=new Vec3(p[0],p[1],p[2]);
                }
                x=at.x;y=at.y;z=at.z;
            }
        }
    }
}
