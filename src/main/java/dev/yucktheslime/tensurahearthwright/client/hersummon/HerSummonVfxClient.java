package dev.yucktheslime.tensurahearthwright.client.hersummon;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.network.HerSummonCastPayload;
import dev.yucktheslime.tensurahearthwright.network.HerSummonLearnedPayload;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.LearnedMove;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.EarthItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import java.util.*;

@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,value=Dist.CLIENT)
public final class HerSummonVfxClient {
    private static final ResourceLocation TEX=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/vfx/her_summon/white.png");
    private static final ResourceLocation SOFT_TEX=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/vfx/her_summon/soft_flare.png");
    private static final ResourceLocation VAPOR_TEX=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/vfx/her_summon/pressure_vapor.png");
    private static final ResourceLocation FLAME_TEX=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/vfx/her_summon/flame_tongue.png");
    private static final RenderType INK=make("her_summon_ink",true,TEX);
    private static final RenderType VAPOR=make("her_summon_vapor",true,VAPOR_TEX);
    private static final RenderType FLAME=make("her_summon_flame",true,FLAME_TEX);
    private static final RenderType CORE=make("her_summon_core",false,TEX);
    private static final RenderType GLOW=make("her_summon_light",true,TEX);
    private static final RenderType LUMEN=make("her_summon_lumen",true,TEX);
    private static final RenderType SOFT=make("her_summon_soft",true,SOFT_TEX);
    private static RenderType make(String name,boolean glow,ResourceLocation texture){
        return RenderType.create(name,DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,VertexFormat.Mode.QUADS,4096,false,glow,
            RenderType.CompositeState.builder()
             .setShaderState(RenderStateShard.POSITION_COLOR_TEX_LIGHTMAP_SHADER)
             .setTextureState(new RenderStateShard.TextureStateShard(texture,true,false))
             .setTransparencyState(glow?(name.equals("her_summon_light")?RenderStateShard.ADDITIVE_TRANSPARENCY:(name.equals("her_summon_ink")||name.equals("her_summon_vapor")||name.equals("her_summon_flame")?RenderStateShard.TRANSLUCENT_TRANSPARENCY:RenderStateShard.LIGHTNING_TRANSPARENCY)):RenderStateShard.NO_TRANSPARENCY)
             .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
             .setWriteMaskState(glow?RenderStateShard.COLOR_WRITE:RenderStateShard.COLOR_DEPTH_WRITE)
             .setCullState(RenderStateShard.NO_CULL)
             .setLightmapState(RenderStateShard.LIGHTMAP).createCompositeState(false));
    }
    public record Cue(HerSummonCastPayload data,long start){public double age(){return Math.max(0,(System.nanoTime()-start)/50_000_000d);}}
    private static final Map<Integer,Cue> ACTIVE=new LinkedHashMap<>();
    public record LearnedCue(HerSummonLearnedPayload data,long start){public double age(){return Math.max(0,(System.nanoTime()-start)/50_000_000d);}}
    private static final Map<Integer,LearnedCue> LEARNED=new LinkedHashMap<>();
    public static void acceptLearned(HerSummonLearnedPayload p){
        if(p.length()<1||p.length()>80)return;
        ACTIVE.remove(p.actor());
        if(LEARNED.size()>48)LEARNED.remove(LEARNED.keySet().iterator().next());
        LEARNED.put(p.actor(),new LearnedCue(p,System.nanoTime()));
    }
    private HerSummonVfxClient(){}
    public static void accept(HerSummonCastPayload p){
        if(p.length()<1||p.length()>80)return;
        if(ACTIVE.size()>48)ACTIVE.remove(ACTIVE.keySet().iterator().next());
        LEARNED.remove(p.actor());ACTIVE.put(p.actor(),new Cue(p,System.nanoTime()));
    }
    public static Cue current(int actor){Cue c=ACTIVE.get(actor);return c!=null&&c.age()<c.data.length()?c:null;}
    public static LearnedCue currentLearned(int actor){LearnedCue c=LEARNED.get(actor);return c!=null&&c.age()<c.data.length()?c:null;}
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final Vec3 FORWARD=new Vec3(0,0,1);

    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();if(mc.level==null){ACTIVE.clear();LEARNED.clear();return;}
        if(ACTIVE.isEmpty()&&LEARNED.isEmpty())return;
        Vec3 camera=e.getCamera().getPosition();PoseStack stack=e.getPoseStack();var buffers=mc.renderBuffers().bufferSource();
        stack.pushPose();stack.translate(-camera.x,-camera.y,-camera.z);
        Matrix4f pose=stack.last().pose();
        try{
            Iterator<Cue> it=ACTIVE.values().iterator();
            while(it.hasNext()){
                Cue c=it.next();HerSummonCastPayload d=c.data;double age=c.age(),t=age/d.length();
                if(t>=1){it.remove();continue;}if(camera.distanceToSqr(d.from())>128*128)continue;
                if(d.kind()==EarthItem.LASER_POINTER){laser(mc,buffers,pose,camera,d,t);continue;}
                Vec3 start=d.from(),end=d.to();
                if(d.phase()==0){
                    var entity=mc.level.getEntity(d.actor());
                    if(entity!=null)start=entity.position().add(0,entity.getBbHeight()*.68,0).add(entity.getLookAngle().scale(.45));
                    windup(buffers,pose,camera,d.kind(),start,end,t);
                }else{
                    switch(d.kind()){
                        case SPRAY -> spray(buffers,pose,camera,start,end,age,t);
                        case BATTERY_MOUSE -> lightning(buffers,pose,camera,end,age,t);
                        case LIGHTER -> flames(buffers,pose,camera,start,end,age,t);
                        case BANDAGE -> bandage(buffers,pose,camera,end,t);
                        case PHARMACY_KIT -> pharmacy(buffers,pose,camera,end,t);
                        case MOSQUITO_COIL -> coil(buffers,pose,camera,end,age,t);
                        case ENERGY_TONIC -> tonic(mc,buffers,pose,camera,d,start,end,age,t);
                        case LASER_POINTER -> {} // Handled without change above.
                    }
                }
            }
            Iterator<LearnedCue> lit=LEARNED.values().iterator();
            while(lit.hasNext()){
                LearnedCue c=lit.next();HerSummonLearnedPayload d=c.data;double age=c.age(),t=age/d.length();
                if(t>=1){lit.remove();continue;}if(camera.distanceToSqr(d.from())>128*128)continue;
                Vec3 start=d.from(),end=d.to();
                if(d.phase()==0){
                    var actor=mc.level.getEntity(d.actor());
                    if(actor!=null)start=actor.position().add(0,actor.getBbHeight()*.72,0).add(actor.getLookAngle().scale(.50));
                    learnedWindup(buffers,pose,camera,start,end,t,d.kind()==LearnedMove.MAGICAL_BLADE);
                }else if(d.kind()==LearnedMove.MAGICAL_BLADE)blade(buffers,pose,camera,start,end,age,t);
                else strike(buffers,pose,camera,start,end,age,t);
            }
        }finally{
            buffers.endBatch(INK);buffers.endBatch(VAPOR);buffers.endBatch(FLAME);
            buffers.endBatch(SOFT);buffers.endBatch(LUMEN);buffers.endBatch(GLOW);buffers.endBatch(CORE);stack.popPose();
        }
    }

    /** Preserve the existing placeholder completely; Claude owns the actual laser. */
    private static void laser(Minecraft mc,MultiBufferSource.BufferSource buffers,Matrix4f pose,Vec3 camera,HerSummonCastPayload d,double t){
        double envelope=Math.min(1,t*6)*Math.min(1,(1-t)*4);
        var glow=buffers.getBuffer(GLOW);Vec3 start=d.from(),end=d.to();
        if(d.phase()==0){
            var entity=mc.level.getEntity(d.actor());if(entity!=null)start=entity.position().add(0,entity.getBbHeight()*.68,0).add(entity.getLookAngle().scale(.45));
            Vec3 dir=end.subtract(start).normalize();if(dir.lengthSqr()<.1)dir=UP;
            ring(glow,pose,start,dir,.22+.2*t,.025,0xff4048,(int)(80*envelope),30);
            ring(glow,pose,start,dir,.55*(1-t)+.10,.02,0xff4048,(int)(90*envelope),28);
            return;
        }
        Vec3 dir=end.subtract(start).normalize();if(dir.lengthSqr()<.1)return;
        var core=buffers.getBuffer(CORE);
        tube(core,pose,start,end,.038+.025*envelope,.035,0xffede7,255,14);
        buffers.endBatch(CORE);glow=buffers.getBuffer(GLOW);
        tube(glow,pose,start,end,.11,.075,0xff3012,(int)(170*envelope),14);
        tube(glow,pose,start,end,.21,.13,0xff5832,(int)(50*envelope),14);
        ring(glow,pose,end,dir,.20+t*1.0,.035,0xff6a35,(int)(120*(1-t)),32);
        ring(glow,pose,start,dir,.15+t*.55,.025,0xffc282,(int)(110*(1-t)),32);
        sparks(glow,pose,end,dir,t,0xffb963,12);
    }

    /* Non-laser cinematics use a short release, longer residual motion, and a
       per-spell silhouette. The release packet follows real server damage, so
       contact energy begins immediately rather than pretending to deal a late hit. */
    private static double clamp(double t){return Math.max(0,Math.min(1,t));}
    private static double smooth(double t){t=clamp(t);return t*t*(3-2*t);}
    private static double easeOut(double t){t=clamp(t);return 1-Math.pow(1-t,3);}
    private static double tail(double t,double linger){return 1-smooth((t-linger)/(1-linger));}
    private static int a(double strength){return (int)(255*clamp(strength));}
    private static Vec3 direction(Vec3 start,Vec3 end){Vec3 d=end.subtract(start).normalize();return d.lengthSqr()<.1?FORWARD:d;}
    private static Vec3 radial(Vec3 u,Vec3 w,double angle){return u.scale(Math.cos(angle)).add(w.scale(Math.sin(angle)));}

    /** Orthogonal basis around cue direction and variable-width dimensional folds. */
    private static void windup(MultiBufferSource.BufferSource b,Matrix4f m,Vec3 camera,EarthItem kind,Vec3 p,Vec3 end,double t){
        Vec3 d=direction(p,end),u=orthogonal(d),w=d.cross(u);
        double gather=smooth(t*2.4)*tail(t,.82),tight=.2+.8*(1-easeOut(t));
        var v=b.getBuffer(LUMEN);
        switch(kind){
            case SPRAY -> {
                // Pressure visibly escapes the item in a short staggered cloud; not a spell circle.
                var haze=b.getBuffer(VAPOR);
                for(int j=0;j<7;j++){
                    double f=(j/7d+t*.6)%1;
                    Vec3 q=p.add(d.scale(.18+.75*f)).add(radial(u,w,j*2.399).scale(.06+.18*f));
                    flare(haze,m,q,camera,.12+.24*f,0xeac28e,a(.32*gather*(1-f)));
                }
            }
            case BATTERY_MOUSE -> {
                // Two charged polarities close into the battery conduit.
                Vec3 q=p.add(u.scale(.32*tight)),r=p.subtract(u.scale(.32*tight));
                electric(v,m,q,r,0x8063e8,a(.56*gather),.045,4,17);
                electric(v,m,q,r,0xeadfff,a(.94*gather),.012,4,17);
                for(int j=0;j<4;j++){
                    Vec3 x=p.add(radial(u,w,j*1.57+t).scale(.46*tight));
                    electric(v,m,x,p,0xd3c2ff,a(.55*gather),.018,4,j*23);
                }
                var soft=b.getBuffer(SOFT);flare(soft,m,p,camera,.30,0x7756e1,a(.3*gather));
            }
            case LIGHTER -> {
                // Pilot flame grows from a short ember to a shaped tongue.
                var flame=b.getBuffer(FLAME);
                for(int axis=0;axis<2;axis++)sheet(flame,m,p,p.add(0,.28+.38*t,0),axis==0?u:w,.13+.09*t,0xff7b21,a(.78*gather));
                var glow=b.getBuffer(SOFT);flare(glow,m,p,camera,.22,0xffcd72,a(.47*gather));
            }
            case BANDAGE -> {
                // Short folded strands around hands; silky rather than hard electric tubes.
                for(int j=0;j<3;j++)fold(v,m,p.add(0,(j-1)*.064,0),d,u,w,.18,.08,t*3+j,.65,0xa7f0db,a(.48*gather),14);
            }
            case PHARMACY_KIT -> {
                for(int j=0;j<5;j++){
                    double h=j*.23+t*4;
                    Vec3 q=p.add(radial(u,w,j*2.399+h).scale(.35*tight)).add(d.scale(.13));
                    leaf(v,m,q,radial(u,w,j*2.399),d,.09,.17,0xb8ffe4,a(.70*gather));
                }
                var glow=b.getBuffer(SOFT);flare(glow,m,p,camera,.28,0x8ffacc,a(.28*gather));
            }
            case MOSQUITO_COIL -> {
                // A small amber coil at the tool, with a rising breath of smoke.
                Vec3 prev=p;
                for(int j=1;j<=28;j++){
                    double f=j/28d,h=f*Math.PI*4+t*.9;
                    Vec3 q=p.add(u.scale(f*.24*Math.cos(h))).add(w.scale(f*.24*Math.sin(h)));
                    tube(v,m,prev,q,.018,.018,0xffe4a1,a(.7*gather),5);prev=q;
                }
                var haze=b.getBuffer(VAPOR);
                flare(haze,m,p.add(0,.38,.04),camera,.3,0xf1db9d,a(.32*gather));
            }
            case ENERGY_TONIC -> {
                // Energy gathers inward on the bottle and fades away into the drink.
                for(int j=0;j<7;j++){
                    Vec3 q=p.add(radial(u,w,j*2.399+t*.7).scale(.5*tight));
                    ribbon(v,m,q,p,d,.025,0x74d9ff,a(.64*gather));
                }
                var glow=b.getBuffer(SOFT);flare(glow,m,p,camera,.36,0x58bbfa,a(.43*gather));
            }
            default -> {}
        }
    }

    private static void spray(MultiBufferSource.BufferSource b,Matrix4f m,Vec3 camera,Vec3 start,Vec3 end,double age,double t){
        Vec3 d=direction(start,end),u=orthogonal(d),w=d.cross(u);
        // Large billowing pressure lobes near impact, smaller cone trailing to the point of emission.
        double expand=easeOut(age/10),fade=tail(t,.12),radius=.5+3.9*expand;
        var haze=b.getBuffer(VAPOR);
        for(int j=0;j<15;j++){
            double angle=j*2.399+expand*.6;
            double rr=radius*(.24+.48*((j%5)/4d));
            Vec3 q=end.add(radial(u,w,angle).scale(rr)).add(d.scale((j%3-1)*radius*.22));
            flare(haze,m,q,camera,radius*(.35+.12*(j%3)),j%3==0?0xffe5aa:j%3==1?0xf2a13d:0xc87928,a(.44*fade));
        }
        if(age<13){
            for(int j=0;j<11;j++){
                double f=j/10d,r=.12+.6*f,travel=clamp(f+age*.015);
                Vec3 q=start.lerp(end,travel).add(radial(u,w,j*2.399+age*.09).scale(r));
                flare(haze,m,q,camera,r,0xffce76,a(.4*fade*tail(age/13,.1)));
            }
        }
        var soft=b.getBuffer(SOFT);
        flare(soft,m,end,camera,.8+radius*.5,0xffa441,a(.65*Math.exp(-age/4.6)));
        flare(soft,m,end,camera,.55+radius*.22,0xfff3cf,a(.82*Math.exp(-age/2.4)));
        // Broken compression shell, no persistent geometric rings.
        var ink=b.getBuffer(INK);
        for(int j=0;j<10;j++){
            double angle=j*Math.PI*.2+expand*.24;
            crescent(ink,m,end,d,u,w,radius+.06,.18+.27*fade,angle,.24+.10*(j%3),0x9f5723,0xcf933f,a(.72*fade),8);
        }
        var v=b.getBuffer(LUMEN);
        for(int j=0;j<10;j++){
            double angle=j*Math.PI*.2+expand*.24;
            crescent(v,m,end,d,u,w,radius,.12+.25*fade,angle,.23+.10*(j%3),0xffe6af,0xdb8125,a(.63*fade),8);
            Vec3 rd=radial(u,w,angle).add(d.scale((j%3-1)*.26)).normalize();
            Vec3 q=end.add(rd.scale(radius*.72));
            ribbon(v,m,q,q.add(rd.scale(.4+.8*fade)),d,.055,0xffd89c,a(.62*fade));
        }
        debris(v,m,end,d,t,0xffca78,13,.5+radius*.7);
    }

    private static void lightning(MultiBufferSource.BufferSource b,Matrix4f m,Vec3 camera,Vec3 end,double age,double t){
        // Violet sheath, irregular white core and five major branches. Geometry persists
        // between successive peaks rather than changing its entire silhouette every frame.
        Vec3 top=end.add(.45,8.5,.12),ground=end.add(0,-1.45,0);
        double first=Math.exp(-age/8.5),after=.27*Math.exp(-Math.max(0,age-10)/11)*smooth(age/4);
        double power=clamp(first+after)*tail(t,.52),travel=1+.16*Math.sin(age*.24);
        var ink=b.getBuffer(INK);
        electric(ink,m,top,end,0x5c32b5,a(.92*power),.19*travel,12,7);
        var v=b.getBuffer(LUMEN);
        electric(v,m,top,end,0x7145c0,a(.7*power),.26*travel,12,7);
        electric(v,m,top,end,0xb49be9,a(.93*power),.083,12,7);
        electric(v,m,top,end,0xf8f1ff,a(power),.032,12,7);
        for(int j=0;j<6;j++){
            double angle=j*2.399;
            Vec3 from=top.lerp(end,.22+(j%3)*.19);
            Vec3 tip=end.add(Math.cos(angle)*(1.1+j%3*.52),Math.max(0,.5+(j%3)*.6),Math.sin(angle)*(1.1+j%3*.52));
            electric(v,m,from,tip,0x9b7ae4,a(.63*power),.046,7,31+j*11);
            electric(v,m,from,tip,0xe5dcff,a(.77*power),.014,7,31+j*11);
        }
        // Ground-discharge forks radiate along the ground at the instant of the hit.
        double spread=.4+3.6*easeOut(age/14);
        for(int j=0;j<7;j++){
            double angle=j*2.399;
            Vec3 tip=ground.add(Math.cos(angle)*spread,.045,Math.sin(angle)*spread);
            groundFork(v,m,ground,tip,0xa88aff,a(.64*power),j+21);
        }
        var soft=b.getBuffer(SOFT);
        for(int j=0;j<6;j++)flare(soft,m,top.lerp(end,(j+1)/6d),camera,.48+power*.21,0x6944d2,a(.35*power));
        flare(soft,m,end,camera,1.4+1.1*easeOut(age/8),0xc9b2f9,a(.67*Math.exp(-age/5)));
        // Short sparse ion embers at the enemy.
        var haze=b.getBuffer(VAPOR);
        for(int j=0;j<5;j++){
            double h=j*2.399;
            flare(haze,m,end.add(Math.cos(h)*.73,age*.035+j%2*.33,Math.sin(h)*.73),camera,.38+.45*t,0x977ce2,a(.21*tail(t,.2)));
        }
    }

    private static void flames(MultiBufferSource.BufferSource b,Matrix4f m,Vec3 camera,Vec3 start,Vec3 end,double age,double t){
        Vec3 d=direction(start,end),u=orthogonal(d),w=d.cross(u);
        double power=tail(t,.22),flow=easeOut(age/7);
        var f=b.getBuffer(FLAME);
        // Intersecting flame sheets, taper at emitter and billow outward in the real corridor.
        for(int j=0;j<13;j++){
            double f0=j/13d,h=j*2.399+age*.12,offset=(.08+.5*f0);
            Vec3 q=start.lerp(end,f0).add(radial(u,w,h).scale(offset));
            Vec3 tip=start.lerp(end,Math.min(1,f0+.29)).add(w.scale(.3+.6*f0)).add(radial(u,w,h+.6).scale(offset));
            Vec3 axis=radial(u,w,h+.7);
            sheet(f,m,q,tip,axis,.27+.85*f0,0xcf3810,a(.83*power));
            sheet(f,m,q,tip,axis,.14+.49*f0,0xff9b20,a(.90*power));
            if(j%2==0)sheet(f,m,q,tip,axis,.085+.21*f0,0xffdc7c,a(.76*power));
        }
        // Enemy's own ignition plume lasts after the initial front.
        for(int j=0;j<6;j++){
            double h=j*2.399+flow*.5;
            Vec3 q=end.add(Math.cos(h)*(.3+.45*flow),-.87,Math.sin(h)*(.3+.45*flow));
            Vec3 tip=q.add(.28*Math.sin(h),1.1+flow*.8,.28*Math.cos(h));
            sheet(f,m,q,tip,radial(new Vec3(1,0,0),FORWARD,h),.35,0xff7221,a(.75*power));
        }
        var glow=b.getBuffer(SOFT);flare(glow,m,start,camera,.4,0xffba60,a(.43*power));
        flare(glow,m,end,camera,1.4,0xc64710,a(.36*power));
        var haze=b.getBuffer(VAPOR);
        for(int j=0;j<8;j++){
            double s=j/8d,h=j*2.399;
            Vec3 q=start.lerp(end,s).add(UP.scale(.25+.9*t)).add(u.scale(.19*Math.sin(h)));
            flare(haze,m,q,camera,(.18+.40*s)*(1+.45*t),0x994416,a(.23*power));
        }
        debris(b.getBuffer(LUMEN),m,end,d,t,0xffb456,12,1.5);
    }

    private static void bandage(MultiBufferSource.BufferSource b,Matrix4f m,Vec3 camera,Vec3 end,double t){
        Vec3 feet=end.add(0,-1.5,0);
        double rise=smooth(t*2.3),decay=tail(t,.42);
        var v=b.getBuffer(LUMEN);
        // A delicate gauze ribbon wraps the body itself instead of hovering above it.
        for(int strand=0;strand<2;strand++){
            Vec3 prev=feet.add(.42,0,0);
            for(int j=1;j<=26;j++){
                double f=j/26d,h=f*Math.PI*3.5+strand*Math.PI+rise*.6;
                Vec3 q=feet.add(Math.cos(h)*.48,.14+f*1.65,Math.sin(h)*.48);
                if(j>1&&f<.08+.92*rise)ribbon(v,m,prev,q,UP,.07,0xb5f3dc,a(.38*decay));
                prev=q;
            }
        }
        for(int j=0;j<7;j++){
            double h=j*2.399,rr=.31+.20*rise;
            Vec3 q=feet.add(Math.cos(h)*rr,.2+rise*1.6+(j%3)*.16,Math.sin(h)*rr);
            leaf(v,m,q,UP,radial(new Vec3(1,0,0),FORWARD,h),.026,.11,0xe5ffe9,a(.66*decay));
        }
        flare(b.getBuffer(SOFT),m,end.add(0,-.66,0),camera,.61,0x8ccfbb,a(.33*decay));
    }

    private static void pharmacy(MultiBufferSource.BufferSource b,Matrix4f m,Vec3 camera,Vec3 end,double t){
        Vec3 feet=end.add(0,-1.5,0);
        double rise=easeOut(t*2.2),decay=tail(t,.58);
        var v=b.getBuffer(LUMEN);
        // Restorative, luminous petals grow around the receiving actor, not a vertical laser.
        for(int j=0;j<7;j++){
            double h=j*2.399+t*.8;
            Vec3 radial=radial(new Vec3(1,0,0),FORWARD,h);
            Vec3 right=radial.cross(UP);
            Vec3 prev=feet.add(radial.scale(.22));
            for(int k=1;k<=14;k++){
                double f=k/14d,rr=.18+rise*.92*Math.sin(f*Math.PI);
                Vec3 q=feet.add(radial.scale(rr)).add(UP.scale((.2+rise*2.8)*f));
                ribbon(v,m,prev,q,right,.11*Math.sin(f*Math.PI),j%2==0?0x7ce9b0:0xffe9ac,a(.46*decay));prev=q;
            }
        }
        for(int j=0;j<13;j++){
            double h=j*2.399+t*.8,rr=.55+.72*rise;
            Vec3 radial=radial(new Vec3(1,0,0),FORWARD,h);
            Vec3 q=feet.add(radial.scale(rr)).add(UP.scale(.15+((j*.123+rise)%1)*2.4));
            leaf(v,m,q,UP,radial,.045,.14,j%3==0?0xffe9bd:0xadf8d2,a(.63*decay));
        }
        var soft=b.getBuffer(SOFT);
        flare(soft,m,feet.add(0,.8,0),camera,1.1+rise*.5,0x62bda4,a(.26*decay));
        flare(soft,m,end,camera,.66,0xffe0aa,a(.42*Math.exp(-t*6)));
    }

    private static void coil(MultiBufferSource.BufferSource b,Matrix4f m,Vec3 camera,Vec3 ground,double age,double t){
        double grow=easeOut(age/7),radius=8*grow,rise=3.1*grow,fade=tail(t,.68);
        // Authentic bounded field: six honeycomb panels and a thin, broken golden perimeter.
        // Panels are subdivided in height, with edge-bright cells but empty center.
        var ink=b.getBuffer(INK);
        for(int j=0;j<6;j++){
            double aa=j*Math.PI/3,bb=(j+1)*Math.PI/3;
            Vec3 x=ground.add(Math.cos(aa)*radius,.04,Math.sin(aa)*radius),y=ground.add(Math.cos(bb)*radius,.04,Math.sin(bb)*radius);
            tube(ink,m,x,y,.063,.063,0xc6933b,a(.76*fade),5);
            quadGradient(ink,m,x,y,y.add(0,rise,0),x.add(0,rise,0),0xc58b37,a(.17*fade),0xe9be70,a(.028*fade));
        }
        var v=b.getBuffer(LUMEN);
        for(int side=0;side<6;side++){
            double a0=side*Math.PI/3,a1=(side+1)*Math.PI/3;
            Vec3 x=ground.add(Math.cos(a0)*radius,.04,Math.sin(a0)*radius),y=ground.add(Math.cos(a1)*radius,.04,Math.sin(a1)*radius);
            tube(v,m,x,y,.048,.048,0xffd693,a(.70*fade),5);
            tube(v,m,x,x.add(0,rise,0),.027,.014,0xffcf77,a(.45*fade),5);
            for(int j=0;j<4;j++){
                Vec3 p=x.lerp(y,j/4d),q=x.lerp(y,(j+1)/4d);
                quadGradient(v,m,p,q,q.add(0,rise,0),p.add(0,rise,0),0xcd892f,a(.13*fade),0xffdc8f,a(.016*fade));
                // The repeated wall cells are offset to reveal a honeycomb silhouette without a dense screen cover.
                double cw=radius/4*.35;
                for(int row=0;row<2;row++){
                    Vec3 center=p.lerp(q,.5).add(0,rise*(.25+.45*row),0);
                    Vec3 hdir=direction(x,y);double hh=rise*.23;
                    for(int k=0;k<6;k++){
                        double a=k*Math.PI/3,c=(k+1)*Math.PI/3;
                        Vec3 a2=center.add(hdir.scale(Math.cos(a)*cw)).add(UP.scale(Math.sin(a)*hh));
                        Vec3 b2=center.add(hdir.scale(Math.cos(c)*cw)).add(UP.scale(Math.sin(c)*hh));
                        ribbon(v,m,a2,b2,hdir.cross(UP),.018,0xe3b95b,a(.23*fade));
                    }
                }
            }
        }
        // One genuine expanding pulse per native 12-tick interval. Not a continuous rotating hoop.
        double pulse=(age%12)/12d,rr=radius*easeOut(pulse);
        for(int side=0;side<6;side++){
            double a0=side*Math.PI/3,a1=(side+1)*Math.PI/3;
            Vec3 x=ground.add(Math.cos(a0)*rr,.07,Math.sin(a0)*rr),y=ground.add(Math.cos(a1)*rr,.07,Math.sin(a1)*rr);
            ribbon(v,m,x,y,UP,.11,0xffd98d,a(.80*fade*(1-pulse)));
            Vec3 q=x.lerp(y,.44).add(0,.3+.8*pulse,0);
            leaf(v,m,q,UP,direction(x,y),.062,.25,0xffe5aa,a(.5*fade*(1-pulse)));
        }
        // Central grounded warm ember and thin coil smoke, not a suspended giant coil.
        Vec3 prev=ground.add(0,.06,0);
        for(int j=1;j<=40;j++){
            double f=j/40d,h=f*Math.PI*5;
            Vec3 q=ground.add(Math.cos(h)*f*.46,.07,Math.sin(h)*f*.46);
            tube(v,m,prev,q,.03,.025,0xe6bf72,a(.79*fade),5);prev=q;
        }
        var haze=b.getBuffer(VAPOR);
        for(int j=0;j<4;j++){
            double f=(t*.65+j/4d)%1,angle=j*2.399+t;
            Vec3 q=ground.add(Math.cos(angle)*f*.28,f*1.9,Math.sin(angle)*f*.28);
            flare(haze,m,q,camera,.24+f*.37,0xd5ae62,a(.29*fade*(1-f)));
        }
    }

    private static void tonic(Minecraft mc,MultiBufferSource.BufferSource b,Matrix4f m,Vec3 camera,HerSummonCastPayload data,Vec3 start,Vec3 end,double age,double t){
        var actor=mc.level.getEntity(data.actor());
        Vec3 torso=actor==null?start.add(0,-.65,0):actor.position().add(0,actor.getBbHeight()*.48,0);
        Vec3 d=direction(start,end),u=orthogonal(d),w=d.cross(u);
        double fade=tail(t,.5),burst=Math.exp(-age/10);
        var v=b.getBuffer(LUMEN);
        // Aerodynamic energy stream and shock-cone (rapid release, longer aura follows real boost).
        if(age<24){
            for(int j=0;j<5;j++){
                Vec3 prev=start;double h=j*2.399+age*.06;
                for(int k=1;k<=14;k++){
                    double f=k/14d,rr=(.09+.65*f)*Math.sin(Math.PI*f*.82);
                    Vec3 q=start.lerp(end,f).add(radial(u,w,h+f*.6).scale(rr));
                    ribbon(v,m,prev,q,d,.055+.036*f,k%2==0?0x9cecff:0x348dce,a(.73*burst));
                    prev=q;
                }
            }
            double rr=.30+2.3*easeOut(age/8);
            for(int j=0;j<4;j++)crescent(v,m,end,d,u,w,rr,.17,j*Math.PI*.5+.1,.45,0xe3f7ff,0x4ba9e1,a(.82*burst),12);
        }
        for(int j=0;j<8;j++){
            double h=j*2.399+age*.15;
            Vec3 radial=radial(new Vec3(1,0,0),FORWARD,h);
            Vec3 p=torso.add(radial.scale(.43)).add(0,-.62+((j*.217+age*.032)%1)*1.35,0);
            Vec3 q=p.add(UP.scale(.37+.35*(j%2))).add(radial.scale(.25));
            ribbon(v,m,p,q,radial.cross(UP),.075,0x75d9ff,a(.55*fade));
        }
        var glow=b.getBuffer(SOFT);
        flare(glow,m,torso,camera,.71,0x438fdf,a(.24*fade));
        flare(glow,m,end,camera,1.1+1.2*easeOut(age/7),0x79ccff,a(.62*burst));
        var vapor=b.getBuffer(VAPOR);
        for(int j=0;j<4;j++){
            Vec3 q=torso.add(radial(new Vec3(1,0,0),FORWARD,j*1.57+age*.11).scale(.45)).add(0,(j-1.5)*.3,0);
            flare(vapor,m,q,camera,.31,0x418bd1,a(.22*fade));
        }
    }

    private static void learnedWindup(MultiBufferSource.BufferSource b,Matrix4f m,Vec3 camera,Vec3 p,Vec3 end,double t,boolean blade){
        Vec3 d=direction(p,end),u=orthogonal(d),w=d.cross(u);
        double grow=smooth(t*2)*tail(t,.86),tight=.65-.44*easeOut(t);
        var v=b.getBuffer(LUMEN);
        if(blade){
            // Warm blade aura drawn in toward the actual weapon, no magic circle.
            for(int j=0;j<5;j++){
                double f=j/4d;
                Vec3 q=p.add(UP.scale(.5+f*.35)).add(u.scale((j-2)*.07));
                ribbon(v,m,q,q.lerp(p,.65),d,.032,0xffcc82,a(.63*grow));
            }
        }else{
            for(int j=0;j<6;j++){
                Vec3 q=p.add(radial(u,w,j*2.399+t).scale(tight)).add(d.scale(.17));
                ribbon(v,m,q,p,d,.033,0x9edde9,a(.67*grow));
            }
        }
        flare(b.getBuffer(SOFT),m,p,camera,.29+.19*t,blade?0xfab56b:0x81cfff,a(.43*grow));
    }

    private static void blade(MultiBufferSource.BufferSource b,Matrix4f m,Vec3 camera,Vec3 start,Vec3 end,double age,double t){
        Vec3 d=direction(start,end),horizontal=orthogonal(d),up=d.cross(horizontal);
        Vec3 u=horizontal.scale(.74).add(up.scale(.67)).normalize(),w=d.cross(u);
        double burst=Math.exp(-age/8.5),move=easeOut(age/4.0);
        var ink=b.getBuffer(INK);
        if(age<16){
            crescent(ink,m,end,d,u,w,2.05,.56,-1.16,2.28,0xcc7731,0xeaa05e,a(.91*burst),32);
            // A single trailing sweep taper, connecting its upper/lower tips to the cast.
            for(int j=0;j<3;j++){
                Vec3 tip=end.add(radial(u,w,-1.02+j*1.02).scale(1.89));
                ribbon(ink,m,start,tip,d,.10+.035*j,0xcb7836,a(.42*burst));
            }
        }
        double cutLength=1.4+move*1.7;
        ribbon(ink,m,end.subtract(u.scale(cutLength)),end.add(u.scale(cutLength)),d,.18,0xc66e26,a(.82*tail(t,.18)));
        var v=b.getBuffer(LUMEN);
        // One substantial warm, tapered blade slice occupying real 3-D space. A transient trail
        // stretches from cast to hit, so the first frame already connects to the impact.
        if(age<16){
            crescent(v,m,end,d,u,w,2.02,.49,-1.16,2.28,0xfff1cc,0xf07726,a(.89*burst),32);
            for(int j=0;j<3;j++){
                Vec3 tip=end.add(radial(u,w,-1.02+j*1.02).scale(1.95));
                ribbon(v,m,start,tip,d,.042,0xffe1a2,a(.62*burst));
            }
        }
        // Impact remains as an irregular thin glowing cut. No secondary damage is simulated here.
        double fade=tail(t,.18),length=1.4+move*1.7;
        Vec3 left=end.subtract(u.scale(length)),right=end.add(u.scale(length));
        ribbon(v,m,left,right,d,.14*fade,0xf18c34,a(.70*fade));
        ribbon(v,m,left,right,d,.045*fade,0xffe7b8,a(.94*fade));
        for(int j=0;j<7;j++){
            double f=j/6d;Vec3 q=left.lerp(right,f);
            Vec3 dp=w.scale((j%2==0?1:-1)*(.25+.52*move));
            ribbon(v,m,q,q.add(dp),d,.026,0xffc77c,a(.59*fade));
        }
        flare(b.getBuffer(SOFT),m,end,camera,1.2+.8*move,0xf9a747,a(.58*Math.exp(-age/4)));
        debris(b.getBuffer(LUMEN),m,end,d,t,0xffd49f,11,2.2);
    }

    private static void strike(MultiBufferSource.BufferSource b,Matrix4f m,Vec3 camera,Vec3 start,Vec3 end,double age,double t){
        Vec3 d=direction(start,end),u=orthogonal(d),w=d.cross(u);
        double burst=Math.exp(-age/5.5),flareRadius=.35+1.5*easeOut(age/8);
        var soft=b.getBuffer(SOFT);
        flare(soft,m,end,camera,.46+flareRadius*.45,0xe7faff,a(.85*burst));
        flare(soft,m,end,camera,.8+flareRadius*.6,0x5188bd,a(.5*burst));
        var ink=b.getBuffer(INK);
        for(int j=0;j<7;j++){
            double h=j*2.399;
            Vec3 rd=radial(u,w,h).add(d.scale(.45)).normalize();
            Vec3 q=end.add(rd.scale(flareRadius*.28));
            leaf(ink,m,q,rd,d,.095,.50,0x528cc1,a(.78*burst));
        }
        var v=b.getBuffer(LUMEN);
        // Compact faceted burst, directional pressure fracture and radiating shards.
        for(int j=0;j<9;j++){
            double h=j*2.399;
            Vec3 rd=radial(u,w,h).add(d.scale(.45+(j%3)*.12)).normalize();
            Vec3 q=end.add(rd.scale(flareRadius*(.22+.10*(j%3))));
            Vec3 z=q.add(rd.scale(.48+1.10*easeOut(age/7)));
            leaf(v,m,q,rd,d,.075,.47,0xe3f7ff,a(.79*burst));
            ribbon(v,m,q,z,d,.05,0x8fc7ef,a(.76*burst));
        }
        // Tapered short trail out of the hand into the impact; fades within the opening beat.
        for(int j=0;j<3;j++){
            Vec3 off=radial(u,w,j*2.094).scale(.18);
            ribbon(v,m,start.add(off),end.add(off),d,.055,0xbbebff,a(.48*burst));
        }
        var vapor=b.getBuffer(VAPOR);
        for(int j=0;j<5;j++){
            Vec3 q=end.add(radial(u,w,j*2.399).scale(flareRadius*.6));
            flare(vapor,m,q,camera,.55+flareRadius*.32,0x9cc5dc,a(.36*tail(t,.05)));
        }
    }

    /** Crosswise textured sheet; the UV mask supplies shape, opacity and fine details. */
    private static void sheet(VertexConsumer v,Matrix4f m,Vec3 from,Vec3 tip,Vec3 across,double width,int rgb,int alpha){
        if(alpha<=0||width<=0||from.distanceToSqr(tip)<1e-8)return;
        Vec3 axis=direction(from,tip);
        Vec3 side=across.subtract(axis.scale(across.dot(axis))).normalize();if(side.lengthSqr()<.1)side=orthogonal(axis);
        Vec3 l=side.scale(width);
        quad(v,m,from.subtract(l),from.add(l),tip.add(l),tip.subtract(l),rgb,alpha);
    }
    /** Rim-bright crease with feathered edges, drawn as two thin quads. */
    private static void ribbon(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 q,Vec3 hint,double width,int rgb,int alpha){
        if(alpha<=0||width<=0||p.distanceToSqr(q)<1e-8)return;
        Vec3 d=direction(p,q),side=d.cross(hint).normalize();if(side.lengthSqr()<.1)side=orthogonal(d);
        Vec3 s=side.scale(width);
        quadGradient(v,m,p,q,q.add(s),p.add(s),rgb,alpha,rgb,0);
        quadGradient(v,m,p,q,q.subtract(s),p.subtract(s),rgb,alpha,rgb,0);
    }
    /** Actual tapered crescent: wide middle and narrow tips, inner dark-orange and pale cutting rim. */
    private static void crescent(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 d,Vec3 u,Vec3 w,double r,double width,double from,double span,int edge,int inner,int alpha,int steps){
        if(alpha<=0||r<=0)return;
        for(int j=0;j<steps;j++){
            double f=j/(double)steps,g=(j+1)/(double)steps;
            Vec3 x=radial(u,w,from+span*f),y=radial(u,w,from+span*g);
            double a=Math.max(.005,width*Math.sin(Math.PI*f)),b=Math.max(.005,width*Math.sin(Math.PI*g));
            Vec3 outerA=p.add(x.scale(r)),outerB=p.add(y.scale(r));
            Vec3 innerA=p.add(x.scale(Math.max(0,r-a))).subtract(d.scale(a*.6)),innerB=p.add(y.scale(Math.max(0,r-b))).subtract(d.scale(b*.6));
            quadGradient(v,m,outerA,outerB,innerB,innerA,edge,alpha,inner,(int)(alpha*.33));
        }
    }
    private static void fold(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 d,Vec3 u,Vec3 w,double r,double width,double from,double span,int rgb,int alpha,int n){
        crescent(v,m,p,d,u,w,r,width,from,span,rgb,rgb,alpha,n);
    }
    private static void groundFork(VertexConsumer v,Matrix4f m,Vec3 from,Vec3 to,int rgb,int alpha,int seed){
        Vec3 d=direction(from,to),side=d.cross(UP).normalize();Vec3 previous=from.add(0,.06,0);
        for(int j=1;j<=5;j++){
            double f=j/5d;
            Vec3 p=from.lerp(to,f).add(side.scale(Math.sin(seed*4.71+j*2.7)*.35*Math.sin(Math.PI*f))).add(0,.06,0);
            ribbon(v,m,previous,p,UP,.06,rgb,alpha);previous=p;
        }
    }
    private static void leaf(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 axis,Vec3 side,double width,double height,int rgb,int alpha){
        if(alpha<=0||width<=0||height<=0)return;
        Vec3 a=axis.normalize();if(a.lengthSqr()<.1)a=UP;
        Vec3 s=side.subtract(a.scale(side.dot(a))).normalize();if(s.lengthSqr()<.1)s=orthogonal(a);
        Vec3 tip=p.add(a.scale(height)),tail=p.subtract(a.scale(height*.48));
        quadGradient(v,m,tip,p.add(s.scale(width)),tail,p.subtract(s.scale(width)),rgb,alpha,rgb,alpha/3);
    }
    private static void debris(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 d,double t,int color,int count,double radius){
        double fade=tail(t,.16);
        Vec3 u=orthogonal(d),w=d.cross(u);
        for(int j=0;j<count;j++){
            double h=j*2.399;
            Vec3 rd=radial(u,w,h).add(d.scale((j%3-1)*.4)).normalize();
            Vec3 q=p.add(rd.scale(.15+radius*t)).add(0,.3*t-.95*t*t,0);
            leaf(v,m,q,rd,d,.025,.11+.06*(j%3),color,a(.65*fade));
        }
    }
    private static void quadGradient(VertexConsumer v,Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int near,int na,int far,int fa){
        if(na<=0&&fa<=0)return;
        vert(v,m,a,near,na,0,0);vert(v,m,b,near,na,1,0);vert(v,m,c,far,fa,1,1);vert(v,m,d,far,fa,0,1);
    }
    private static Vec3 orthogonal(Vec3 d){
        Vec3 r=d.cross(Math.abs(d.y)>.88?new Vec3(1,0,0):new Vec3(0,1,0));return r.normalize();
    }
    private static void tube(VertexConsumer v,Matrix4f m,Vec3 a,Vec3 b,double sr,double er,int rgb,int alpha,int sides){
        if(alpha<=0||a.distanceToSqr(b)<1e-8)return;
        Vec3 d=b.subtract(a).normalize(),u=orthogonal(d),w=d.cross(u);
        for(int k=0;k<sides;k++){
            double f=k*Math.PI*2/sides,g=(k+1)*Math.PI*2/sides;
            Vec3 r=u.scale(Math.cos(f)).add(w.scale(Math.sin(f))),q=u.scale(Math.cos(g)).add(w.scale(Math.sin(g)));
            quad(v,m,a.add(r.scale(sr)),a.add(q.scale(sr)),b.add(q.scale(er)),b.add(r.scale(er)),rgb,alpha);
        }
    }
    private static void ring(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 normal,double r,double width,int rgb,int alpha,int sides){
        if(alpha<=0||r<=0)return;
        Vec3 d=normal.normalize(),u=orthogonal(d),w=d.cross(u);
        for(int k=0;k<sides;k++){
            double a=2*Math.PI*k/sides,b=2*Math.PI*(k+1)/sides;
            Vec3 q=u.scale(Math.cos(a)).add(w.scale(Math.sin(a))),z=u.scale(Math.cos(b)).add(w.scale(Math.sin(b)));
            quad(v,m,p.add(q.scale(Math.max(0,r-width))),p.add(q.scale(r+width)),p.add(z.scale(r+width)),p.add(z.scale(Math.max(0,r-width))),rgb,alpha);
        }
    }
    private static void electric(VertexConsumer v,Matrix4f m,Vec3 a,Vec3 b,int rgb,int alpha,double width,int steps,int seed){
        if(alpha<=0||a.distanceToSqr(b)<1e-8)return;
        Vec3 d=b.subtract(a).normalize(),u=orthogonal(d),w=d.cross(u),previous=a;
        double amplitude=Math.min(.85,a.distanceTo(b)*.18);
        for(int i=1;i<=steps;i++){
            double f=i/(double)steps,env=Math.sin(Math.PI*f);
            double x=Math.sin(seed*13.213+i*3.47)*amplitude*env;
            double y=Math.cos(seed*5.618+i*5.29)*amplitude*env;
            Vec3 p=a.lerp(b,f).add(u.scale(x)).add(w.scale(y));
            tube(v,m,previous,p,width,width*.86,rgb,alpha,6);previous=p;
        }
    }
    private static void sparks(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 d,double t,int rgb,int n){
        Vec3 u=orthogonal(d),w=d.cross(u);int alpha=(int)(130*(1-t));
        for(int i=0;i<n;i++){
            double a=i*Math.PI*2/n+(i%3)*.2;Vec3 dir=u.scale(Math.cos(a)).add(w.scale(Math.sin(a))).add(d.scale(.19)).normalize();
            Vec3 start=p.add(dir.scale(.14+t*(.5+i%3*.25)));tube(v,m,start,start.add(dir.scale(.09+.17*(1-t))),.022,.006,rgb,alpha,5);
        }
    }
    private static void flare(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 camera,double radius,int rgb,int alpha){
        if(radius<=0||alpha<=0)return;Vec3 dir=camera.subtract(p).normalize();if(dir.lengthSqr()<.01)return;
        Vec3 u=orthogonal(dir).scale(radius),w=dir.cross(u).scale(1);
        quad(v,m,p.subtract(u).subtract(w),p.add(u).subtract(w),p.add(u).add(w),p.subtract(u).add(w),rgb,alpha);
    }
    private static void quad(VertexConsumer v,Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb,int alpha){
        vert(v,m,a,rgb,alpha,0,0);vert(v,m,b,rgb,alpha,1,0);vert(v,m,c,rgb,alpha,1,1);vert(v,m,d,rgb,alpha,0,1);
    }
    private static void vert(VertexConsumer v,Matrix4f m,Vec3 p,int color,int a,float u,float w){
        v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor((color>>16)&255,(color>>8)&255,color&255,a).setUv(u,w).setLight(LightTexture.FULL_BRIGHT);
    }
}
