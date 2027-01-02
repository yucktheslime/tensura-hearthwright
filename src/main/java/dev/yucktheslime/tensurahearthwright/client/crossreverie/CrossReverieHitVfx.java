package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import com.mojang.logging.LogUtils;
import dev.yucktheslime.tensurahearthwright.client.shadow.DiabloFluidRenderer;
import dev.yucktheslime.tensurahearthwright.client.shadow.DiabloHitScenes;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieHitCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import java.util.*;

/** Bounded, local-only observed target reactions. Native health/status/movement are never changed.
 * Recent keys stop duplicate client cues. Entity UUID prevents attaching to recycled IDs. */
public final class CrossReverieHitVfx {
    private CrossReverieHitVfx(){}
    private static final int MAX_ACTIVE=32,MAX_SEEN=128,MAX_DRAW=8;
    private record Key(int caster,int nonce,UUID target,boolean defeat){}
    private static final class Active {
        final CrossReverieHitCue cue;final long start;Vec3 last;boolean logged,sawCold;
        Active(CrossReverieHitCue cue,long start){this.cue=cue;this.start=start;last=new Vec3(cue.x(),cue.y(),cue.z());}
    }
    private static final Map<Key,Active> ACTIVE=new LinkedHashMap<>();
    private static final Map<Key,Long> SEEN=new LinkedHashMap<>();
    private static ClientLevel level;
    private static long previousTime=Long.MIN_VALUE;
    private static void reset(ClientLevel l){level=l;ACTIVE.clear();SEEN.clear();previousTime=Long.MIN_VALUE;}
    private static void prune(ClientLevel l,long time){
        // A small backwards correction of the client clock must not wipe the live wounds of Multiplex or Gravity Abyss.
        if(l==level&&time<previousTime&&previousTime-time<=20&&ACTIVE.values().stream().anyMatch(a->dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.abyssChain(a.cue.page())))return;
        if(l!=level||time<previousTime)reset(l);
        previousTime=time;
        SEEN.entrySet().removeIf(e->time-e.getValue()>Math.max(160,DiabloHitScenes.life(dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.GRAVITY_ABYSS)));
        ACTIVE.entrySet().removeIf(e->time-e.getValue().start>=DiabloHitScenes.life(e.getValue().cue.page(),e.getValue().cue.coldTicks()));
    }
    public static void receive(CrossReverieHitCue cue){
        var l=Minecraft.getInstance().level;if(l==null||cue==null)return;
        long now=l.getGameTime();prune(l,now);
        var key=new Key(cue.caster(),cue.nonce(),cue.uuid(),!cue.survived());
        if(cue.survived()&&SEEN.containsKey(new Key(cue.caster(),cue.nonce(),cue.uuid(),true)))return;
        if(!cue.survived())ACTIVE.remove(new Key(cue.caster(),cue.nonce(),cue.uuid(),false));
        if(SEEN.containsKey(key))return;
        SEEN.put(key,now);while(SEEN.size()>MAX_SEEN)SEEN.remove(SEEN.keySet().iterator().next());
        ACTIVE.put(key,new Active(cue,now));while(ACTIVE.size()>MAX_ACTIVE)ACTIVE.remove(ACTIVE.keySet().iterator().next());
    }
    /** Live body centers of the surviving enemies one gravity-chain beam hit. */
    public static double[][] chainVictims(int caster,int nonce,float partial){
        var l=Minecraft.getInstance().level;if(l==null||l!=level)return new double[0][];
        List<double[]> out=new ArrayList<>();
        for(Active a:ACTIVE.values()){
            if(a.cue.caster()!=caster||a.cue.nonce()!=nonce||!a.cue.survived()||!dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.abyssChain(a.cue.page()))continue;
            var e=l.getEntity(a.cue.target());
            if(!(e instanceof LivingEntity v)||!v.isAlive()||!a.cue.uuid().equals(v.getUUID()))continue;
            Vec3 at=v.getPosition(partial);
            out.add(new double[]{at.x,at.y+v.getBbHeight()*.5,at.z});
            if(out.size()==8)break;
        }
        return out.toArray(new double[0][]);
    }
    public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();var l=mc.level;if(l==null){reset(null);return;}
        long now=l.getGameTime();prune(l,now);
        if(ACTIVE.isEmpty())return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);Vec3 cam=event.getCamera().getPosition();
        ArrayList<Active> draw=new ArrayList<>();
        var it=ACTIVE.values().iterator();
        while(it.hasNext()){
            Active a=it.next();
            var e=l.getEntity(a.cue.target());
            boolean abyss=dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.abyssChain(a.cue.page());
            // Long wound belongs only to the actual surviving entity. Stop if it dies,
            // unloads or its network ID was reused; never leave a stationary ghost.
            if(abyss&&a.cue.survived()&&(!(e instanceof LivingEntity living)||!living.isAlive()||!a.cue.uuid().equals(living.getUUID()))){it.remove();continue;}
            if(e instanceof LivingEntity victim&&a.cue.uuid().equals(victim.getUUID())&&victim.isAlive()){
                int cold=a.cue.coldTicks();
                if(cold>0||cold< -1){
                    var effect=victim.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    int amplifier=cold<0?1:a.cue.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.FREEZE_ZONE?3:6;
                    boolean active=effect!=null&&effect.getAmplifier()>=amplifier;
                    if(active)a.sawCold=true;
                    else if(a.sawCold){it.remove();continue;} // native cure/early escape
                }
                Vec3 at=victim.getPosition(partial);
                if(abyss||at.distanceToSqr(new Vec3(a.cue.x(),a.cue.y(),a.cue.z()))<32*32)a.last=at;
            }
            if(cam.distanceToSqr(a.last)<96*96)draw.add(a);
        }
        draw.sort(Comparator.comparingDouble(a->a.last.distanceToSqr(cam)));
        for(int i=0;i<Math.min(MAX_DRAW,draw.size());i++){
            Active a=draw.get(i);
            int quads=DiabloFluidRenderer.drawHit(event,a.cue,now-a.start+partial,a.last);
            if(quads>0&&!a.logged){
                a.logged=true;
                if(Boolean.getBoolean("hearthwright.diablo.hit.debug"))LogUtils.getLogger().info("diablo-hit {} rendered victim={} survived={} quads={}",a.cue.page().id(),a.cue.target(),a.cue.survived(),quads);
            }
        }
    }
}

