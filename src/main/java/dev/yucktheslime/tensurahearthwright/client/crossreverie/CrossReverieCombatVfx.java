package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.client.shadow.DiabloFluidScenes;
import dev.yucktheslime.tensurahearthwright.client.shadow.DiabloFluidRenderer;
import dev.yucktheslime.tensurahearthwright.client.shadow.FreeziaFrostSurface;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import java.util.*;

/**
 * Packet-driven, flat spectral seals. Each of the thirteen native combat pages has its own
 * texture and animation profile. This only renders cues; projectile travel, target
 * selection, resource use, and damage remain entirely server owned.
 */
public final class CrossReverieCombatVfx {
    private CrossReverieCombatVfx(){}
    private record Key(int caster,int nonce){}
    private record Active(CrossReverieCue cue,ClientLevel level,long start,Vec3 origin,Vec3 direction,List<FreeziaFrostSurface.Face> frost){}
    private record Profile(float charge,float impact,float spin,float lift,boolean doubleSeal){}
    private static final Map<Key,Active> ACTIVE=new LinkedHashMap<>();
    private static final Map<Page,Profile> PROFILE=Map.ofEntries(
        Map.entry(Page.LIGHTNING_BULLET,new Profile(1.25f,1.5f,0f,0f,false)),
        Map.entry(Page.AERO_SHREDDER,new Profile(3f,10f,0f,0f,false)),
        Map.entry(Page.MAGIC_MINE,new Profile(1.3f,3.5f,0f,0f,false)),
        Map.entry(Page.FREEZE_ZONE,new Profile(.68f,.9f,0f,0f,false)),
        Map.entry(Page.CROSS_BLIZZARD,new Profile(1.8f,16f,0f,0f,false)),
        Map.entry(Page.MULTIPLEX_MAGIC,new Profile(2.7f,8f,0f,0f,false)),
        Map.entry(Page.MATOI_IZUNA,new Profile(2.4f,5f,0f,0f,false)),
        Map.entry(Page.HEAVENS_FALL,       new Profile(.48f,.56f, 0f,.0f,false)),
        Map.entry(Page.DARK_BULLET,         new Profile(.35f,.42f, 0f,.0f,false)),
        Map.entry(Page.DARK_ARC_SEEK,       new Profile(1.10f,1.5f, 6.0f,.0f,false)),
        Map.entry(Page.BLACK_HOLE_ARROW,    new Profile(1.45f,3.0f,-5.5f,.2f,true)),
        Map.entry(Page.ABSOLUTE_ZERO,       new Profile(1.80f,5.5f, .55f,.0f,true)),
        Map.entry(Page.FLARE_BURST,         new Profile(1.75f,5.0f, 3.4f,.4f,true)),
        Map.entry(Page.GRAVITY_ABYSS,       new Profile(2.7f,8f,0f,0f,false)),
        Map.entry(Page.BLACK_WELL,          new Profile(2.20f,8.0f,-3.2f,.3f,true)),
        Map.entry(Page.WHITE_NOVA,         new Profile(3.10f,12.f, .65f,.6f,true)),
        Map.entry(Page.SHINING_LANCE,      new Profile(1.55f,2.3f, 1.1f,.0f,false)),
        Map.entry(Page.DARKNESS_LANCE,     new Profile(1.65f,2.8f,-1.3f,.0f,false)),
        Map.entry(Page.ANNIHILATION_SPHERE,new Profile(2.45f,4.5f,-2.2f,.35f,true)),
        Map.entry(Page.INFINITY_DETONATION,new Profile(2.60f,10.f, 1.8f,.5f,true)),
        Map.entry(Page.DARK_PRESS,         new Profile(1.65f,3.2f,-2.4f,.45f,true)),
        Map.entry(Page.NARAKU,             new Profile(2.10f,4.0f,-1.7f,.6f,true)),
        Map.entry(Page.APOCALYPSE_ABYSS,   new Profile(2.90f,9.5f,  .9f,.8f,true)),
        Map.entry(Page.FLIGHT,            new Profile(1.3f,1.3f, 0f,0f,false)),
        Map.entry(Page.ABYSSAL_THRONE,    new Profile(3.0f,12f,   .5f,.5f,true))
    );
    private static final class GateArrows{final Vec3 from;final List<Integer> ids=new ArrayList<>();final List<Vec3> last=new ArrayList<>();GateArrows(Vec3 from){this.from=from;}}
    private static final Map<Key,GateArrows> GATE_ARROWS=new LinkedHashMap<>();
    public static boolean isGateArrow(CrossReverieCue c){return c.page()==Page.DARK_ARC_SEEK&&c.phase()==CrossReverieCue.IMPACT&&c.radius()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.GATE_ARROW_COPY;}
    /** Visual-only flight of the Black Hole Arrow copies made by the Dark Arc Seek gate. */
    public static boolean gateArrow(CrossReverieCue cue){
        if(!isGateArrow(cue))return false;
        ClientLevel level=Minecraft.getInstance().level;if(level==null)return true;
        Key key=new Key(cue.caster(),cue.nonce());
        var e=level.getEntity((int)cue.x());if(e==null)return true;
        Active current=ACTIVE.get(key);
        GateArrows arrows=GATE_ARROWS.get(key);
        if(arrows==null||current==null||!isGateArrow(current.cue())){
            Vec3 from=null;
            for(Active a:ACTIVE.values())if(a.level()==level&&a.cue().caster()==cue.caster()&&a.cue().page()==Page.DARK_ARC_SEEK&&a.cue().phase()==CrossReverieCue.DESCENT)from=new Vec3(a.cue().x(),a.cue().y(),a.cue().z());
            var actor=level.getEntity(cue.caster());
            if(from==null&&actor!=null)from=actor.getEyePosition().add(actor.getLookAngle().multiply(1,0,1).normalize().scale(4));
            if(from==null)return true;
            arrows=new GateArrows(from);GATE_ARROWS.put(key,arrows);
            Vec3 origin=actor==null?from:actor.position().add(0,actor.getBbHeight()*.72,0);
            ACTIVE.put(key,new Active(cue,level,level.getGameTime(),origin,actor==null?new Vec3(0,0,1):actor.getLookAngle(),List.of()));
            while(GATE_ARROWS.size()>16)GATE_ARROWS.remove(GATE_ARROWS.keySet().iterator().next());
            while(ACTIVE.size()>24)ACTIVE.remove(ACTIVE.keySet().iterator().next());
        }
        if(arrows.ids.size()<5){arrows.ids.add(e.getId());arrows.last.add(e.position().add(0,e.getBbHeight()*.5,0));}
        return true;
    }
    /** Start point, then one current end point per Black Hole Arrow copy. */
    public static double[][] gateArrows(CrossReverieCue cue,float partial){
        if(!isGateArrow(cue))return null;
        GateArrows arrows=GATE_ARROWS.get(new Key(cue.caster(),cue.nonce()));ClientLevel level=Minecraft.getInstance().level;
        if(arrows==null||level==null)return null;
        double[][] out=new double[arrows.ids.size()+1][];
        out[0]=new double[]{arrows.from.x,arrows.from.y,arrows.from.z};
        for(int i=0;i<arrows.ids.size();i++){
            var e=level.getEntity(arrows.ids.get(i));
            if(e!=null)arrows.last.set(i,e.getPosition(partial).add(0,e.getBbHeight()*.5,0));
            Vec3 v=arrows.last.get(i);out[i+1]=new double[]{v.x,v.y,v.z};
        }
        return out;
    }
    private record Stone(CrossReverieCue cue,ClientLevel level,long first,long last){}
    private static final Map<Integer,Stone> STONES=new LinkedHashMap<>();
    private static final Map<Key,Long> LADDER=new LinkedHashMap<>();
    /** Whether this cast was charged on the Dark Arc Seek hold ladder. */
    public static boolean ladderRelease(int caster,int nonce){return LADDER.containsKey(new Key(caster,nonce));}
    private static final class Copies{
        final double[][] at;final long split;final boolean virtual;final int[] ids;final boolean[] done;final List<List<Vec3>> trails=new ArrayList<>();long sampled=-1;
        Copies(int max,long split,boolean virtual){at=new double[max][];this.split=split;this.virtual=virtual;ids=new int[max];Arrays.fill(ids,-1);done=new boolean[max];for(int i=0;i<max;i++)trails.add(new ArrayList<>());}
    }
    private static final Map<Key,Copies> COPIES=new LinkedHashMap<>();
    /** Stores a Multiplex Magic split or copy position; such cues are never drawn on their own. */
    public static boolean copyCue(CrossReverieCue cue){
        if(cue.page()!=Page.MULTIPLEX_MAGIC||cue.phase()!=CrossReverieCue.DESCENT||cue.ticks()!=0)return false;
        ClientLevel level=Minecraft.getInstance().level;
        if(level==null)return true;
        int r=(int)cue.radius(),max=dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.MULTIPLEX_MAX_COPIES;
        Key k=new Key(cue.caster(),cue.nonce());
        if(r==10||r==11){COPIES.put(k,new Copies(max,level.getGameTime(),r==11));while(COPIES.size()>16)COPIES.remove(COPIES.keySet().iterator().next());return true;}
        Copies list=COPIES.get(k);
        if(list==null)return true;
        if(r>=1&&r<=max)list.at[r-1]=new double[]{cue.x(),cue.y(),cue.z()};
        else if(r>=20&&r<20+max)list.ids[r-20]=(int)cue.x();
        else if(r>=30&&r<30+max)list.done[r-30]=true;
        return true;
    }
    public static double[][] copies(int caster,int nonce){
        Copies list=COPIES.get(new Key(caster,nonce));
        if(list==null)return new double[0][];
        return java.util.Arrays.stream(list.at).filter(java.util.Objects::nonNull).toArray(double[][]::new);
    }
    public static boolean virtualCopies(int caster,int nonce){Copies list=COPIES.get(new Key(caster,nonce));return list!=null&&list.virtual;}
    /** Ticks since the portal split, or -1 before it has. */
    public static double sinceSplit(int caster,int nonce,float partial){
        Copies list=COPIES.get(new Key(caster,nonce));ClientLevel level=Minecraft.getInstance().level;
        return list==null||level==null?-1:Math.max(0,level.getGameTime()-list.split+partial);
    }
    /** Live cloned projectiles, each as {head, then older trail points}. */
    public static double[][][] liveCopies(int caster,int nonce,float partial){
        Copies list=COPIES.get(new Key(caster,nonce));ClientLevel level=Minecraft.getInstance().level;
        if(list==null||level==null||list.virtual)return new double[0][][];
        long now=level.getGameTime();boolean sample=now!=list.sampled;list.sampled=now;
        List<double[][]> out=new ArrayList<>();
        for(int i=0;i<list.ids.length;i++){
            if(list.ids[i]<0||list.done[i])continue;
            var e=level.getEntity(list.ids[i]);
            if(e==null||e.isRemoved())continue;
            List<Vec3> trail=list.trails.get(i);
            if(sample){trail.add(0,e.position().add(0,e.getBbHeight()*.5,0));if(trail.size()>8)trail.remove(trail.size()-1);}
            Vec3 head=e.getPosition(partial).add(0,e.getBbHeight()*.5,0);
            Vec3 motion=e.position().subtract(e.xo,e.yo,e.zo);
            if(motion.lengthSqr()<1e-6&&list.at[i]!=null)motion=new Vec3(list.at[i][0],list.at[i][1],list.at[i][2]).subtract(head);
            if(motion.lengthSqr()<1e-6)motion=new Vec3(0,0,1);
            List<double[]> pts=new ArrayList<>();
            pts.add(new double[]{head.x,head.y,head.z});
            Vec3 back=head.subtract(motion.normalize());
            pts.add(new double[]{back.x,back.y,back.z});
            Vec3 last=head;
            for(Vec3 v:trail){
                if(v.distanceToSqr(last)<.04||v.subtract(head).dot(motion)>0)continue;
                pts.add(new double[]{v.x,v.y,v.z});last=v;
            }
            out.add(pts.toArray(new double[0][]));
        }
        return out.toArray(new double[0][][]);
    }
    /** The open portal cue of this cast, for the post-split film. */
    public static Vec3 portalFeet(int caster,int nonce){
        Active a=ACTIVE.get(new Key(caster,nonce));
        if(a==null||a.cue().page()!=Page.MULTIPLEX_MAGIC)return null;
        var actor=a.level().getEntity(caster);
        return actor==null?null:a.origin().subtract(0,actor.getBbHeight()*.72,0);
    }
    public static void receive(CrossReverieCue cue){
        ClientLevel here=Minecraft.getInstance().level;
        if(here!=null&&cue.page()==Page.DARK_ARC_SEEK&&cue.phase()==CrossReverieCue.CHARGE){
            long now=here.getGameTime();
            LADDER.values().removeIf(at->now-at>600||now<at);
            LADDER.put(new Key(cue.caster(),cue.nonce()),now);
        }
        if(here!=null&&cue.page()==Page.HEAVENS_FALL&&cue.phase()==CrossReverieCue.DESCENT){
            long now=here.getGameTime();Stone old=STONES.get(cue.caster());
            STONES.put(cue.caster(),new Stone(cue,here,old!=null&&old.level()==here&&now-old.last()<20?old.first():now,now));
        }
        ClientLevel level=Minecraft.getInstance().level;
        if(level==null){ACTIVE.clear();return;}
        Key key=new Key(cue.caster(),cue.nonce());
        if(cue.phase()==CrossReverieCue.STOP){ACTIVE.remove(key);return;}
        if(!PROFILE.containsKey(cue.page()))return;
        ACTIVE.entrySet().removeIf(entry->entry.getKey().caster()==cue.caster()&&!entry.getKey().equals(key)&&entry.getValue().cue().page()!=Page.MAGIC_MINE&&cue.page()!=Page.MAGIC_MINE&&!(entry.getValue().cue().phase()==CrossReverieCue.DESCENT&&(entry.getValue().cue().page()==Page.DARK_ARC_SEEK||entry.getValue().cue().page()==Page.BLACK_WELL||entry.getValue().cue().page()==Page.MULTIPLEX_MAGIC)));
        var actor=level.getEntity(cue.caster());
        Vec3 origin=actor==null?new Vec3(cue.x(),cue.y(),cue.z()):actor.position().add(0,actor.getBbHeight()*.72,0);
        Active prior=ACTIVE.get(key);
        if(cue.page()==Page.MULTIPLEX_MAGIC&&cue.phase()==CrossReverieCue.IMPACT&&prior!=null&&prior.cue().phase()==CrossReverieCue.DESCENT)origin=prior.origin();
        Vec3 rawDirection=actor==null?new Vec3(0,0,1):actor.getLookAngle();
        Vec3 direction=cue.page()==Page.DARK_ARC_SEEK&&cue.phase()==CrossReverieCue.IMPACT&&cue.radius()>0
            ?ACTIVE.values().stream().filter(v->v.cue().caster()==cue.caster()&&v.cue().page()==Page.DARK_ARC_SEEK&&v.cue().phase()==CrossReverieCue.DESCENT)
                .min(Comparator.comparingDouble(v->new Vec3(v.cue().x(),v.cue().y(),v.cue().z()).distanceToSqr(cue.x(),cue.y(),cue.z()))).map(Active::direction).orElse(rawDirection):rawDirection;
        List<FreeziaFrostSurface.Face> frost=cue.page()==Page.ABSOLUTE_ZERO&&cue.phase()==CrossReverieCue.IMPACT&&cue.radius()>=16?FreeziaFrostSurface.capture(level,new Vec3(cue.x(),cue.y(),cue.z())):List.of();
        if(cue.page()==Page.CROSS_BLIZZARD&&cue.phase()==CrossReverieCue.IMPACT)
            frost=FreeziaFrostSurface.capture(level,new Vec3(cue.x(),cue.y(),cue.z())).stream()
                .filter(face->face.distance()<=cue.radius()).toList();
        ACTIVE.put(key,new Active(cue,level,level.getGameTime(),origin,direction,frost));
        if(actor!=null)CrossReverieSealRenderer.receive(cue,level,actor,actor.position(),direction);
        while(ACTIVE.size()>24)ACTIVE.remove(ACTIVE.keySet().iterator().next());
    }
    /** The domain keeps its last picture this long while the server's end signal is on its way; the next phase replaces it. */
    private static int hold(CrossReverieCue c){return c.page()==Page.ABYSSAL_THRONE&&c.phase()==CrossReverieCue.DESCENT?10:0;}
    /** The domain sky, and the arc over his head: both stand before the clouds and would be painted over by them. */
    private static boolean overClouds(CrossReverieCue c){return c.page()==Page.ABYSSAL_THRONE||c.page()==Page.GRAVITY_ABYSS&&c.phase()!=CrossReverieCue.CHARGE;}
    public static void render(RenderLevelStageEvent event){
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_WEATHER){
            // Drawn after the clouds so the domain sky covers them.
            Minecraft mc=Minecraft.getInstance();
            if(mc.level==null)return;
            float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
            for(Active active:ACTIVE.values()){
                CrossReverieCue c=active.cue();
                if(!overClouds(c)||active.level()!=mc.level)continue;
                float age=mc.level.getGameTime()-active.start()+partial;
                var actor=mc.level.getEntity(c.caster());
                if(actor==null||age<0||age>=DiabloFluidScenes.visualLife(c.page(),c.phase(),c.ticks())+hold(c))continue;
                if(hold(c)>0)age=Math.min(age,c.ticks()-.01f);
                Vec3 feet=c.phase()==CrossReverieCue.CHARGE?actor.getPosition(partial):active.origin().subtract(0,actor.getBbHeight()*.72,0);
                DiabloFluidRenderer.draw(event,c,age,feet,active.direction(),active.frost());
                CrossReverieSealRenderer.draw(event,c,age,actor,feet,active.direction());
            }
            return;
        }
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null){ACTIVE.clear();CrossReverieSealRenderer.renderReleased(event);return;}
        CrossReverieSealRenderer.renderReleased(event);
        var stones=STONES.values().iterator();
        while(stones.hasNext()){
            Stone s=stones.next();
            var who=mc.level.getEntity(s.cue().caster());
            double now=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
            double a=Math.min(1,(now-s.first()+1)/4)*Math.max(0,Math.min(1,(s.last()+20-now)/8));
            if(s.level()!=mc.level||who==null||!who.isAlive()||now-s.last()>=20||now<s.first()){stones.remove();continue;}
            DiabloFluidRenderer.drawStoneSeal(event,s.cue(),who.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false)),who.getLookAngle(),now-s.first(),a);
        }
        if(ACTIVE.isEmpty())return;
        var buffers=mc.renderBuffers().bufferSource();
        var pose=event.getPoseStack();
        Vec3 cam=event.getCamera().getPosition();
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        int grandDraws=0;
        var it=ACTIVE.entrySet().iterator();
        while(it.hasNext()){
            Active active=it.next().getValue();
            CrossReverieCue c=active.cue();
            float age=mc.level.getGameTime()-active.start()+partial;
            int visualLife=DiabloFluidScenes.visualLife(c.page(),c.phase(),c.ticks())+hold(c);
            if(active.level()!=mc.level||age<0||age>=visualLife){it.remove();continue;}
            if(overClouds(c))continue;
            {
                var actor=mc.level.getEntity(c.caster());
                if(actor==null||!actor.isAlive()){it.remove();continue;}
                if(isGateArrow(c)){
                    Vec3 feet=active.origin().subtract(0,actor.getBbHeight()*.72,0);
                    DiabloFluidRenderer.draw(event,c,age,feet,active.direction(),active.frost());
                    continue;
                }
                if(grandDraws<6){
                    Vec3 feet=c.phase()==CrossReverieCue.CHARGE?actor.getPosition(partial):active.origin().subtract(0,actor.getBbHeight()*.72,0);
                    DiabloFluidRenderer.draw(event,c,age,feet,active.direction(),active.frost());
                    CrossReverieSealRenderer.draw(event,c,age,actor,feet,active.direction());
                    grandDraws++;
                }
            }
            if(age>=c.ticks()||c.page()==Page.WHITE_NOVA&&c.phase()==CrossReverieCue.DESCENT)continue;
            // Dark Press keeps its approved PNG seal path. Other Forbidden Seals are drawn by
            // CrossReverieSealRenderer. Matoi keeps its lightning sigil.
            if(c.page()!=Page.DARK_PRESS)continue;
            Profile p=PROFILE.get(c.page());
            if(p==null){it.remove();continue;}
            float t=clamp(age/Math.max(1f,c.ticks()));
            float grow=ease(clamp(age/8f)),fade=clamp((c.ticks()-age)/8f);
            int alpha=Math.min(205,Math.round(205*Math.min(grow,fade)));
            if(alpha<=0 && c.phase()!=CrossReverieCue.IMPACT)continue;
            Vec3 at=new Vec3(c.x(),c.y()+.20,c.z());
            float yaw=0;
            Vec3 origin=active.origin(),direction=active.direction();
            boolean charge=c.phase()==CrossReverieCue.CHARGE;
            boolean descend=c.phase()==CrossReverieCue.DESCENT;
            if(charge){
                var actor=mc.level.getEntity(c.caster());
                if(actor==null||!actor.isAlive()){it.remove();continue;}
                Vec3 flat=actor.getLookAngle().multiply(1,0,1);
                if(flat.lengthSqr()<.00001)flat=new Vec3(0,0,1);
                direction=flat.normalize();
                origin=actor.getPosition(partial).add(0,actor.getBbHeight()*.72,0);
                Vec3 right=new Vec3(-direction.z,0,direction.x);
                // Offset the vertical seal behind the active casting hand; do not cover the torso.
                at=origin.add(direction.scale(1.20)).add(right.scale(1.2));
                yaw=actor.getYRot();
            }
            if(at.distanceToSqr(cam)>104*104)continue;
            // Preserve exact approved texture identities. No substitutions for unrelated spells.
            var texture=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/cross_reverie/"+c.page().id()+".png");
            var type=RenderType.entityTranslucentEmissive(texture);
            var out=buffers.getBuffer(type);
            float radius;
            if(charge){
                radius=Math.min(1.2f,p.charge()*.53f)*grow*(.94f+.06f*(float)Math.sin(age*.19f));
                layer(pose,out,at,cam,yaw,true,age*p.spin(),radius,alpha);
                if(p.doubleSeal()){
                    Vec3 inner=at.add(direction.scale(.25)).add(0,.13,0);
                    layer(pose,out,inner,cam,yaw,true,-age*p.spin()*.65f,radius*.66f,alpha/3);
                }
                // Only a held ice cast summons these overhead sigils.
                if(c.page()==Page.ABSOLUTE_ZERO&&age>=30){
                    float merge=ease(clamp((age-48)/17f));
                    Vec3 sky=origin.add(0,6.6,0);
                    for(int i=0;i<6;i++){
                        float show=ease(clamp((age-30-i*2)/7f))*(1-merge);
                        double g=i*Math.PI/3+age*.025,dist=6*(1-merge);
                        layer(pose,out,sky.add(Math.cos(g)*dist,0,Math.sin(g)*dist),cam,0,false,age*2+i*60,2.1f+merge,Math.round(220*show));
                    }
                    if(merge>0)layer(pose,out,sky,cam,0,false,-age*.7f,2+10*merge,Math.round(240*merge));
                }
            }else if(descend){
                // The target seal anticipates the actual server impact. Moving spell particles
                // are sent by the server, so no visually invented projectile path/teleport.
                // White Nova retains its tiny server-side descending orb above this seal.
                if(c.page()==Page.ABSOLUTE_ZERO&&c.radius()>=16){
                    layer(pose,out,at.add(0,7.8,0),cam,0,false,-age*.9f,12,Math.round(235*fade));
                }else{
                    radius=Math.max(.55f,p.impact()*.38f)*(.60f+.40f*ease(t));
                    layer(pose,out,at,cam,0,false,-age*p.spin()*.55f,radius,alpha/2);
                }
            }else{
                // Per-page expansion/collapse: gravity contracts; cold grows slowly;
                // detonations expand quickly. A hard client cap limits rendering to 12 blocks.
                float max=Math.min(12f,Math.max(p.impact(),Math.min(12,c.radius())));
                float scale=switch(c.page()){
                    case GRAVITY_ABYSS,BLACK_WELL,BLACK_HOLE_ARROW,DARK_PRESS,NARAKU,APOCALYPSE_ABYSS -> 1f-.58f*ease(t);
                    case ABSOLUTE_ZERO -> .45f+.55f*ease(t);
                    case FLARE_BURST,INFINITY_DETONATION,WHITE_NOVA -> .36f+.64f*ease(clamp(t*2.6f));
                    default -> .62f+.38f*ease(t);
                };
                radius=max*Math.max(.2f,grow)*scale;
                layer(pose,out,at,cam,0,false,age*p.spin(),radius,alpha/2);
                if(p.doubleSeal()){
                    float height=p.lift()*ease(t);
                    layer(pose,out,at.add(0,.07+height,0),cam,0,false,-age*p.spin()*.73f,radius*.69f,alpha/5);
                }
            }
            buffers.endBatch(type);
            // Spell silhouettes are rendered as opaque cores, textured energy ribbons,
            // luminous fireballs and atmospheric wakes instead of thin wire geometry.
            // Fluid renderer supplies the world-space body; the approved seal remains above.
        }
    }
    private static float clamp(float x){return Math.max(0f,Math.min(1f,x));}
    private static float ease(float x){return x*x*(3f-2f*x);}
    private static void layer(PoseStack pose,VertexConsumer out,Vec3 at,Vec3 cam,float yaw,boolean vertical,float spin,float radius,int alpha){
        if(alpha<=0||radius<=0)return;
        pose.pushPose();
        try{
            pose.translate(at.x-cam.x,at.y-cam.y,at.z-cam.z);
            if(vertical){
                pose.mulPose(Axis.YP.rotationDegrees(-yaw));
                pose.mulPose(Axis.XP.rotationDegrees(90));
            }
            pose.mulPose(Axis.YP.rotationDegrees(spin));
            draw(pose,out,radius,alpha);
        }finally{pose.popPose();}
    }
    private static void draw(PoseStack pose,VertexConsumer out,float r,int alpha){
        var matrix=pose.last().pose();
        float[][] points={{-r,-r,0,0},{-r,r,0,1},{r,r,1,1},{r,-r,1,0}};
        for(int side=0;side<2;side++)for(int i=0;i<4;i++){
            float[] q=points[side==0?i:3-i];
            out.addVertex(matrix,q[0],0,q[1]).setColor(255,255,255,alpha).setUv(q[2],q[3])
               .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,side==0?1:-1,0);
        }
    }
}
