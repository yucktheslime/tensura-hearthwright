package dev.yucktheslime.tensurahearthwright.client.hersummon;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.network.HerSummonCastPayload;
import dev.yucktheslime.tensurahearthwright.network.HerSummonLearnedPayload;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.LearnedMove;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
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
    private static final RenderType CORE=make("her_summon_core",false,TEX);
    private static final RenderType GLOW=make("her_summon_light",true,TEX);
    private static final RenderType LUMEN=make("her_summon_lumen",true,TEX);
    private static final RenderType SOFT=make("her_summon_soft",true,SOFT_TEX);
    private static RenderType make(String name,boolean glow,ResourceLocation texture){
        return RenderType.create(name,DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,VertexFormat.Mode.QUADS,4096,false,glow,
            RenderType.CompositeState.builder()
             .setShaderState(RenderStateShard.POSITION_COLOR_TEX_LIGHTMAP_SHADER)
             .setTextureState(new RenderStateShard.TextureStateShard(texture,true,false))
             .setTransparencyState(glow?(name.equals("her_summon_light")?RenderStateShard.ADDITIVE_TRANSPARENCY:RenderStateShard.LIGHTNING_TRANSPARENCY):RenderStateShard.NO_TRANSPARENCY)
             .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
             .setWriteMaskState(glow?RenderStateShard.COLOR_WRITE:RenderStateShard.COLOR_DEPTH_WRITE)
             .setCullState(RenderStateShard.NO_CULL)
             .setLightmapState(RenderStateShard.LIGHTMAP).createCompositeState(false));
    }
    public record Cue(HerSummonCastPayload data,long start){public double age(){return Math.max(0,(System.nanoTime()-start)/50_000_000d);}}
    private static final Map<Integer,Cue> ACTIVE=new LinkedHashMap<>();
    private record LearnedCue(HerSummonLearnedPayload data,long start){double age(){return Math.max(0,(System.nanoTime()-start)/50_000_000d);}}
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
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();if(mc.level==null){ACTIVE.clear();LEARNED.clear();return;}
        if(ACTIVE.isEmpty()&&LEARNED.isEmpty())return;
        Vec3 camera=e.getCamera().getPosition();PoseStack stack=e.getPoseStack();var buffers=mc.renderBuffers().bufferSource();
        stack.pushPose();stack.translate(-camera.x,-camera.y,-camera.z);Matrix4f pose=stack.last().pose();
        Iterator<Cue> it=ACTIVE.values().iterator();
        while(it.hasNext()){
            Cue c=it.next();HerSummonCastPayload d=c.data;double age=c.age(),t=age/d.length();
            if(t>=1){it.remove();continue;}if(camera.distanceToSqr(d.from())>128*128)continue;
            double envelope=Math.min(1,t*6)*Math.min(1,(1-t)*4);
            RenderType energy=d.kind()==dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.EarthItem.LASER_POINTER?GLOW:LUMEN;
            var glow=buffers.getBuffer(energy);Vec3 start=d.from(),end=d.to();
            if(d.phase()==0){
                var entity=mc.level.getEntity(d.actor());if(entity!=null)start=entity.position().add(0,entity.getBbHeight()*.68,0).add(entity.getLookAngle().scale(.45));
                int rgb=switch(d.kind()){case LASER_POINTER->0xff4048;case SPRAY->0xffe99f;case BATTERY_MOUSE->0xb8d3ff;case LIGHTER->0xffa044;case BANDAGE,PHARMACY_KIT->0x77dfff;case MOSQUITO_COIL->0xe6c64f;case ENERGY_TONIC->0x46c6ff;};
                Vec3 dir=end.subtract(start).normalize();if(dir.lengthSqr()<.1)dir=new Vec3(0,1,0);
                if(d.kind()==dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.EarthItem.SPRAY){
                    // Soft aerosol stream, not a solid laser: diverging tiny wisps during the windup.
                    var soft=buffers.getBuffer(SOFT);
                    Vec3 across=orthogonal(dir),up=dir.cross(across);
                    for(int i=0;i<15;i++){double f=(i/15d+t*.8)%1;double a=i*2.399;Vec3 p=start.add(dir.scale(.15+2.9*f)).add(across.scale(Math.cos(a)*f*.55)).add(up.scale(Math.sin(a)*f*.55));
                        flare(soft,pose,p,camera,.07+f*.28,0xffe6a8,(int)(65*envelope*(1-f))); }
                    buffers.endBatch(SOFT);
                    continue;
                }
                if(d.kind()==dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.EarthItem.BATTERY_MOUSE){
                    Vec3 u=orthogonal(dir),w=dir.cross(u);
                    for(int j=0;j<7;j++){
                        double a=j*2.399+t*7;Vec3 p=start.add(u.scale(Math.cos(a)*(.7-.35*t))).add(w.scale(Math.sin(a)*(.7-.35*t)));
                        electric(glow,pose,p,start,0x748dff,(int)(170*envelope),.025,3,j*37+(int)(age/2));
                    }
                    var soft=buffers.getBuffer(SOFT);flare(soft,pose,start,camera,.38+.24*t,0x907aff,(int)(95*envelope));
                    buffers.endBatch(SOFT);continue;
                }
                ring(glow,pose,start,dir,.22+.2*t,.025,rgb,(int)(80*envelope),30);
                ring(glow,pose,start,dir,.55*(1-t)+.10,.02,rgb,(int)(90*envelope),28);
                continue;
            }
            switch(d.kind()){
                case LASER_POINTER -> {
                    Vec3 dir=end.subtract(start).normalize();if(dir.lengthSqr()<.1)continue;
                    var core=buffers.getBuffer(CORE);
                    tube(core,pose,start,end,.038+.025*envelope,.035,0xffede7,255,14);
                    buffers.endBatch(CORE);glow=buffers.getBuffer(energy);
                    tube(glow,pose,start,end,.11,.075,0xff3012,(int)(170*envelope),14);
                    tube(glow,pose,start,end,.21,.13,0xff5832,(int)(50*envelope),14);
                    ring(glow,pose,end,dir,.20+t*1.0,.035,0xff6a35,(int)(120*(1-t)),32);
                    ring(glow,pose,start,dir,.15+t*.55,.025,0xffc282,(int)(110*(1-t)),32);
                    sparks(glow,pose,end,dir,t,0xffb963,12);
                }
                case SPRAY -> {
                    // Canon first aerosol: sudden shining pressure front, rounded gold blast and expanding ground wave.
                    Vec3 dir=end.subtract(start).normalize();if(dir.lengthSqr()<.1)continue;
                    double rise=1-Math.pow(1-Math.min(1,t*2.8),3);double decay=Math.pow(Math.max(0,1-t),1.25);
                    double rad=.24+4.1*rise;
                    Vec3 ground=end.add(0,-1.0,0),up=new Vec3(0,1,0);
                    var soft=buffers.getBuffer(SOFT);
                    flare(soft,pose,end,camera,rad*1.4,0xff910f,(int)(86*decay));
                    flare(soft,pose,end,camera,rad*.74,0xffe4a0,(int)(125*decay));
                    Vec3 u=orthogonal(dir),w=dir.cross(u);
                    for(int i=0;i<12;i++){double a=i*2.399,sz=.50+.28*(i%3);Vec3 center=end.add(u.scale(Math.cos(a)*rad*.54)).add(w.scale(Math.sin(a)*rad*.54)).add(dir.scale((i%3-1)*.3));
                        flare(soft,pose,center,camera,rad*sz*.55,i%2==0?0xff8d20:0xffde76,(int)(38*decay));}
                    buffers.endBatch(SOFT);glow=buffers.getBuffer(energy);
                    for(int i=0;i<3;i++)ring(glow,pose,ground,up,rad*(1+i*.19),.035+(1-t)*.075,0xffb34a,(int)(95*decay*(1-i*.22)),56);
                    ring(glow,pose,end,dir,rad*.84,.055,0xfff1b4,(int)(150*decay),64);
                    for(int band=0;band<3;band++){
                        for(int j=0;j<8;j++){
                            double a=j*Math.PI/4+band*.3+t*(band%2==0?1.2:-1.2);
                            double rr=rad*(.65+.20*band);
                            arc(glow,pose,end.add(dir.scale((band-1)*.35)),dir,rr,.035+.025*decay,a,.38+(j%3)*.045,0xffbd4a,(int)(185*decay),8);
                        }
                    }
                    // Release follows the aerosol's direction before the shockfront blooms.
                    double travel=Math.min(1,t*5);
                    if(t<.34){Vec3 front=start.lerp(end,travel);for(int j=0;j<9;j++){
                        double a=j*2.399+t*7;Vec3 of=u.scale(Math.cos(a)*(.05+j*.035)).add(w.scale(Math.sin(a)*(.05+j*.035)));
                        Vec3 f=front.add(of);tube(glow,pose,f.subtract(dir.scale(.22+j*.065)),f,.024,.006,0xffdc91,(int)(145*(1-t/.34)),5);
                    }}
                    // Sparse pressure-front streaks, varied radial motion instead of repeated identical tubes.
                    for(int i=0;i<18;i++){double a=i*2.399;Vec3 r=u.scale(Math.cos(a)).add(w.scale(Math.sin(a))).add(dir.scale(.12+((i%4)-1.5)*.13)).normalize();Vec3 p=end.add(r.scale(rad*(.58+i%4*.10)));
                        tube(glow,pose,p,p.add(r.scale(.32+1.3*(1-t))),.025,.008,0xffdc94,(int)(120*decay),5);}
                    sparks(glow,pose,end,dir,t,0xffcf6a,20);
                }
                case BATTERY_MOUSE -> {
                    Vec3 up=new Vec3(0,1,0);Vec3 top=end.add(0,9,0);
                    int epoch=(int)(age/2.5);
                    double pulse=.5+.5*Math.abs(Math.sin(age*.56));
                    // Deep violet sheath and pale branching cores, with individual strokes rather than a flat white disc.
                    double strike=Math.min(1,t*8)*Math.min(1,(1-t)*5);
                    electric(glow,pose,top,end,0x794cff,(int)(150*strike),.20+.08*pulse,12,epoch);
                    electric(glow,pose,top,end,0xc4c6ff,(int)(240*strike),.08+.025*pulse,12,epoch);
                    for(int branch=0;branch<6;branch++){
                        double a=branch*2.399+t*.7;
                        Vec3 from=top.lerp(end,.22+(branch%3)*.17);
                        Vec3 tip=end.add(Math.cos(a)*(1.2+branch%3*.6),.3+(branch%4)*.65,Math.sin(a)*(1.2+branch%3*.6));
                        electric(glow,pose,from,tip,0x9274f8,(int)(125*strike),.035,7,epoch+branch*13);
                    }
                    for(int branch=0;branch<5;branch++){
                        double a=branch*2.399-t*5;Vec3 from=end.add(Math.cos(a)*1.1,.7,Math.sin(a)*1.1);
                        Vec3 tip=end.add(Math.cos(a+.85)*(.65+branch*.08),-.65,Math.sin(a+.85)*(.65+branch*.08));
                        electric(glow,pose,from,tip,0xc4b3ff,(int)(180*envelope),.032,5,epoch+branch*17);
                    }
                    var soft=buffers.getBuffer(SOFT);
                    for(int j=1;j<=7;j++)flare(soft,pose,top.lerp(end,j/7d),camera,.36+.25*pulse,0x7460ed,(int)(65*strike));
                    flare(soft,pose,end,camera,1.55*Math.sin(Math.PI*Math.min(.95,t+.1)),0xb7adff,(int)(85*envelope));
                    buffers.endBatch(SOFT);glow=buffers.getBuffer(energy);
                    for(int k=0;k<3;k++){double f=(t+k*.24)%1;
                        ring(glow,pose,end.add(0,-1.1,0),up,.35+3.7*f,.04,0x8b6cfd,(int)(105*(1-f)*envelope),48);
                    }
                    sparks(glow,pose,end,up,t,0xb8e8ff,22);
                }
                case LIGHTER -> {
                    Vec3 dir=end.subtract(start).normalize();if(dir.lengthSqr()<.1)continue;
                    Vec3 across=dir.cross(new Vec3(0,1,0)).normalize();if(across.lengthSqr()<.1)across=new Vec3(1,0,0);
                    Vec3 up=across.cross(dir).normalize();
                    for(int strand=0;strand<5;strand++){
                        Vec3 previous=start;double phi=strand*2*Math.PI/5;
                        for(int seg=1;seg<=12;seg++){
                            double s=seg/12d,amp=(.15+1.05*s)*(Math.sin(s*Math.PI)*.7+.3);
                            double wave=phi+s*4.8-t*7;
                            Vec3 point=start.lerp(end,s).add(across.scale(Math.cos(wave)*amp)).add(up.scale(Math.sin(wave)*amp+.25*s));
                            int color=strand==0?0xffed8c:strand%2==0?0xff5f15:0xffa22e;
                            tube(glow,pose,previous,point,.16*(1-s)+.04,.13*(1-s)+.03,color,(int)(105*envelope),9);
                            previous=point;
                        }
                    }
                    ring(glow,pose,end,dir,.5+t*1.4,.045,0xff7528,(int)(90*(1-t)),40);
                    var soft=buffers.getBuffer(SOFT);
                    for(int i=0;i<8;i++){double f=(i/8d+t*.5)%1;Vec3 flameCenter=start.lerp(end,f).add(up.scale(.2+.4*f));flare(soft,pose,flameCenter,camera,.25+.7*f,i%2==0?0xff6b18:0xffbc4c,(int)(70*envelope));}
                    flare(soft,pose,end,camera,1.55,0xffa329,(int)(110*envelope));
                    buffers.endBatch(SOFT);glow=buffers.getBuffer(energy);
                    sparks(glow,pose,end,dir,t,0xffb21f,16);
                }
                case MOSQUITO_COIL -> {
                    // Original gold hexagonal protective field, spinning coil crest, cascading internal pulses.
                    Vec3 ground=end,up=new Vec3(0,1,0);
                    double radius=8*Math.min(1,t*5),rise=5*Math.min(1,t*6),fader=Math.min(1,t*8)*Math.min(1,(1-t)*5);
                    for(int k=0;k<6;k++){
                        double a=k*Math.PI/3,b=(k+1)*Math.PI/3;
                        Vec3 x=ground.add(radius*Math.cos(a),0,radius*Math.sin(a)),y=ground.add(radius*Math.cos(b),0,radius*Math.sin(b));
                        tube(glow,pose,x,y,.055,.055,0xffd160,(int)(185*fader),5);
                        tube(glow,pose,x.add(0,rise,0),y.add(0,rise,0),.037,.037,0xffd96e,(int)(140*fader),5);
                        quad(glow,pose,x,y,y.add(0,rise,0),x.add(0,rise,0),0xffca37,(int)(22*fader));
                        tube(glow,pose,x,x.add(0,rise,0),.025,.025,0xffd07a,(int)(130*fader),5);
                    }
                    for(int k=0;k<3;k++){double f=(t*2+k/3d)%1;ring(glow,pose,ground.add(0,f*rise,0),up,radius*.98,.035,0xffcb55,(int)(125*fader*(1-f)),60);}
                    Vec3 prev=ground.add(0,1.8,0);
                    for(int j=1;j<=70;j++){
                        double f=j/70d,a=f*Math.PI*6+t*1.4,r=f*.95;
                        Vec3 next=ground.add(Math.cos(a)*r,1.8,Math.sin(a)*r);
                        tube(glow,pose,prev,next,.038,.038,0xe3d96a,(int)(190*fader),6);prev=next;
                    }
                    // Six deterministic pulse events coincide with the field's sustained damage.
                    double pulse=(age%12)/12d;
                    for(int j=0;j<7;j++){
                        double a=j*2.399+Math.floor(age/12)*.8;
                        Vec3 point=ground.add(Math.cos(a)*radius*.68,0,Math.sin(a)*radius*.68);
                        ring(glow,pose,point,up,.15+1.55*pulse,.04,0xffdf8a,(int)(150*fader*(1-pulse)),28);
                        sparks(glow,pose,point.add(0,.2,0),up,pulse,0xffba4c,8);
                    }
                }
                case ENERGY_TONIC -> {
                    var tonicActor=mc.level.getEntity(d.actor());Vec3 torso=tonicActor==null?start:tonicActor.position().add(0,tonicActor.getBbHeight()*.5,0);
                    Vec3 dir=end.subtract(start).normalize();if(dir.lengthSqr()<.1)dir=new Vec3(0,1,0);
                    Vec3 up=new Vec3(0,1,0),u=orthogonal(dir),w=dir.cross(u);
                    for(int k=0;k<3;k++){
                        Vec3 prev=torso.add(0,-.9,0);
                        for(int j=1;j<=22;j++){double f=j/22d,a=f*Math.PI*3+k*2.094+t*12,r=.35+.38*Math.sin(f*Math.PI);
                            Vec3 next=torso.add(Math.cos(a)*r,-.9+2.2*f,Math.sin(a)*r);
                            tube(glow,pose,prev,next,.045*(1-f)+.018,.02,0x4798ff,(int)(160*envelope),6);prev=next;}
                    }
                    double front=Math.min(1,t*4.5);
                    if(t<.52){
                        Vec3 tip=start.lerp(end,front);
                        for(int j=0;j<7;j++){double a=j*2.399+t*3;Vec3 off=u.scale(Math.cos(a)*.46*front).add(w.scale(Math.sin(a)*.46*front));
                            tube(glow,pose,tip.subtract(dir.scale(.45+front*1.4)).add(off),tip.add(off),.065,.016,0x8edfff,(int)(200*envelope),8);}
                        ring(glow,pose,tip,dir,.45+front, .05,0x7cdfff,(int)(180*envelope),36);
                    }
                    if(t>.18)ring(glow,pose,end,dir,.3+3.4*t,.045,0x70d5ff,(int)(160*(1-t)),48);
                    var soft=buffers.getBuffer(SOFT);
                    flare(soft,pose,torso,camera,.95,0x2580ff,(int)(65*envelope));
                    if(t>.18)flare(soft,pose,end,camera,1.6*(1-t)+.1,0x90dfff,(int)(100*envelope));
                    buffers.endBatch(SOFT);glow=buffers.getBuffer(energy);
                }
                case BANDAGE,PHARMACY_KIT -> {
                    Vec3 feet=end.add(0,-1.2,0),up=new Vec3(0,1,0);
                    boolean major=d.kind()==dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.EarthItem.PHARMACY_KIT;
                    double radius=major?1.05:.48;
                    ring(glow,pose,feet,up,radius*(.65+.35*t),.024,0x77eeff,(int)(115*envelope),40);
                    ring(glow,pose,feet.add(0,1.45*t,0),up,radius,.035,0x8df8ee,(int)(110*envelope),36);
                    if(!major){
                        Vec3 prior=feet.add(radius,0,0);
                        for(int j=1;j<=30;j++){double f=j/30d,a=f*Math.PI*4+t*4;Vec3 p=feet.add(Math.cos(a)*radius,f*1.8,Math.sin(a)*radius);tube(glow,pose,prior,p,.024,.024,0xd6ffde,(int)(90*envelope),6);prior=p;}
                    }
                    if(major){
                        var soft=buffers.getBuffer(SOFT);
                        flare(soft,pose,end,camera,1.9,0x69f9d7,(int)(105*envelope));
                        flare(soft,pose,end.add(0,.75,0),camera,.76,0xfff3b9,(int)(90*envelope));
                        buffers.endBatch(SOFT);glow=buffers.getBuffer(energy);
                        tube(glow,pose,feet,feet.add(0,5.0,0),.66,.34,0x71ddff,(int)(38*envelope),20);
                        tube(glow,pose,feet,feet.add(0,4,0),.22,.11,0xd4fcff,(int)(100*envelope),20);
                        ring(glow,pose,feet.add(0,2.2,0),up,.9,.025,0xa4f6ea,(int)(85*envelope),36);
                    }
                    sparks(glow,pose,feet.add(0,1.1,0),up,t,0xc5f8ff,major?14:7);
                }
            }
        }
        Iterator<LearnedCue> lit=LEARNED.values().iterator();
        while(lit.hasNext()){
            LearnedCue cue=lit.next();HerSummonLearnedPayload d=cue.data;double age=cue.age(),t=age/d.length();
            if(t>=1){lit.remove();continue;}if(camera.distanceToSqr(d.from())>128*128)continue;
            var beam=buffers.getBuffer(LUMEN);
            boolean blade=d.kind()==LearnedMove.MAGICAL_BLADE;
            Vec3 start=d.from(),end=d.to(),dir=end.subtract(start).normalize();if(dir.lengthSqr()<.1)continue;
            Vec3 across=orthogonal(dir),up=dir.cross(across),vertical=new Vec3(0,1,0);
            double fade=Math.min(1,t*8)*Math.min(1,(1-t)*4.5);
            if(d.phase()==0){
                // Gather imported-world mana along the actually equipped weapon or around the bare hand.
                var casterEntity=mc.level.getEntity(d.actor());if(casterEntity!=null)start=casterEntity.position().add(0,casterEntity.getBbHeight()*.72,0).add(casterEntity.getLookAngle().scale(.50));
                for(int j=0;j<9;j++){
                    double a=j*2.399+t*8,r=(.75-.48*t)*(1+j%3*.15);
                    Vec3 p=start.add(across.scale(Math.cos(a)*r)).add(up.scale(Math.sin(a)*r)).add(dir.scale(.12+j%3*.23));
                    tube(beam,pose,p,p.lerp(start,.31),.025,.007,0x73c5ff,(int)(180*fade),6);
                }
                var soft=buffers.getBuffer(SOFT);flare(soft,pose,start,camera,.48+.4*t,0x338ded,(int)(100*fade));buffers.endBatch(SOFT);
                continue;
            }
            // The travelling cyan crescent is a curved blade, not another projectile beam.
            if(blade){
                double travel=Math.min(1,t*3.6),r=.55+2.2*travel;
                Vec3 center=start.lerp(end,travel);
                Vec3 tilt=dir.add(up.scale(.32)).normalize();
                double alpha=fade*Math.max(.08,1-Math.max(0,t-.26)*1.6);
                if(t<.73){
                    for(int k=0;k<3;k++){
                        double offset=(k-1)*.20;Vec3 p=center.add(dir.scale(offset));
                        arc(beam,pose,p,tilt,r+k*.08,.065+k*.04,-1.35+t*.42,2.7, k==0?0xefffff:0x5595ff,(int)((k==0?245:130)*alpha),48);
                    }
                    for(int j=0;j<10;j++){
                        double a=-1.35+j*.30;Vec3 p=center.add(across.scale(Math.cos(a)*r)).add(up.scale(Math.sin(a)*r));
                        tube(beam,pose,p.subtract(dir.scale(.6+1.2*travel)),p,.012,.043,0x78d7ff,(int)(175*alpha),6);
                    }
                }
                if(t>.23){
                    double q=(t-.23)/.77,flash=Math.sin(Math.PI*Math.min(1,q*2));
                    Vec3 cut=across.scale(.72).add(up.scale(.69)).normalize();
                    tube(beam,pose,end.subtract(cut.scale(2.8+2.5*q)),end.add(cut.scale(2.8+2.5*q)),.105,.045,0x85caff,(int)(220*(1-q)),8);
                    tube(beam,pose,end.subtract(cut.scale(2.6+2.5*q)),end.add(cut.scale(2.6+2.5*q)),.033,.019,0xe9ffff,(int)(240*(1-q)),8);
                    ring(beam,pose,end.add(0,-.85,0),vertical,.5+4.5*q,.045,0x6dbafb,(int)(150*(1-q)),64);
                    var soft=buffers.getBuffer(SOFT);flare(soft,pose,end,camera,1.2+q*1.6,0x388fff,(int)(82*flash));buffers.endBatch(SOFT);
                }
            }else{
                double rad=.4+3.4*t;
                ring(beam,pose,end,dir,rad,.065,0x88d8ff,(int)(190*fade),48);
                ring(beam,pose,end.add(0,-.75,0),vertical,rad*1.2,.05,0x5fa0ff,(int)(120*fade),48);
                for(int j=0;j<14;j++){
                    double a=j*2.399;Vec3 r=across.scale(Math.cos(a)).add(up.scale(Math.sin(a))).add(dir.scale(.6)).normalize();
                    Vec3 p=end.add(r.scale(rad));tube(beam,pose,p.subtract(r.scale(.5*(1-t))),p,.012,.032,0xb7e9ff,(int)(190*fade),5);
                }
                var soft=buffers.getBuffer(SOFT);flare(soft,pose,end,camera,1.6*(1-t)+.2,0x55aaff,(int)(115*fade));buffers.endBatch(SOFT);
            }
        }
        buffers.endBatch(SOFT);buffers.endBatch(LUMEN);buffers.endBatch(GLOW);buffers.endBatch(CORE);stack.popPose();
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
    private static void arc(VertexConsumer v,Matrix4f m,Vec3 p,Vec3 normal,double radius,double width,double from,double span,int rgb,int alpha,int sides){
        if(alpha<=0||radius<=0)return;
        Vec3 d=normal.normalize(),u=orthogonal(d),w=d.cross(u);
        for(int k=0;k<sides;k++){
            double a=from+span*k/sides,b=from+span*(k+1)/sides;
            Vec3 q=u.scale(Math.cos(a)).add(w.scale(Math.sin(a))),z=u.scale(Math.cos(b)).add(w.scale(Math.sin(b)));
            quad(v,m,p.add(q.scale(radius-width)),p.add(q.scale(radius+width)),p.add(z.scale(radius+width)),p.add(z.scale(radius-width)),rgb,alpha);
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
