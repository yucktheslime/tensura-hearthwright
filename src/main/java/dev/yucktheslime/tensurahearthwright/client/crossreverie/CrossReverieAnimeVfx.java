package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Original volumetric anime combat effects. Uses a small set of procedural textures,
 * camera-facing glow and smoke, and tapered directional trails. Gameplay remains server-owned. */
final class CrossReverieAnimeVfx {
    private static final Vec3 UP=new Vec3(0,1,0), X=new Vec3(1,0,0), Z=new Vec3(0,0,1);
    private static final double TAU=Math.PI*2;
    private static final int WHITE=0xffffff, CYAN=0x6ee6ff, ICE=0xc2f8ff,
        GOLD=0xffdb7b, ORANGE=0xff6321, RED=0xe91b36, VIOLET=0xa05aff,
        MAGENTA=0xf67aff, DARK=0x210632, BLACK=0x090413, SMOKE=0x4a283e;
    private static final RenderType GLOW=type("anime_glow"), MIST=type("anime_smoke"),
        RIBBON=type("anime_ribbon"), STAR=type("anime_star");
    private static final RenderType FLAME=type("anime_hd_flame"), LIGHTNING=type("anime_hd_lightning"),
        CRYSTAL=type("anime_hd_ice"), VOID=type("anime_hd_void"), SPIRAL=type("anime_hd_spiral"),
        CRATER=type("anime_hd_crater"), VAPOR=type("anime_hd_vapor"), LANCE=type("anime_hd_lance"),
        NOVA=type("anime_hd_nova"), TALON=type("anime_hd_talon"), FURNACE=type("anime_hd_furnace");
    private CrossReverieAnimeVfx(){}
    private static RenderType type(String name){return RenderType.entityTranslucentEmissive(
        ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/cross_reverie/"+name+".png"));}
    private static double clamp(double x){return Math.max(0,Math.min(1,x));}
    private static double fast(double t){return 1-Math.pow(1-clamp(t),3);}
    private static double smooth(double t){t=clamp(t);return t*t*(3-2*t);}
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
    private static Vec3 polar(Vec3 c,double r,double angle,double y){return c.add(Math.cos(angle)*r,y,Math.sin(angle)*r);}
    private static double hash(int n){double v=Math.sin(n*127.1+311.7)*43758.5453;return v-Math.floor(v);}
    static void render(PoseStack pose,MultiBufferSource.BufferSource buffers,CrossReverieCue cue,
                       Vec3 target,Vec3 origin,Vec3 dir,Vec3 camera,double age,double t) {
        if(!Double.isFinite(t)||t<0||t>=1)return;
        Vec3 flat=dir.multiply(1,0,1);if(flat.lengthSqr()<1e-6)flat=Z;else flat=flat.normalize();
        Vec3 side=new Vec3(-flat.z,0,flat.x);
        Painter p=new Painter(pose,buffers,camera);
        double f=fast(t), fade=Math.pow(1-t,.58), pulse=.87+.13*Math.sin(age*.41), spin=age*.15;
        Vec3 g=target.add(0,.55,0),hand=origin.add(flat.scale(.7)).add(side.scale(.4));
        // HD texture geometry is submitted first so the hard quad cap never removes signature effects.
        hd(p,cue,g,origin,flat,side,hand,age,t);
        p.legacy=true; // Original soft glows become supporting light, never the dominant silhouette.
        if(cue.phase()==CrossReverieCue.CHARGE){
            double charge=smooth(age/5)*Math.max(.25,fade);
            int color=switch(cue.page()){
                case FLARE_BURST,INFINITY_DETONATION -> ORANGE;
                case ABSOLUTE_ZERO -> ICE;
                case SHINING_LANCE,APOCALYPSE_ABYSS -> GOLD;
                case WHITE_NOVA -> WHITE;
                case ANNIHILATION_SPHERE,NARAKU -> MAGENTA;
                default -> VIOLET;
            };
            if(cue.page()==dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page.FLARE_BURST){
                for(int i=0;i<5;i++){
                    double a=spin+i*TAU/5;Vec3 orb=hand.add(side.scale(Math.cos(a)*.85)).add(0,Math.sin(a)*.65,0);
                    p.orb(orb,.32+.23*smooth(t),ORANGE,GOLD,charge);
                }
            }else{
                double rr=cue.page().grand?.62+.36*smooth(t):.32+.22*smooth(t);
                p.orb(hand,rr,color,WHITE,charge);
                for(int i=0;i<(cue.page().grand?10:5);i++){
                    double a=spin+i*TAU/(cue.page().grand?10:5); Vec3 mote=hand.add(side.scale(Math.cos(a)*(rr+.65))).add(0,Math.sin(a)*(rr+.35),0);
                    p.glow(mote,.11+.08*hash(i),color,charge*.75);
                }
            }
            p.finish();return;
        }
        if(cue.phase()==CrossReverieCue.DESCENT){
            Vec3 delta=target.subtract(origin);Vec3 n=delta.lengthSqr()<1e-7?flat:delta.normalize();
            Vec3 head=origin.add(delta.scale(Math.min(1,t*1.08)));
            switch(cue.page()){
                case DARK_ARC_SEEK -> {
                    Vec3 arc=head.add(side.scale(Math.sin(t*Math.PI)*1.7)).add(0,.6*Math.sin(t*Math.PI),0);
                    p.slash(arc,side,UP,1.18,.38,spin,VIOLET,MAGENTA,.95);
                    p.beam(arc.subtract(n.scale(2.8)),arc,.33,VIOLET,.75);p.orb(arc,.37,VIOLET,WHITE,.75);
                }
                case BLACK_HOLE_ARROW -> {
                    p.darkOrb(head,.9,BLACK,VIOLET,.95);
                    p.beam(head.subtract(n.scale(3.4)),head,.30,VIOLET,.95);
                    p.beam(head.subtract(n.scale(2.1)),head,.10,WHITE,.9);
                }
                case SHINING_LANCE -> {p.beam(origin,head,1.02,GOLD,.95);p.beam(origin,head,.28,WHITE,1);p.star(head,1.6,WHITE,.95);}
                case DARKNESS_LANCE -> {p.beam(origin,head,1.02,VIOLET,.85);p.beam(origin,head,.43,BLACK,1);p.beam(origin,head,.13,MAGENTA,.95);}
                case GRAVITY_ABYSS -> {
                    double r=mix(8,.4,smooth(t));p.darkOrb(g.add(0,1.35,0),1.6+.45*t,BLACK,VIOLET,.95);
                    p.vortex(g,r,spin,VIOLET,.85,12);
                }
                case DARK_PRESS -> {
                    double y=mix(5,.7,smooth(t));p.darkOrb(g.add(0,y,0),mix(2.4,1.1,t),BLACK,VIOLET,.9);
                    for(int i=0;i<6;i++)p.beam(polar(g,2.2,spin+i*TAU/6,y+1),g,.23,VIOLET,.75);
                }
                case NARAKU -> {p.cage(g,2.65,3.8,spin,MAGENTA,.9);p.darkOrb(g,1.15,BLACK,VIOLET,.7);}
                case WHITE_NOVA -> {
                    Vec3 star=g.add(0,18*(1-t),0);p.star(star,.76,WHITE,.98);
                    p.beam(star,star.add(0,4.8,0),.22,WHITE,.8);p.glow(star,1.3,WHITE,.33);
                }
                case ANNIHILATION_SPHERE -> {
                    Vec3 orb=g.add(0,12*(1-t),0);p.darkOrb(orb,mix(2.4,1.1,smooth(t)),DARK,MAGENTA,.95);
                    p.beam(orb,orb.add(0,4.6,0),.65,VIOLET,.78);
                    p.vortex(g,mix(4,.6,f),-spin,MAGENTA,.65,8);
                }
                case INFINITY_DETONATION -> {
                    for(int i=0;i<7;i++){Vec3 at=polar(g,mix(7,1.4,f),spin+i*TAU/7,.8+hash(i)*2);p.orb(at,.55+.45*t,RED,GOLD,.95);p.beam(at,at.add(0,1.7,0),.28,ORANGE,.6);}
                }
                case APOCALYPSE_ABYSS -> {
                    for(int i=0;i<4;i++) if(age>=8*(i+1)){
                        Vec3 mark=polar(g,7,i*TAU/4,0);p.beam(mark,mark.add(0,7,0),.5,GOLD,.92);p.star(mark.add(0,2.2,0),1.25,WHITE,.72);
                        if(age>=32)p.beam(mark,g,.32,ORANGE,.88);
                    }
                }
                default -> {}
            }
            p.finish();return;
        }
        // Impact starts at the authoritative hit, not several ticks after. Peak is short
        // and eased into a long readable wake; no full-screen flashing for ordinary spells.
        double hit=Math.pow(1-t,2.1), radius=Math.max(1,Math.min(24,cue.radius()));
        switch(cue.page()){
            case FLARE_BURST -> {
                double r=mix(.35,Math.max(5,radius),f);
                // Multiple luminous fireballs burst together around the target in three dimensions.
                for(int i=0;i<7;i++){
                    Vec3 b=polar(g,r*.65,i*TAU/7+spin*.12,.25+hash(i)*1.9);
                    p.orb(b,mix(2.15,1.0,t)*(1+.26*hash(i)),ORANGE,GOLD,fade);
                    p.beam(g,b, .38+hit*.44,ORANGE,fade*.8);
                }
                p.explosion(g,2.6+2.9*f,ORANGE,GOLD,hit,11);
                p.wake(g,r,SMOKE,ORANGE,t,12);
            }
            case ABSOLUTE_ZERO -> {
                double r=mix(.4,Math.max(5,radius),f);
                p.explosion(g,2.6+1.8*f,CYAN,WHITE,hit,9);
                for(int i=0;i<11;i++){
                    Vec3 base=polar(g,r*.80,i*TAU/11,.06),tip=base.add(side.scale(.25*(i%2==0?-1:1))).add(0,1.2+2.8*hash(i),0);
                    p.beam(base,tip,.5+hash(i)*.38,ICE,fade);p.beam(base,tip,.15,WHITE,fade*.9);
                }
                p.wake(g,r,0x9cb6cc,CYAN,t,10);
            }
            case DARK_ARC_SEEK -> {
                p.slash(g,side,UP,1.5+f, .65,spin*.58,VIOLET,MAGENTA,fade);
                p.explosion(g,1.4+f,VIOLET,WHITE,hit,6);p.wake(g,2.4,DARK,VIOLET,t,6);
            }
            case BLACK_HOLE_ARROW -> {
                p.darkOrb(g.add(0,.7,0),mix(2.2,.35,smooth(t)),BLACK,VIOLET,fade);
                p.vortex(g,mix(4,.3,smooth(t)),spin,VIOLET,fade,12);
                p.star(g,1.7*hit+ .25,MAGENTA,hit);
            }
            case GRAVITY_ABYSS -> {
                double r=mix(Math.max(6,radius),.4,smooth(t));
                p.darkOrb(g.add(0,1.2,0),mix(3,.35,t),BLACK,VIOLET,fade);
                p.vortex(g,r,-spin,VIOLET,fade,16);
            }
            case SHINING_LANCE -> {
                p.star(g,3.0*hit+.30,WHITE,.95*fade);
                p.beam(g.subtract(flat.scale(2.5)),g.add(flat.scale(3.7*f+.4)),.85*hit+.17,GOLD,fade);
                p.explosion(g,1.7+f,GOLD,WHITE,hit,7);
            }
            case DARKNESS_LANCE -> {
                p.beam(g.subtract(flat.scale(3.2)),g.add(flat.scale(3.2)),.8+hit*.4,VIOLET,fade);
                p.beam(g.subtract(flat.scale(2.7)),g.add(flat.scale(2.7)),.35,BLACK,fade);
                p.slash(g,side,UP,2.2,.55,spin,VIOLET,MAGENTA,fade);
                p.wake(g,2.7,DARK,VIOLET,t,8);
            }
            case DARK_PRESS -> {
                double y=mix(4.2,.16,f);p.darkOrb(g.add(0,y,0),mix(2.8,.65,f),BLACK,VIOLET,fade);
                for(int i=0;i<7;i++)p.beam(polar(g,1.75,i*TAU/7,y+1.4),polar(g,.4,i*TAU/7,.1),.65*hit+.12,MAGENTA,fade);
                p.explosion(g,2.1,VIOLET,MAGENTA,hit,7);
            }
            case NARAKU -> {
                p.cage(g,mix(2.7,.55,smooth(t)),mix(3.9,1.2,smooth(t)),spin,MAGENTA,fade);
                p.darkOrb(g.add(0,.65,0),mix(1.65,.30,t),BLACK,VIOLET,fade);
            }
            case WHITE_NOVA -> {
                double r=mix(.6,Math.max(12,radius),f);
                // One luminous cross-shaped strike, followed by expanding dense waves,
                // airborne debris-like motes and clouds, not an enlarged floor sigil.
                p.beam(g,g.add(0,mix(22,3,t),0),mix(2.5,.3,t),WHITE,fade);
                p.star(g.add(0,1.4,0),5.8*hit+.35,WHITE,fade);
                p.explosion(g,3+8*f,0xffe8ad,WHITE,hit,16);
                p.shock(g,r,WHITE,fade,16);
                p.wake(g,r,0x787775,WHITE,t,14);
            }
            case ANNIHILATION_SPHERE -> {
                p.darkOrb(g.add(0,1.2,0),mix(3.7,.18,smooth(t)),BLACK,MAGENTA,fade);
                p.beam(g,g.add(0,mix(10,.6,t),0),1.6*hit+.18,MAGENTA,fade);
                p.explosion(g,3.1+f,VIOLET,WHITE,hit,13);
                p.vortex(g,mix(4,.3,smooth(t)),spin,MAGENTA,fade,10);
            }
            case INFINITY_DETONATION -> {
                for(int j=0;j<3;j++){
                    double tt=clamp((t-j*.18)*1.4);if(t<j*.18)continue;
                    double rr=mix(.7,Math.max(7,radius)*(j+1)/3.0,fast(tt));
                    p.explosion(g.add(0,j*.55,0),2.2+rr*.44,RED,GOLD,Math.pow(1-tt,1.6),7);
                    p.shock(g,rr,ORANGE,fade*.8,9);
                }
                p.wake(g,mix(1,Math.max(7,radius),f),SMOKE,RED,t,12);
            }
            case APOCALYPSE_ABYSS -> {
                for(int i=0;i<4;i++){
                    Vec3 mark=polar(g,mix(7,.45,smooth(t)),i*TAU/4,0);
                    p.beam(mark,g,.7*hit+.18,ORANGE,fade);
                    p.beam(mark,mark.add(0,mix(6,.6,t),0),.64,GOLD,fade);
                }
                p.beam(g,g.add(0,mix(15,.7,t),0),2.0*hit+.20,WHITE,fade);
                p.star(g,4.5*hit+.4,GOLD,fade);p.explosion(g,3.6+2*f,GOLD,WHITE,hit,14);
            }
            default -> {}
        }
        p.finish();
    }
    /** Authored silhouettes and moving volumetric layers, built from seeded textures. */
    private static void hd(Painter p,CrossReverieCue cue,Vec3 g,Vec3 origin,Vec3 flat,Vec3 side,Vec3 hand,double age,double t){
        double fade=Math.pow(1-t,.68), f=fast(t), hit=Math.pow(1-t,1.6), spin=age*.13;
        double radius=Math.max(1,Math.min(24,cue.radius())), r=Math.min(12,radius);
        if(cue.phase()==CrossReverieCue.CHARGE){
            double a=smooth(age/5)*Math.max(.26,fade), sz=.65+.3*smooth(t);
            switch(cue.page()){
                case FLARE_BURST,INFINITY_DETONATION -> {
                    for(int i=0;i<5;i++){double q=spin+i*TAU/5;Vec3 at=hand.add(side.scale(.85*Math.cos(q))).add(0,.65*Math.sin(q),0);
                        p.upright(FLAME,at,.36,.80+.23*Math.sin(spin+i),q,a);p.billboard(FURNACE,at,.37,WHITE,a);}
                }
                case ABSOLUTE_ZERO -> {
                    for(int i=0;i<5;i++){double q=spin+i*TAU/5;Vec3 at=hand.add(side.scale(sz*Math.cos(q))).add(0,sz*Math.sin(q),0);
                        p.upright(CRYSTAL,at,.22,.47,q,a);}
                }
                case SHINING_LANCE,APOCALYPSE_ABYSS -> {
                    p.streak(LANCE,hand.subtract(flat.scale(.65)),hand.add(flat.scale(1.45)),.48,a);
                    p.billboard(NOVA,hand,.56,WHITE,a*.85);
                }
                case WHITE_NOVA -> p.billboard(NOVA,hand,sz*.75,WHITE,a);
                case DARK_ARC_SEEK -> p.rotated(TALON,hand,sz,spin,a);
                case DARKNESS_LANCE -> p.streak(LIGHTNING,hand.subtract(flat.scale(.55)),hand.add(flat.scale(1.25)),.56,a);
                case BLACK_HOLE_ARROW,GRAVITY_ABYSS,ANNIHILATION_SPHERE -> {
                    p.billboard(VOID,hand,sz,WHITE,a);p.floor(SPIRAL,hand,sz*1.25,spin,a*.83);
                }
                case NARAKU,DARK_PRESS -> {
                    p.billboard(VOID,hand,sz*.80,WHITE,a);
                    for(int i=0;i<4;i++){double q=spin+i*TAU/4;p.streak(LIGHTNING,polar(hand,sz*1.45,q,.45),hand,.2,a);}
                }
                default -> {}
            }
            return;
        }
        if(cue.phase()==CrossReverieCue.DESCENT){
            Vec3 destination=g.add(0,-.55,0), d=destination.subtract(origin), head=origin.add(d.scale(Math.min(1,t*1.08)));
            switch(cue.page()){
                case DARK_ARC_SEEK -> {
                    Vec3 at=head.add(side.scale(Math.sin(t*Math.PI)*1.7)).add(0,.6*Math.sin(t*Math.PI),0);
                    p.rotated(TALON,at,1.65,spin,1);p.streak(LIGHTNING,at.subtract(flat.scale(3)),at,.40,.85);
                }
                case BLACK_HOLE_ARROW -> {
                    p.billboard(VOID,head,1.12,WHITE,.98);p.streak(LIGHTNING,head.subtract(flat.scale(3.8)),head,.69,.87);
                    p.floor(SPIRAL,head,1.6,spin,.9);
                }
                case SHINING_LANCE -> {p.streak(LANCE,origin,head,1.45,1);p.billboard(NOVA,head,1.55,WHITE,.95);}
                case DARKNESS_LANCE -> {p.streak(LIGHTNING,origin,head,1.5,1);p.billboard(VOID,head,1.05,WHITE,.94);}
                case GRAVITY_ABYSS -> {p.floor(SPIRAL,g.add(0,.15,0),mix(8,1.8,f),-spin,1);p.billboard(VOID,g.add(0,1.35,0),2.25,WHITE,.92);}
                case DARK_PRESS -> {
                    Vec3 center=g.add(0,mix(5,.7,f),0);p.billboard(VOID,center,3.0,WHITE,.98);
                    for(int i=0;i<6;i++)p.streak(LIGHTNING,polar(center,2.8,i*TAU/6,1.7),g,.64,.88);
                }
                case NARAKU -> {
                    for(int i=0;i<8;i++){Vec3 at=polar(g,2.65,i*TAU/8,0);p.streak(LIGHTNING,at,at.add(0,3.8,0),.65,.92);}
                    p.billboard(VOID,g.add(0,1.2,0),1.7,WHITE,.85);
                }
                case WHITE_NOVA -> {
                    Vec3 star=g.add(0,18*(1-t),0);p.billboard(NOVA,star,1.0,WHITE,1);
                    p.streak(LANCE,star.add(0,5.5,0),star,.55,.94);
                }
                case ANNIHILATION_SPHERE -> {
                    Vec3 center=g.add(0,12*(1-t),0);p.billboard(VOID,center,mix(3.0,1.4,f),WHITE,1);
                    p.floor(SPIRAL,center,3.2,spin,.9);p.streak(LIGHTNING,center.add(0,5,0),center,1.05,.82);
                }
                case INFINITY_DETONATION -> {
                    for(int i=0;i<7;i++){Vec3 at=polar(g,mix(7,1.4,f),spin+i*TAU/7,.8+hash(i)*2);
                        p.billboard(FURNACE,at,.82+.4*t,WHITE,.95);p.upright(FLAME,at.add(0,.6,0),.7,1.9,spin+i,.93);}
                }
                case APOCALYPSE_ABYSS -> {
                    for(int i=0;i<4;i++)if(age>=8*(i+1)){Vec3 at=polar(g,7,i*TAU/4,0);
                        p.streak(LANCE,at,at.add(0,8,0),1.3,1);p.billboard(NOVA,at.add(0,2.2,0),1.5,WHITE,.9);
                        if(age>=32)p.streak(LANCE,at,g,.62,.95);}
                }
                default -> {}
            }
            return;
        }
        switch(cue.page()){
            case FLARE_BURST -> {
                p.floor(CRATER,g.add(0,-.48,0),mix(.8,r*1.2,f),spin*.05,fade*.88);
                for(int i=0;i<10;i++){double q=i*TAU/10+hash(i)*.33;
                    Vec3 at=polar(g,mix(.4,r*.70,f),q,.5+hash(i+13)*1.5+f*1.1);
                    p.billboard(FURNACE,at,mix(2.05,1,t),WHITE,fade*.92);
                    p.upright(FLAME,at.add(0,.72,0),.85,1.6+.5*hash(i),q,fade);
                }
                p.billboard(FURNACE,g.add(0,1.5,0),2.5+2.1*f,WHITE,hit);
            }
            case ABSOLUTE_ZERO -> {
                for(int i=0;i<14;i++){double q=i*TAU/14+hash(i)*.39;
                    Vec3 at=polar(g,mix(.4,r*.9,f),q,.5+hash(i)*.8);
                    p.upright(CRYSTAL,at,.55+hash(i)*.5,1.05+1.7*hash(i+39),q,fade);
                    p.billboard(VAPOR,at.add(0,-.2,0),1.15+f,ICE,fade*.62);
                }
                p.billboard(NOVA,g,2.7+f,ICE,hit);
            }
            case DARK_ARC_SEEK -> {p.rotated(TALON,g,2.1+f,spin*.60,fade);
                p.rotated(TALON,g.add(side.scale(.5)),1.7+f,-spin*.46+1.3,fade*.76);
                p.streak(LIGHTNING,g.subtract(side.scale(3.2)),g.add(side.scale(2.8)),.59,fade);}
            case BLACK_HOLE_ARROW -> {p.billboard(VOID,g.add(0,1,0),mix(2.6,.3,f),WHITE,fade);
                p.floor(SPIRAL,g.add(0,.35,0),mix(4.8,.2,f),spin,fade);p.billboard(VAPOR,g,2.4,0x9376d0,fade*.45);}
            case GRAVITY_ABYSS -> {
                p.billboard(VOID,g.add(0,1.5,0),mix(3.4,.4,t),WHITE,fade);
                p.floor(SPIRAL,g.add(0,.2,0),mix(r+2,.65,f),-spin,fade);
                p.floor(SPIRAL,g.add(0,1.1,0),mix(r*.8,.35,f),spin,fade*.7);
                for(int i=0;i<8;i++){Vec3 at=polar(g,mix(r,.22,f),spin+i*TAU/8,.5+hash(i)*1.8);
                    p.streak(LIGHTNING,at,g.add(0,1.0,0),.37,fade);}
            }
            case SHINING_LANCE -> {p.streak(LANCE,g.subtract(flat.scale(3.5)),g.add(flat.scale(4.5)),1.3,fade);
                p.billboard(NOVA,g,3.0*hit+.4,WHITE,fade);}
            case DARKNESS_LANCE -> {
                p.streak(LIGHTNING,g.subtract(flat.scale(4)),g.add(flat.scale(4)),1.4,fade);
                p.rotated(TALON,g,2.5+f,spin,fade);p.billboard(VOID,g,1.5,WHITE,fade*.85);
            }
            case DARK_PRESS -> {
                Vec3 center=g.add(0,mix(4.7,.4,f),0);
                p.billboard(VOID,center,mix(3.2,.7,f),WHITE,fade);
                for(int i=0;i<7;i++)p.streak(LIGHTNING,polar(center,2.1,i*TAU/7,1.4),g,.75,fade);
                p.floor(SPIRAL,g.add(0,.18,0),3.2,spin,fade);
            }
            case NARAKU -> {
                double rr=mix(3.1,.4,f), h=mix(4,.8,f);
                for(int i=0;i<8;i++){Vec3 at=polar(g,rr,spin*.15+i*TAU/8,0);
                    p.streak(LIGHTNING,at,at.add(0,h,0),.72,fade);p.rotated(TALON,at.add(0,h*.45,0),.8,i*.8+spin,fade*.77);}
                p.billboard(VOID,g.add(0,1,0),mix(2.3,.3,t),WHITE,fade);
            }
            case WHITE_NOVA -> {
                p.streak(LANCE,g.add(0,mix(22,3,t),0),g,mix(2.9,.35,t),fade);
                p.billboard(NOVA,g.add(0,1.25,0),5.5*hit+.65,WHITE,fade);
                // Low-opacity white vapor blooms after the initial strike, not a permanent opaque screen.
                for(int i=0;i<10;i++){Vec3 at=polar(g,mix(.8,r,f),i*TAU/10,.5+hash(i)*2*f);
                    p.billboard(VAPOR,at,1.3+2.5*f,WHITE,fade*.63);}
                p.floor(NOVA,g.add(0,.15,0),mix(1,r,f),spin*.09,hit*.57);
            }
            case ANNIHILATION_SPHERE -> {
                p.billboard(VOID,g.add(0,1.5,0),mix(4.7,.15,f),WHITE,fade);
                p.floor(SPIRAL,g.add(0,.3,0),mix(6,.25,f),spin,fade);
                for(int i=0;i<8;i++){Vec3 at=polar(g,mix(.5,Math.max(4,r),f),i*TAU/8,.5+hash(i)*1.8);
                    p.streak(LIGHTNING,g,at,.83,hit);p.billboard(VAPOR,at,1.5+f,0xcb8cff,fade*.48);}
            }
            case INFINITY_DETONATION -> {
                p.floor(CRATER,g.add(0,-.46,0),mix(1,r*1.1,f),spin*.05,fade);
                for(int j=0;j<3;j++){double tt=clamp((t-j*.18)*1.4);if(t<j*.18)continue;
                    double a=Math.pow(1-tt,1.35);
                    for(int i=0;i<7;i++){Vec3 at=polar(g,mix(.7,r*(j+1)/3,fast(tt)),i*TAU/7+j*.6,j*.7+hash(i)*2);
                        p.billboard(FURNACE,at,1.75+2.1*tt,WHITE,a*.91);
                        p.upright(FLAME,at.add(0,1.1,0),1.05,2.4,i*.8+spin,a);}
                }
            }
            case APOCALYPSE_ABYSS -> {
                for(int i=0;i<4;i++){Vec3 at=polar(g,mix(7,.45,f),i*TAU/4,0);
                    p.streak(LANCE,at,g,1.35,fade);p.streak(LANCE,at.add(0,mix(6,.7,t),0),at,1.05,fade);}
                p.streak(LANCE,g.add(0,mix(15,.7,t),0),g,2.5,fade);
                p.billboard(NOVA,g,4.8*hit+.7,GOLD,fade);
                p.floor(CRATER,g.add(0,-.46,0),mix(.7,r,f),0,fade*.68);
            }
            default -> {}
        }
    }
    private static final class Painter {
        final PoseStack pose; final MultiBufferSource.BufferSource buffers; final Vec3 cam; int count; boolean legacy;
        private final java.util.LinkedHashSet<RenderType> used=new java.util.LinkedHashSet<>();
        Painter(PoseStack pose,MultiBufferSource.BufferSource buffers,Vec3 cam){this.pose=pose;this.buffers=buffers;this.cam=cam;}
        void finish(){for(RenderType type:used)buffers.endBatch(type);}
        void quad(RenderType type,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb,double alpha){
            if(legacy)alpha*=.51;
            if(count>=200||!Double.isFinite(alpha)||alpha<.025)return;count++;
            // Texture alpha handles the soft edge, vertex alpha the cue timing.
            int aa=(int)(255*clamp(alpha)); if(aa<7)return;used.add(type);
            VertexConsumer out=buffers.getBuffer(type); Vec3[] ps={a,b,c,d}; int[] us={0,0,1,1},vs={0,1,1,0};
            for(int k=0;k<2;k++)for(int j=0;j<4;j++){
                int i=k==0?j:3-j;Vec3 w=ps[i].subtract(cam);
                out.addVertex(pose.last().pose(),(float)w.x,(float)w.y,(float)w.z).setColor((rgb>>16)&255,(rgb>>8)&255,rgb&255,aa)
                  .setUv(us[i],vs[i]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
            }
        }
        Vec3 facing(Vec3 at){Vec3 v=cam.subtract(at);return v.lengthSqr()<1e-6?Z:v.normalize();}
        void billboard(RenderType ty,Vec3 at,double size,int rgb,double opacity){
            if(size<.02)return;Vec3 n=facing(at);Vec3 u=n.cross(Math.abs(n.y)>.96?X:UP).normalize().scale(size);
            Vec3 v=n.cross(u).normalize().scale(size);quad(ty,at.subtract(u).add(v),at.subtract(u).subtract(v),at.add(u).subtract(v),at.add(u).add(v),rgb,opacity);
        }
        void plane(RenderType ty,Vec3 at,Vec3 u,Vec3 v,double alpha){
            quad(ty,at.subtract(u).add(v),at.subtract(u).subtract(v),at.add(u).subtract(v),at.add(u).add(v),WHITE,alpha);
        }
        void floor(RenderType ty,Vec3 at,double sz,double theta,double alpha){
            if(sz<.02)return;Vec3 u=new Vec3(Math.cos(theta),0,Math.sin(theta)).scale(sz);
            Vec3 v=UP.cross(u);plane(ty,at,u,v,alpha);
        }
        void rotated(RenderType ty,Vec3 at,double sz,double theta,double alpha){
            Vec3 n=facing(at), u=n.cross(Math.abs(n.y)>.96?X:UP).normalize(),v=n.cross(u).normalize();
            plane(ty,at,u.scale(Math.cos(theta)*sz).add(v.scale(Math.sin(theta)*sz)),v.scale(Math.cos(theta)*sz).subtract(u.scale(Math.sin(theta)*sz)),alpha);
        }
        void upright(RenderType ty,Vec3 at,double w,double h,double angle,double alpha){
            Vec3 u=new Vec3(Math.cos(angle),0,Math.sin(angle)).scale(w), v=UP.scale(h);
            plane(ty,at,u,v,alpha);plane(ty,at,UP.cross(u),v,alpha*.82);
        }
        void streak(RenderType ty,Vec3 a,Vec3 b,double w,double opacity){
            Vec3 d=b.subtract(a);if(d.lengthSqr()<1e-6||w<.02)return;
            Vec3 n=d.normalize(),c=a.add(b).scale(.5), u=n.cross(facing(c));
            if(u.lengthSqr()<1e-6)u=n.cross(Math.abs(n.y)>.8?X:UP);
            u=u.normalize().scale(w);Vec3 v=n.cross(u).normalize().scale(w*.73);
            quad(ty,a.add(u),a.subtract(u),b.subtract(u),b.add(u),WHITE,opacity);
            quad(ty,a.add(v),a.subtract(v),b.subtract(v),b.add(v),WHITE,opacity*.77);
        }
        void glow(Vec3 a,double sz,int rgb,double fade){billboard(GLOW,a,sz,rgb,fade);}
        void star(Vec3 a,double sz,int rgb,double fade){billboard(STAR,a,sz,rgb,fade);}
        void orb(Vec3 a,double sz,int halo,int core,double fade){
            glow(a,sz*1.6,halo,fade*.85); glow(a,sz*.76,core,fade*.95);glow(a,sz*.31,WHITE,fade);
        }
        void darkOrb(Vec3 a,double sz,int core,int rim,double fade){
            glow(a,sz*1.6,rim,fade); glow(a,sz*.91,core,fade);glow(a,sz*.55,BLACK,fade);
            for(int i=0;i<6;i++){
                double aa=i*TAU/6;Vec3 o=polar(a,sz*.70,aa,Math.sin(aa)*sz*.45);glow(o,sz*.15,rim,fade*.85);
            }
        }
        void beam(Vec3 a,Vec3 b,double width,int rgb,double fade){
            Vec3 dd=b.subtract(a);if(dd.lengthSqr()<1e-7||width<.01)return;
            Vec3 n=dd.normalize(), m=a.add(b).scale(.5);
            Vec3 u=n.cross(facing(m));if(u.lengthSqr()<1e-7)u=n.cross(Math.abs(n.y)>.8?X:UP);u=u.normalize().scale(width);
            quad(RIBBON,a.add(u),a.subtract(u),b.subtract(u),b.add(u),rgb,fade);
            Vec3 v=n.cross(u).normalize().scale(width*.78);
            quad(RIBBON,a.add(v),a.subtract(v),b.subtract(v),b.add(v),rgb,fade*.62);
        }
        void slash(Vec3 c,Vec3 u,Vec3 v,double radius,double width,double phase,int halo,int core,double opacity){
            Vec3 prev=null;
            for(int i=0;i<=11;i++){
                double a=phase+i*Math.PI*1.32/11;Vec3 pt=c.add(u.scale(radius*Math.cos(a))).add(v.scale(radius*Math.sin(a)));
                if(prev!=null){double w=width*(.25+.75*Math.sin(Math.PI*(i-.5)/11));beam(prev,pt,w,halo,opacity);beam(prev,pt,w*.30,core,opacity);}
                prev=pt;
            }
        }
        void explosion(Vec3 c,double sz,int halo,int core,double hit,int spokes){
            if(hit<.035)return;
            orb(c,sz*.72,halo,core,hit);
            star(c,sz*1.1,core,hit*.97);
            for(int i=0;i<spokes;i++){
                double a=i*TAU/spokes+hash(i)*.45;Vec3 end=polar(c,sz*(.75+hash(i+17)*.65),a,.3+sz*(.15+hash(i+33)*.70));
                beam(c,end,sz*(.085+.045*hash(i)),halo,hit*.85);
                glow(end,sz*.07,core,hit);
            }
        }
        void shock(Vec3 c,double radius,int tint,double fade,int n){
            for(int i=0;i<n;i++){
                double a=i*TAU/n;Vec3 x=polar(c,radius,a,.22),y=polar(c,radius,a+TAU/n,.22);
                beam(x,y,Math.max(.28,radius*.052),tint,fade*.83);
            }
        }
        void wake(Vec3 c,double r,int smoke,int spark,double t,int n){
            double decay=Math.pow(1-t,.57);
            for(int i=0;i<n;i++){
                double a=i*TAU/n+hash(i)*.3;Vec3 at=polar(c,r*(.63+.4*hash(i+3)),a,.35+r*.22*t+hash(i+11));
                billboard(MIST,at,1.0+r*.16,smoke,decay*.45);
                Vec3 ember=at.add(0,.45+hash(i)*1.5,0);glow(ember,.16+hash(i)*.2,spark,decay*.85);
            }
        }
        void vortex(Vec3 c,double r,double phase,int color,double opacity,int n){
            for(int i=0;i<n;i++){
                double a=phase+i*TAU/n;Vec3 head=polar(c,r*(.40+.60*hash(i)),a,.25+hash(i+9)*1.6);
                Vec3 tail=polar(c,r*(.55+.42*hash(i)),a+.62,.4+hash(i+9)*1.6);
                beam(tail,head,.22+Math.min(.35,r*.055),color,opacity*.85);glow(head,.25,color,opacity*.76);
            }
        }
        void cage(Vec3 c,double r,double h,double phase,int color,double opacity){
            for(int i=0;i<8;i++){
                Vec3 a=polar(c,r,i*TAU/8+phase*.13,0),b=a.add(0,h,0);
                beam(a,b,.37,color,opacity);beam(a,b,.12,WHITE,opacity*.8);star(b,.55,color,opacity);
            }
            shock(c,r,color,opacity,8);shock(c.add(0,h,0),r,color,opacity,8);
        }
    }
}
