package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.client.shadow.DiabloFluidScenes;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import java.util.LinkedHashMap;
import java.util.Map;

/** Forbidden Seal textures staged like the approved V48 cast: one upright seal in front
 * of the caster during the charge, the spell passing out through its center, then a
 * quick shrink back into that center after release. */
public final class CrossReverieSealRenderer {
    private CrossReverieSealRenderer(){}
    static final ResourceLocation BACKING=tex("barrier/seal_ink_backing");
    private static ResourceLocation tex(String n){return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/cross_reverie/"+n+".png");}

    /** Texture for pages drawn here. Dark Press keeps its own path. */
    public static String seal(Page p){
        if(p==null)return null;
        return switch(p){
            case FLIGHT->"flight_magic";
            case MULTIPLEX_MAGIC,GRAVITY_ABYSS->"gravity_abyss_hexagram";
            case DARK_ARC_SEEK->"dark_arc_seek_sky";
            case BLACK_HOLE_ARROW->"black_hole_arrow_pentagram";
            case CROSS_BLIZZARD->"cross_blizzard";
            case ABSOLUTE_ZERO->"absolute_zero_clean";
            case SHINING_LANCE->"shining_lance_v2";
            case DARKNESS_LANCE->"darkness_lance_v2";
            case ANNIHILATION_SPHERE->"annihilation_hexagram";
            case APOCALYPSE_ABYSS->"apocalypse_sky";
            case ABYSSAL_THRONE,WHITE_NOVA,INFINITY_DETONATION,NARAKU,FLARE_BURST->p.id();
            default->null;
        };
    }
    public static boolean replaces(Page p){return seal(p)!=null;}

    /** A held dark or ice form shows the seal of the form it would release. */
    public static Page shown(Page page,int phase,double age){
        if(phase!=CrossReverieCue.CHARGE)return page;
        long held=(long)age;
        Page form=CrossReverieAttackProfiles.darkForm(page,held);
        if(form==Page.FREEZE_ZONE&&held>=CrossReverieAttackProfiles.FREEZIA_HOLD_TICKS)return Page.ABSOLUTE_ZERO;
        return form;
    }
    private static double formAge(Page page,Page form,double age){
        if(form==page)return age;
        double at=switch(form){
            case BLACK_HOLE_ARROW->CrossReverieAttackProfiles.DARK_ARROW_HOLD;
            case GRAVITY_ABYSS->CrossReverieAttackProfiles.DARK_GRAVITY_HOLD;
            case ABSOLUTE_ZERO->CrossReverieAttackProfiles.FREEZIA_HOLD_TICKS;
            default->0;
        };
        return Math.max(0,age-at);
    }

    /** Front seal radius in blocks, by presentation tier. */
    static double radius(Page p){
        return switch(CrossReverieRules.category(p)){
            case BOSS_BUSTER->3.0;
            case BIOME_BUSTER->4.0;
            case WORLD_BUSTER->5.4;
            default->switch(p){
                case DARK_ARC_SEEK->.8;
                case BLACK_HOLE_ARROW->1.6;
                case ABSOLUTE_ZERO,FLARE_BURST->1.7;
                case SHINING_LANCE,DARKNESS_LANCE->1.8;
                case GRAVITY_ABYSS->2.0;
                case NARAKU->2.4;
                case INFINITY_DETONATION->2.9;
                default->1.3;
            };
        };
    }
    private static boolean upright(Page p){return p==Page.NARAKU||p==Page.SHINING_LANCE||p==Page.DARKNESS_LANCE||p==Page.FLIGHT||p==Page.WHITE_NOVA;}
    private static double spin(Page p,double age){
        if(upright(p)||p==Page.ABYSSAL_THRONE)return .12*Math.sin(age*.05);
        double speed=switch(p){case GRAVITY_ABYSS->-.05;case BLACK_HOLE_ARROW->-.06;case DARK_ARC_SEEK->-.08;case FLARE_BURST->-.06;case ABSOLUTE_ZERO->.02;default->-.035;};
        return age*speed;
    }

    private record Key(int caster,int nonce){}
    private record Front(Page page,ClientLevel level,Vec3 at,Vec3 normal,double r,long start,double held){}
    private static final Map<Key,Front> FRONTS=new LinkedHashMap<>();
    private static final Map<Key,Long> RELEASED=new LinkedHashMap<>();

    private static Vec3 flat(Vec3 v){Vec3 f=v.multiply(1,0,1);return f.lengthSqr()<1e-5?new Vec3(0,0,1):f.normalize();}
    /** Where the fluid renderer visibly starts each spell from the caster. */
    private static Vec3 muzzle(Page p,Vec3 feet,Vec3 fwd,double eye){
        return switch(p){
            case BLACK_HOLE_ARROW,GRAVITY_ABYSS,DARK_ARC_SEEK->feet.add(0,1.62,0);
            case WHITE_NOVA->new Vec3(feet.x+fwd.x*.82-fwd.z*.40,feet.y+1.52,feet.z+fwd.z*.82+fwd.x*.40);
            case DARKNESS_LANCE->new Vec3(feet.x+fwd.x*.82+fwd.z*.49,feet.y+1.36,feet.z+fwd.z*.82-fwd.x*.49);
            case SHINING_LANCE,FLARE_BURST,ABSOLUTE_ZERO,NARAKU->new Vec3(feet.x+fwd.x*.82-fwd.z*.49,feet.y+1.36,feet.z+fwd.z*.82+fwd.x*.49);
            default->feet.add(0,eye,0);
        };
    }
    private static boolean projectile(Page p){return p==Page.SHINING_LANCE||p==Page.DARKNESS_LANCE;}

    /** Records a release once per cast so the front seal outlives a very short flight cue. */
    public static void receive(CrossReverieCue c,ClientLevel level,Entity actor,Vec3 feet,Vec3 direction){
        if(actor==null||!replaces(c.page())||c.page()==Page.FLIGHT||c.phase()<CrossReverieCue.DESCENT)return;
        if(c.page()==Page.ABYSSAL_THRONE||c.page()==Page.APOCALYPSE_ABYSS||c.page()==Page.FLARE_BURST||c.page()==Page.ABSOLUTE_ZERO||CrossReverieAttackProfiles.darkFamily(c.page())||c.page()==Page.ANNIHILATION_SPHERE||c.page()==Page.CROSS_BLIZZARD)return;
        long now=level.getGameTime();
        RELEASED.entrySet().removeIf(e->now-e.getValue()>400||now<e.getValue());
        Key k=new Key(c.caster(),c.nonce());
        if(RELEASED.putIfAbsent(k,now)!=null)return;
        Page p=c.page();
        Vec3 fwd=flat(direction),target=new Vec3(c.x(),c.y(),c.z());
        Vec3 m=muzzle(p,feet,fwd,actor.getEyeHeight());
        Vec3 axis=target.subtract(m);axis=axis.lengthSqr()<1e-4?fwd:axis.normalize();
        double r=radius(p),dist=Math.max(.6,target.distanceTo(m));
        Vec3 at,n;
        if(projectile(p)){
            double along=Math.min(dist*.5,2.3);
            at=m.add(axis.scale(along));n=axis;
        }else{
            double reach=Math.hypot(target.x-feet.x,target.z-feet.z);
            Vec3 h=reach<.5?fwd:flat(target.subtract(feet));
            double along=reach<.5?1.3+r*.45:Math.min(Math.max(.8,reach*.6),1.3+r*.45);
            double y=height(p,r,m.y-feet.y);
            // Sit on the same line the spell leaves along whenever that line is usable.
            Vec3 base=CrossReverieRules.buster(p)||p==Page.INFINITY_DETONATION?feet.add(0,y,0):new Vec3(m.x,feet.y+y,m.z);
            at=base.add(h.scale(along));n=h;
            if(p==Page.WHITE_NOVA){
                                at=m.add(h.scale(Math.min(dist*.4,2.2))).add(0,.6,0);n=h;
            }
        }
        double held=projectile(p)?5:8;
        if(p==Page.WHITE_NOVA){
            // Sit exactly on the star's path and hold until the star has crossed it.
            double travel=Math.max(1,c.phase()==CrossReverieCue.DESCENT?c.ticks():64);
            double want=Math.min(2.4,Math.hypot(target.x-m.x,target.z-m.z)*.4);
            held=travel*.55;
            held=travel*.3;
            for(double t=0;t<=travel*.3;t+=.25){
                double[] s=CrossReverieAttackProfiles.whiteNovaPath(t,travel,m.x,m.y,m.z,target.x,target.y,target.z);
                at=new Vec3(s[0],s[1],s[2]);
                if(Math.hypot(s[0]-m.x,s[2]-m.z)>=want){held=t+2;break;}
            }
            n=flat(target.subtract(m));
        }
        FRONTS.put(k,new Front(p,level,at,n,frontRadius(p),now,held));
        while(FRONTS.size()>16)FRONTS.remove(FRONTS.keySet().iterator().next());
    }
    /** White Nova's star flies low, so its front seal is sized to that path; the biome-scale seal returns on impact. */
    private static double frontRadius(Page p){return p==Page.WHITE_NOVA?2.3:radius(p);}
    private static double height(Page p,double r,double muzzleY){
        return Math.max(muzzleY,r>2.5?r*.92:r*.85);
    }

    public static void renderReleased(RenderLevelStageEvent event){
        if(FRONTS.isEmpty())return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null){FRONTS.clear();return;}
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var it=FRONTS.values().iterator();
        while(it.hasNext()){
            Front f=it.next();
            double age=mc.level.getGameTime()-f.start()+partial;
            double shrink=ease((age-f.held())/(f.page()==Page.WHITE_NOVA?6:8));
            if(f.level()!=mc.level||age<0||shrink>=1){it.remove();continue;}
            double open=1;
            Frame fr=frame(event,f.page(),age+30,1);
            fr.layer(f.at(),f.normal(),f.r()*open*(1-shrink),1-shrink*.5);
        }
    }

    private static Frame frame(RenderLevelStageEvent event,Page p,double age,double alpha){
        Minecraft mc=Minecraft.getInstance();
        boolean calm=mc.options.hideLightningFlash().get()||mc.options.screenEffectScale().get()<.35;
        return new Frame(mc.renderBuffers().bufferSource(),event.getPoseStack().last().pose(),event.getCamera().getPosition(),tex(seal(p)),p,age,alpha*(calm?.7:1),calm);
    }

    public static void draw(RenderLevelStageEvent event,CrossReverieCue c,float age,Entity actor,Vec3 feet,Vec3 heading){
        Page page=shown(c.page(),c.phase(),c.phase()==CrossReverieCue.CHARGE?CrossReverieAttackProfiles.cappedHold(c.page(),age,c.radius()):age);
        if(!replaces(page)&&!(c.page()==Page.FREEZE_ZONE&&c.phase()==CrossReverieCue.CHARGE))return;
        if(c.page()==Page.SHINING_LANCE&&c.phase()==CrossReverieCue.CHARGE){
            Page form=CrossReverieAttackProfiles.lanceForm(c.page(),(long)CrossReverieAttackProfiles.cappedHold(c.page(),age,c.radius()));
            Vec3 f=flat(heading);
            if(form==Page.ANNIHILATION_SPHERE){
                double k=ease((age-CrossReverieAttackProfiles.LANCE_ANNIHILATION_HOLD+1)/4);
                frame(event,form,age,k).layer(feet.add(f.scale(2.4)).add(0,1.8,0),f,1.6+.4*k,1);
                return;
            }
            Vec3 m=muzzle(form,feet,f,actor.getEyeHeight());
            double start=form==Page.DARKNESS_LANCE?CrossReverieAttackProfiles.LANCE_DARK_HOLD:0;
            double k=ease((age-start+1)/4);
            frame(event,form,age,k).layer(m.add(f.scale(2.3)),f,(form==Page.DARKNESS_LANCE?1.5:1.1)*(.7+.3*k),1);
            return;
        }
        if(c.phase()==CrossReverieCue.CHARGE&&CrossReverieAttackProfiles.iceFamily(c.page())){
            Vec3 f=flat(heading);
            Vec3 m=muzzle(Page.ABSOLUTE_ZERO,feet,f,actor.getEyeHeight());
            boolean close=c.page()==Page.ABSOLUTE_ZERO||closeTarget(actor);
            Frame ice=frame(event,Page.ABSOLUTE_ZERO,age,ease(age/4));
            if(close){
                double[] o=DiabloFluidScenes.palm(feet.x,feet.y,feet.z,f.x,f.z);
                double k=ease((age-6)/6);
                ice.layer(new Vec3(o[0],o[1],o[2]).add(f.scale(.6)),f,.75*k,k);
            }
            else ice.layer(m.add(f.scale(.4)),f,.35+.15*ease(age/CrossReverieAttackProfiles.FREEZIA_HOLD_TICKS),.9);
            if(age>=(close?40:20)){
                double H=CrossReverieAttackProfiles.FREEZIA_HOLD_TICKS,from=close?40:20;
                double merge=ease((age-(H-15))/15);
                Vec3 sky=feet.add(0,7.8,0);
                for(int i=0;i<6;i++){
                    double show=ease((age-from-i*(close?1:3))/6)*(1-merge);
                    double g=i*Math.PI/3+age*.025,d=6*(1-merge);
                    ice.ground(sky.add(Math.cos(g)*d,0,Math.sin(g)*d),1.6+merge,show);
                }
                if(merge>0)ice.ground(sky,2+10*merge,merge);
            }
            return;
        }
        if(CrossReverieAttackProfiles.darkFamily(c.page())){dark(event,c,age,feet,flat(heading));return;}
        if(c.page()==Page.ABYSSAL_THRONE){
            if(!dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_SEALS))return;
            if(c.phase()==CrossReverieCue.CHARGE){double k=ease(age/20);frame(event,page,age*.4,k).ground(feet.add(0,.08,0),1+5*k,1);return;}
            if(c.phase()!=CrossReverieCue.DESCENT)return;
            double T=age*CrossReverieAttackProfiles.THRONE_DURATION/Math.max(1,c.ticks()),r=c.radius();
            Vec3 at=new Vec3(c.x(),c.y(),c.z());
            if(T>=CrossReverieAttackProfiles.THRONE_SPACE&&T<CrossReverieAttackProfiles.THRONE_VERDICT&&dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_SPACE)&&CrossReverieCinematics.throneFilm(c.caster(),c.nonce()))return;
            double s=ease((T-CrossReverieAttackProfiles.THRONE_SEAL)/20);
            if(s>0){
                // Tilted toward the caster's front so the whole crown-and-throne seal reads.
                Vec3 f=flat(heading),seal=at.add(f.scale(-r*.5)).add(0,DiabloFluidScenes.throneSkyHeight(r),0);
                frame(event,page,age*.3,s).layer(seal,f,r*.21*s,1);
            }
            double l=ease((T-CrossReverieAttackProfiles.THRONE_LOCK)/10)*(1-ease((T-CrossReverieAttackProfiles.THRONE_VERDICT+4)/4));
            if(l>0){
                Frame v=frame(event,page,age,l);
                for(double[] e:dev.yucktheslime.tensurahearthwright.client.shadow.DiabloFluidRenderer.throneVictims(Minecraft.getInstance().level,c,event.getPartialTick().getGameTimeDeltaPartialTick(false))){
                    double w=Math.max(1.2,e[3]*2);
                    v.ground(new Vec3(e[0],e[1]+.1,e[2]),w*l,1);
                    v.ground(new Vec3(e[0],e[1]+e[4]+1,e[2]),w*.7*l,.8);
                }
            }
            return;
        }
        // Annihilation Sphere charges with the twin lances; its seal flashes only after the pierce.
        if(c.page()==Page.ANNIHILATION_SPHERE&&c.phase()!=CrossReverieCue.DESCENT)return;
        if(c.page()==Page.FLARE_BURST){
            if(c.phase()==CrossReverieCue.IMPACT)return;
            Vec3 f=flat(heading);
            boolean staff=actor instanceof net.minecraft.world.entity.LivingEntity l&&(l.getMainHandItem().is(dev.yucktheslime.tensurahearthwright.registry.ModItems.CROSS_REVERIE_STAFF.get())||l.getOffhandItem().is(dev.yucktheslime.tensurahearthwright.registry.ModItems.CROSS_REVERIE_STAFF.get()));
            double[] o=staff?DiabloFluidScenes.staffGem(feet.x,feet.y,feet.z,f.x,f.z):DiabloFluidScenes.palm(feet.x,feet.y,feet.z,f.x,f.z);
            Vec3 gem=new Vec3(o[0],o[1],o[2]);
            Vec3 d=c.phase()==CrossReverieCue.CHARGE?f:new Vec3(c.x(),c.y()+1,c.z()).subtract(gem);
            if(d.lengthSqr()<1e-4)d=f;
            d=d.normalize();
            double k=c.phase()==CrossReverieCue.CHARGE?1:1-ease((age-c.ticks()+4)/4);
            frame(event,page,age,k).layer(gem.add(d.scale(DiabloFluidScenes.STAFF_SEAL_GAP)),d,.9*(.4+.6*k),1);
            return;
        }
        if(c.page()==Page.CROSS_BLIZZARD){
            if(c.phase()!=CrossReverieCue.DESCENT)return;
            double T=age*CrossReverieAttackProfiles.BLIZZARD_BEAM/Math.max(1,c.ticks());
            double k=1-ease((T-11)/3);
            Vec3 f=flat(heading);
            double[] o=DiabloFluidScenes.blizzardTip(feet.x,feet.y,feet.z,f.x,f.z);
            Vec3 tip=new Vec3(o[0],o[1],o[2]),d=new Vec3(c.x(),c.y()+.2,c.z()).subtract(tip);
            if(d.lengthSqr()<1e-4)return;
            d=d.normalize();
            frame(event,page,age,k).layer(tip.add(d.scale(1.2)),d,.85*(.4+.6*k),1);
            return;
        }
        int phase=c.phase();
        int life=Math.max(1,DiabloFluidScenes.visualLife(c.page(),phase,c.ticks()));
        Minecraft mc=Minecraft.getInstance();
        Vec3 fwd=flat(heading);
        Vec3 target=new Vec3(c.x(),c.y(),c.z());
        double r=radius(page);
        if(phase==CrossReverieCue.CHARGE){
            double local=formAge(c.page(),page,age);
            double grow=ease(local/Math.max(3,Math.min(12,page.chargeTicks*.4+3)));
            Vec3 look=heading.lengthSqr()<1e-5?fwd:heading.normalize();
            Frame f=frame(event,page,age,grow);
            if(page==Page.FLIGHT){f.ground(feet.add(0,.06,0),r*(.3+.7*grow),1);return;}
            Vec3 m=muzzle(page,feet,fwd,actor.getEyeHeight());
            double size=r*(.25+.75*grow)*(.85+.15*ease(local/Math.max(1,page.chargeTicks)));
            Vec3 at,n;
            if(projectile(page)){
                n=look.normalize();at=m.add(n.scale(2.3));
            }else{
                double y=height(page,r,m.y-feet.y);
                Vec3 base=CrossReverieRules.buster(page)||page==Page.INFINITY_DETONATION?feet.add(0,y,0):new Vec3(m.x,feet.y+y,m.z);
                at=base.add(fwd.scale(1.3+r*.45));n=fwd;
                if(page==Page.WHITE_NOVA){
                    at=m.add(fwd.scale(2.4)).add(0,.4,0);
                    size*=frontRadius(page)/r;
                }
            }
            boolean first=actor==mc.player&&mc.options.getCameraType().isFirstPerson()&&!CrossReverieCinematics.abyssLetterbox();
            f.layer(at,n,size,first?.85:1);
            if(page==Page.ABSOLUTE_ZERO&&age>=30){
                double merge=ease((age-48)/17);
                Vec3 sky=feet.add(0,7.8,0);
                for(int i=0;i<6;i++){
                    double show=ease((age-30-i*2)/7)*(1-merge);
                    double g=i*Math.PI/3+age*.025,d=6*(1-merge);
                    f.ground(sky.add(Math.cos(g)*d,0,Math.sin(g)*d),2.1+merge,show);
                }
                if(merge>0)f.ground(sky,2+10*merge,merge);
            }
            return;
        }
        double open=ease(age/Math.min(8,Math.max(2,life*.3)));
        double tail=Math.min(10,life*.3);
        double close=ease((age-(life-tail))/tail);
        double k=(.35+.65*open)*(1-close);
        Frame f=frame(event,page,age,open*(1-close*.5));
        switch(page){
            case APOCALYPSE_ABYSS->{
                double rr=Math.max(7,Math.min(10,c.radius())),h=CrossReverieAttackProfiles.APOCALYPSE_HEIGHT;
                if(phase==CrossReverieCue.DESCENT){
                    double T=age*CrossReverieAttackProfiles.APOCALYPSE_DURATION/Math.max(1,c.ticks());
                    double s=ease(age/8);
                    frame(event,page,age*.5,s).ground(target.add(0,h,0),rr*1.15*(.4+.6*s),1);
                    double g=ease((T-CrossReverieAttackProfiles.APOCALYPSE_GROUND)/12);
                    if(g>0){
                        Frame base=frame(event,page,0,g);
                        new Frame(base.buf,base.m,base.cam,tex("apocalypse_ground"),page,0,base.alpha,base.calm).ground(target.add(0,.1,0),rr*1.22*(.6+.4*g),1);
                    }
                }else{
                    double hold=1-ease((age-8)/4);
                    if(hold>0)frame(event,page,(age+CrossReverieAttackProfiles.APOCALYPSE_DURATION)*.5,hold).ground(target.add(0,h,0),rr*1.15,1);
                }
            }
            case ABSOLUTE_ZERO->{
                if(c.radius()<16&&(phase==CrossReverieCue.DESCENT||age<12)){
                    Vec3 h=flat(target.subtract(feet));
                    double[] o=DiabloFluidScenes.palm(feet.x,feet.y,feet.z,h.x,h.z);
                    double s=phase==CrossReverieCue.DESCENT?1:1-ease((age-4)/8);
                    frame(event,page,age+30,s).layer(new Vec3(o[0],o[1],o[2]).add(h.scale(.6)),h,.8*(.4+.6*s),1);
                }
                if(c.radius()>=16)f.ground(target.add(0,7.8,0),12*(phase==CrossReverieCue.DESCENT?1:1-close),phase==CrossReverieCue.DESCENT?1:1-close*.5);

            }
            case WHITE_NOVA->{} // the front seal fades out early in the fall; nothing sits over the dome
            case ANNIHILATION_SPHERE->{
                double T=age*CrossReverieAttackProfiles.ANNIHILATION_DURATION/Math.max(1,c.ticks());
                double s0=CrossReverieAttackProfiles.ANNIHILATION_SEAL;
                double flash=ease((T-s0)/2)*(1-ease((T-s0-10)/6));
                if(flash<=0)return;
                Vec3 h=flat(target.subtract(feet));
                // White hexagram seal, about caster height.
                frame(event,page,age,flash).layer(feet.add(h.scale(1.6)).add(0,1.05,0),h,1.05*(.6+.4*flash),1);
            }
            case INFINITY_DETONATION->f.ground(target.add(0,.1,0),(phase==CrossReverieCue.DESCENT?5:8)*k,1);
            case NARAKU->f.ground(target.add(0,.08,0),6*k,1);
            case FLARE_BURST->f.ground(target.add(0,.08,0),5*k,1);
            case FLIGHT->f.ground(feet.add(0,.06,0),r*k,1);
            default->{}
        }
    }

    /** Dark family seals: sky ring for Dark Arc Seek, ground pentagram for Black Hole Arrow,
     * giant rear seal and impact stamp for Gravity Abyss, and the chain's gate, arrow and well seals for Multiplex. */
    private static void dark(RenderLevelStageEvent event,CrossReverieCue c,double age,Vec3 feet,Vec3 f){
        Page page=c.page();
        int AR=CrossReverieAttackProfiles.ABYSS_ARROW,RE=CrossReverieAttackProfiles.ABYSS_REAR,BM=CrossReverieAttackProfiles.MULTIPLEX_BEAM;
        double SR=CrossReverieAttackProfiles.SKY_VORTEX_RADIUS;
        if(c.phase()==CrossReverieCue.CHARGE){
            Page form=page==Page.DARK_ARC_SEEK?CrossReverieAttackProfiles.darkForm(page,(long)CrossReverieAttackProfiles.cappedHold(page,age,c.radius())):page;
            double start=page!=Page.DARK_ARC_SEEK?0:form==Page.MULTIPLEX_MAGIC?80:form==Page.GRAVITY_ABYSS?40:form==Page.BLACK_HOLE_ARROW?18:0;
            double next=page!=Page.DARK_ARC_SEEK?Math.max(1,page.chargeTicks):form==Page.MULTIPLEX_MAGIC?110:form==Page.GRAVITY_ABYSS?80:form==Page.BLACK_HOLE_ARROW?40:18;
            double base=form==Page.MULTIPLEX_MAGIC?2.2:form==Page.GRAVITY_ABYSS?1.6:form==Page.BLACK_HOLE_ARROW?1.1:.6;
            frame(event,form,age,ease((age-start+1)/3)).layer(feet.add(f.scale(1.2+base*.5)).add(0,Math.max(1.4,base*.8),0),f,base*(.8+.25*ease((age-start)/(next-start))),.9);
            return;
        }
        Vec3 t=new Vec3(c.x(),c.y(),c.z());
        Vec3 h=page==Page.GRAVITY_ABYSS||page==Page.MULTIPLEX_MAGIC?flat(t.subtract(feet)):f;
        double[] sv=DiabloFluidScenes.skyVortex(feet.x,feet.y,feet.z,h.x,h.z);
        Vec3 sky=new Vec3(sv[0],sv[1]-.2,sv[2]);
        if(c.phase()!=CrossReverieCue.DESCENT)return;
        switch(page){
            case DARK_ARC_SEEK->{
                double k=ease((age-5)/6)*(1-ease((age-(c.ticks()-10))/10))*(1-.65*ease((age-14)/10));
                frame(event,page,age,k).ground(sky,SR*1.25*(.3+.7*k),1);
            }
            case BLACK_HOLE_ARROW->{
                double k=ease((age+1)/4)*(1-ease((age-CrossReverieAttackProfiles.ARROW_DELAY-8)/8));
                frame(event,page,age,k).ground(feet.add(0,.07,0),2.2*(.3+.7*k),1);
            }
            case GRAVITY_ABYSS->{
                double k=ease((age+1)/3)*(1-ease((age-18)/8));
                if(k>0)frame(event,page,age,k).layer(feet.add(h.scale(-3)).add(0,4.5,0),h,4.5*(.5+.5*k),1);
                Vec3 body=t.add(0,1-CrossReverieAttackProfiles.WELL_HIGH,0).add(h.scale(-CrossReverieAttackProfiles.WELL_BEHIND));
                stamp(event,age-18,24,body.add(h.scale(-dev.yucktheslime.tensurahearthwright.client.shadow.DiabloFluidRenderer.victimRadius(Minecraft.getInstance().level,body,c.caster()))),h,1.3);
            }
            case MULTIPLEX_MAGIC->{
                double[] g0=CrossReverieAttackProfiles.chainGate(feet.x,feet.y,feet.z,t.x,t.z);
                double s=ease((age+1)/8)*(1-ease((age-CrossReverieAttackProfiles.COMBO_ARROW_START-6)/10));
                if(s>0)frame(event,Page.DARK_ARC_SEEK,age,s*.7).layer(new Vec3(g0[0],g0[1],g0[2]).add(h.scale(-.2)),h,CrossReverieAttackProfiles.BOW_GATE_RADIUS*1.15*(.4+.6*s),1);
                double g=ease((age-AR+4)/3)*(1-ease((age-RE)/6));
                if(g>0)frame(event,Page.BLACK_HOLE_ARROW,age,g).ground(feet.add(0,.07,0),2.2*(.3+.7*g),1);
                int WE=CrossReverieAttackProfiles.ABYSS_COMET;
                double k=ease((age-WE)/8)*(1-ease((age-BM-6)/10));
                if(k>0){double[] w=CrossReverieAttackProfiles.chainWell(feet.x,feet.y,feet.z,t.x,t.y,t.z);
                    frame(event,Page.GRAVITY_ABYSS,age,k).ground(new Vec3(w[0],Math.min(feet.y,t.y-1)+.08,w[2]),4*(.4+.6*k),1);}
            }
            default->{}
        }
    }
    private static void stamp(RenderLevelStageEvent event,double L,double W,Vec3 at,Vec3 h,double r){
        if(L<0)return;
        double s=ease((L+1)/2)*(1-ease((L-W*.2)/(W*.2)));
        if(s>0)frame(event,Page.GRAVITY_ABYSS,L,s).layer(at,h,r*1.6*(1.4-.4*ease(L/3)),1);
    }

    static ResourceLocation texture(String id){return tex(id);}
    public static boolean closeTarget(Entity actor){
        Vec3 eye=actor.getEyePosition(),look=actor.getLookAngle();
        double R=CrossReverieAttackProfiles.CLOSE_FREEZE_RANGE;
        for(Entity e:actor.level().getEntities(actor,actor.getBoundingBox().inflate(R+1))){
            if(!(e instanceof net.minecraft.world.entity.LivingEntity l)||!l.isAlive())continue;
            var box=e.getBoundingBox();
            if(box.distanceToSqr(eye)>R*R)continue;
            if(box.inflate(.25).clip(eye,eye.add(look.scale(R+.5))).isPresent())return true;
        }
        return false;
    }

    private static final class Frame {
        final MultiBufferSource.BufferSource buf;final Matrix4f m;final Vec3 cam;final ResourceLocation texture;final Page page;
        final double age,alpha;final boolean calm;
        Frame(MultiBufferSource.BufferSource b,Matrix4f m,Vec3 cam,ResourceLocation t,Page p,double age,double a,boolean calm){
            buf=b;this.m=m;this.cam=cam;texture=t;page=p;this.age=age;alpha=a;this.calm=calm;
        }
        void ground(Vec3 at,double r,double k){layers(at,new Vec3(1,0,0),new Vec3(0,0,-1),new Vec3(0,1,0),r,k);}
        void layer(Vec3 at,Vec3 normal,double r,double k){
            Vec3 n=normal.normalize();
            Vec3 view=cam.subtract(at);
            if(n.dot(view)<0)n=n.scale(-1);
            Vec3 right=new Vec3(0,1,0).cross(n);if(right.lengthSqr()<1e-5)right=new Vec3(1,0,0);right=right.normalize();
            Vec3 up=n.cross(right).normalize();
            layers(at,right,up,n,r,k);
        }
        void layers(Vec3 at,Vec3 right,Vec3 up,Vec3 n,double r,double k){
            double a=alpha*k;
            if(r<.03||a<.02||cam.distanceToSqr(at)>(120+r)*(120+r))return;
            double s=spin(page,age);
            double pulse=calm?1:.94+.06*Math.sin(age*.22);
            Vec3 c=at.subtract(cam);
            RenderType back=RenderType.entityTranslucentEmissive(BACKING);
            quad(buf.getBuffer(back),c.add(n.scale(-.02)),right,up,r*1.08,0,0xFFFFFF,a*.5);
            buf.endBatch(back);
            RenderType type=RenderType.entityTranslucentEmissive(texture);
            VertexConsumer out=buf.getBuffer(type);
            // Dark under-ink, a faint counter-rotating inner echo, then the seal itself.
            quad(out,c.add(n.scale(-.01)),right,up,r*1.05,s,0x14081C,a*.55);
            quad(out,c.add(n.scale(.005)),right,up,r*.6,-s*1.4,0xFFFFFF,a*.18);
            quad(out,c.add(n.scale(.01)),right,up,r,s,0xFFFFFF,a*pulse);
            buf.endBatch(type);
        }
        void quad(VertexConsumer out,Vec3 c,Vec3 right,Vec3 up,double size,double s,int rgb,double a){
            int al=(int)Math.max(0,Math.min(255,Math.round(a*255)));if(al<=1)return;
            double cs=Math.cos(s),sn=Math.sin(s);
            Vec3 R=right.scale(cs).add(up.scale(sn)),U=up.scale(cs).add(right.scale(-sn));
            vert(out,c,R,U,size,0,0,rgb,al);vert(out,c,R,U,size,0,1,rgb,al);vert(out,c,R,U,size,1,1,rgb,al);vert(out,c,R,U,size,1,0,rgb,al);
        }
        void vert(VertexConsumer out,Vec3 c,Vec3 R,Vec3 U,double size,float u,float v,int rgb,int a){
            double x=(u*2-1)*size,y=(1-v*2)*size;
            out.addVertex(m,(float)(c.x+R.x*x+U.x*y),(float)(c.y+R.y*x+U.y*y),(float)(c.z+R.z*x+U.z*y))
                .setColor(rgb>>16&255,rgb>>8&255,rgb&255,a).setUv(u,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
        }
    }
    static double ease(double x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
}
