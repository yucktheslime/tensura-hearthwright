package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/** Custom, emissive, bounded geometry. All positions are visual cues only. The server
 * remains authoritative for projectile motion, actual damage, targets and terrain. */
final class CrossReverieSpellMeshes {
    private static final Vec3 UP=new Vec3(0,1,0), EAST=new Vec3(1,0,0), NORTH=new Vec3(0,0,1);
    private static final double TAU=Math.PI*2;
    private static final int WHITE=0xf8f7ff, VIOLET=0xb04bff, DARK=0x321052, BLUE=0x71d9ff,
        ICE=0xc4f8ff, GOLD=0xffdc80, FIRE=0xff5c19, RED=0xff284b, PINK=0xff76da;
    private CrossReverieSpellMeshes(){}
    static double ease(double x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    static double lerp(double a,double b,double t){return a+(b-a)*t;}
    static void render(PoseStack pose,VertexConsumer out,CrossReverieCue c,Vec3 center,
                       Vec3 origin,Vec3 direction,Vec3 camera,double age,double t,int alpha){
        if(alpha<1)return;
        Mesh m=new Mesh(pose,out,camera,alpha);
        Vec3 horizontal=direction.multiply(1,0,1);
        if(horizontal.lengthSqr()<1e-6)horizontal=NORTH;
        horizontal=horizontal.normalize(); Vec3 side=new Vec3(-horizontal.z,0,horizontal.x);
        double spin=age*.12, e=ease(t), fade=1-ease(t);
        double wave=ease(Math.min(1,t*2.1)), decay=Math.max(.12,fade);
        if(c.phase()==CrossReverieCue.CHARGE){
            // Charges never enclose the caster's head/torso. Distinct shards or motes
            // collect off the palm while a compact floor/upper sigil carries identity.
            Vec3 hand=origin.add(horizontal.scale(.9)).add(side.scale(.55)).add(0,.1,0);
            double r=.32+.32*e;
            switch(c.page()){
                case DARK_ARC_SEEK -> m.crescent(hand,side,UP,r,.065,spin,VIOLET,1);
                case BLACK_HOLE_ARROW -> {m.orbit(hand,r,spin,DARK,VIOLET);m.ray(hand.subtract(horizontal.scale(.6)),hand.add(horizontal.scale(.45)),.075,VIOLET,1);}
                case ABSOLUTE_ZERO -> m.crystals(hand,r,5,spin,ICE,.9);
                case FLARE_BURST -> m.spikes(hand,r,6,spin,FIRE,GOLD,.7);
                case GRAVITY_ABYSS -> m.orbit(hand,r,spin,DARK,VIOLET);
                case WHITE_NOVA -> {m.star(hand,.34+.22*e,WHITE,1);m.ring(hand,side,UP,r+.24,.035,spin,20,GOLD,.7);}
                case SHINING_LANCE -> m.ray(hand,hand.add(horizontal.scale(.8)),.08,WHITE,1);
                case DARKNESS_LANCE -> m.ray(hand.subtract(horizontal.scale(.35)),hand.add(horizontal.scale(.65)),.13,VIOLET,.85);
                case ANNIHILATION_SPHERE -> m.orbit(hand,r+.10,spin,PINK,VIOLET);
                case INFINITY_DETONATION -> m.spikes(hand,r+.10,8,-spin,FIRE,GOLD,.8);
                case DARK_PRESS -> m.ring(hand.add(0,.65,0),EAST,NORTH,r,.07,spin,20,VIOLET,1);
                case NARAKU -> m.prison(hand.subtract(0,.3,0),.42,1.1,spin,VIOLET,.65);
                case APOCALYPSE_ABYSS -> m.crystals(hand,r+.2,4,spin,GOLD,.95);
                default -> {}
            }
            return;
        }
        if(c.phase()==CrossReverieCue.DESCENT){
            Vec3 line=center.subtract(origin); Vec3 dir=line.lengthSqr()<1e-6?horizontal:line.normalize();
            // For short projectiles the endpoint is an aim cue; interpolate the visible
            // tracer only, and immediately replace it at the actual server impact.
            Vec3 front=origin.add(line.scale(Math.min(1,t*1.10)));
            switch(c.page()){
                case DARK_ARC_SEEK -> {
                    Vec3 arc=front.add(side.scale(Math.sin(Math.PI*t)*1.2)).add(0,.65*Math.sin(Math.PI*t),0);
                    m.ray(arc.subtract(dir.scale(1.45)),arc,.14,VIOLET,.9);
                    m.crescent(arc,side,UP,.65,.105,spin,VIOLET,1);
                }
                case BLACK_HOLE_ARROW -> {
                    m.ray(front.subtract(dir.scale(1.55)),front,.20,DARK,1);
                    m.ray(front.subtract(dir.scale(1.35)),front.add(dir.scale(.45)),.07,VIOLET,1);
                    m.orbit(front,.45,-spin,VIOLET,DARK);
                }
                case SHINING_LANCE -> {
                    m.ray(origin,front,.22,GOLD,.8);
                    m.ray(origin,front,.085,WHITE,1);
                    m.star(front,.52,WHITE,.9);
                }
                case DARKNESS_LANCE -> {
                    m.ray(origin,front,.30,DARK,1);
                    m.ray(origin,front,.105,PINK,.92);
                    m.helix(origin,front,.27,spin,VIOLET,.8);
                }
                case GRAVITY_ABYSS -> {
                    double r=lerp(9.2,.8,e);
                    m.spiral(center.add(0,.3,0),r,spin,VIOLET,1);
                    m.orbit(center.add(0,1.25,0),1.2+.6*t,-spin,DARK,PINK);
                }
                case WHITE_NOVA -> {
                    // Keep the approved small falling star; long taper makes its motion dramatic.
                    Vec3 star=center.add(0,18*(1-t),0);
                    m.star(star,.22+.16*t,WHITE,1);
                    m.ray(star,star.add(0,3.5,0),.09,WHITE,.9);
                    m.ring(center.add(0,.25,0),EAST,NORTH,lerp(1.1,10,e),.09,spin,32,GOLD,.8);
                }
                case ANNIHILATION_SPHERE -> {
                    Vec3 orb=center.add(0,.65+12*(1-t),0);
                    m.orbit(orb,lerp(1.35,.62,e),spin,PINK,VIOLET);
                    m.ray(orb,orb.add(0,2.8,0),.18,VIOLET,.62);
                    m.ring(center.add(0,.25,0),EAST,NORTH,lerp(3.8,1.2,e),.13,-spin,28,PINK,1);
                }
                case INFINITY_DETONATION -> {
                    m.spiral(center.add(0,.3,0),lerp(12,1.1,e),-spin,FIRE,.95);
                    m.spikes(center.add(0,1.2,0),lerp(1,2.4,e),8,spin,RED,GOLD,.9);
                }
                case DARK_PRESS -> {
                    double height=lerp(5,.35,e);
                    for(int i=0;i<3;i++)m.ring(center.add(0,height+i*.55,0),EAST,NORTH,lerp(3,.7,e)*(1-i*.15),.12,spin+i,24,VIOLET,.8);
                    m.spikes(center.add(0,height,0),.75,4,spin,DARK,VIOLET,.85);
                }
                case NARAKU -> {
                    m.prison(center.add(0,.05,0),lerp(3.4,1.5,e),3.2,spin,VIOLET,.85);
                    m.ring(center.add(0,2.8,0),EAST,NORTH,lerp(3.4,1.5,e),.10,-spin,24,PINK,.7);
                }
                case APOCALYPSE_ABYSS -> {
                    int count=Math.min(4,(int)(age/8));
                    for(int i=0;i<count;i++){
                      double a=i*TAU/4;Vec3 marker=center.add(Math.cos(a)*7,.2,Math.sin(a)*7);
                      m.ray(marker,marker.add(0,3.2,0),.13,GOLD,.92);
                      m.star(marker.add(0,2.2,0),.55,GOLD,.85);
                      if(age>=32)m.ray(marker.add(0,.22,0),center.add(0,.23,0),.055,FIRE,.65);
                    }
                }
                default -> {}
            }
            return;
        }
        // IMPACT: unmistakable unique volumes, shockwave/pulse and fading afterimages.
        Vec3 g=center.add(0,.16,0);
        switch(c.page()){
            case DARK_ARC_SEEK -> {
                m.crescent(g.add(0,1.2,0),side,UP,lerp(1.0,2.2,wave),.18,spin,VIOLET,decay);
                m.spikes(g.add(0,1,0),lerp(.5,2.1,wave),6,-spin,DARK,VIOLET,decay);
            }
            case BLACK_HOLE_ARROW -> {
                m.orbit(g.add(0,1.0,0),lerp(1.65,.36,e),-spin,DARK,VIOLET);
                m.spiral(g,lerp(4,.55,e),spin,VIOLET,decay);
            }
            case ABSOLUTE_ZERO -> {
                double r=lerp(.6,7,wave);
                m.ring(g,EAST,NORTH,r,.20,-spin,32,ICE,decay);
                m.crystals(g,r*.80,11,spin*.2,ICE,decay);
                m.spikes(g.add(0,.6,0),r*.58,8,spin*.1,BLUE,WHITE,decay*.75);
            }
            case FLARE_BURST -> {
                double r=lerp(.8,7,wave);
                m.ring(g,EAST,NORTH,r,.34,spin,32,FIRE,decay);
                m.spikes(g.add(0,1.0,0),r,13,-spin*.35,FIRE,GOLD,decay);
            }
            case GRAVITY_ABYSS -> {
                m.spiral(g,lerp(9.5,.5,e),spin,VIOLET,decay);
                m.orbit(g.add(0,1.4,0),lerp(2.8,.45,e),-spin,DARK,PINK);
                m.ring(g.add(0,.05,0),EAST,NORTH,lerp(10,.55,e),.26,-spin,32,PINK,decay*.7);
            }
            case WHITE_NOVA -> {
                double r=lerp(.7,24,wave);
                m.ring(g,EAST,NORTH,r,.35,spin,44,WHITE,decay);
                m.ring(g.add(0,.25,0),EAST,NORTH,r*.72,.25,-spin,36,GOLD,decay*.9);
                m.ray(g,g.add(0,lerp(10,.4,e),0),lerp(.58,.08,e),WHITE,decay);
                m.spikes(g.add(0,1.0,0),Math.min(13,r),13,spin*.25,WHITE,GOLD,decay*.72);
            }
            case SHINING_LANCE -> {
                m.star(g,lerp(.55,2.45,wave),WHITE,decay);
                m.ray(g,g.add(horizontal.scale(lerp(3,.5,e))),.18,GOLD,decay);
                m.ring(g,side,UP,lerp(.6,2.5,wave),.09,spin,20,GOLD,decay);
            }
            case DARKNESS_LANCE -> {
                m.crescent(g,side,UP,lerp(.8,2.8,wave),.20,spin,PINK,decay);
                m.helix(g.subtract(horizontal.scale(3)),g.add(horizontal.scale(2.2)),lerp(.42,.15,e),spin,VIOLET,decay);
                m.spikes(g.add(0,.4,0),lerp(.8,2.4,wave),6,-spin,DARK,VIOLET,decay);
            }
            case ANNIHILATION_SPHERE -> {
                m.orbit(g.add(0,.95,0),lerp(2.6,.15,e),spin,DARK,PINK);
                m.ring(g,side,UP,lerp(1.5,3.7,wave),.18,-spin,28,VIOLET,decay);
                m.ray(g,g.add(0,lerp(7,.4,e),0),lerp(.46,.055,e),PINK,decay);
            }
            case INFINITY_DETONATION -> {
                for(int i=0;i<3;i++){
                    double tt=Math.max(0,Math.min(1,(t-i*.20)*1.8));
                    if(t<i*.20)continue;
                    double r=lerp(.6,Math.min(16,5.5*(i+1)),ease(tt));
                    m.ring(g.add(0,i*.18,0),EAST,NORTH,r,.28,spin*(i+1),32,i==2?GOLD:FIRE,decay);
                    m.spikes(g.add(0,.65+i*.32,0),r*.70,9,-spin*.45,RED,GOLD,decay*.64);
                }
            }
            case DARK_PRESS -> {
                for(int i=0;i<3;i++)m.ring(g.add(0,.15+i*.24,0),EAST,NORTH,lerp(3.3,.55,e)*(1-i*.12),.21,spin+i,24,VIOLET,decay);
                m.ray(g.add(0,3.8*(1-e),0),g,.30,PINK,decay);
            }
            case NARAKU -> {
                m.prison(g,lerp(2.2,.45,e),lerp(3.6,.8,e),spin,VIOLET,decay);
                m.spikes(g.add(0,1.2,0),lerp(2.2,.6,e),8,spin,DARK,PINK,decay);
            }
            case APOCALYPSE_ABYSS -> {
                for(int i=0;i<4;i++){
                    double a=i*TAU/4; Vec3 marker=g.add(Math.cos(a)*lerp(7,.6,e),.05,Math.sin(a)*lerp(7,.6,e));
                    m.ray(marker,marker.add(0,lerp(5,.1,e),0),.25,GOLD,decay);
                    m.ray(marker,g,.15,FIRE,decay);
                }
                m.ring(g,EAST,NORTH,lerp(9.5,1.0,e),.26,-spin,36,GOLD,decay);
                m.ray(g,g.add(0,lerp(8,.2,e),0),lerp(.65,.07,e),WHITE,decay);
            }
            default -> {}
        }
    }
    private static final class Mesh {
        private final PoseStack pose; private final VertexConsumer out; private final Vec3 camera;
        private final int alpha; private int faces=0;
        Mesh(PoseStack pose,VertexConsumer out,Vec3 camera,int alpha){this.pose=pose;this.out=out;this.camera=camera;this.alpha=alpha;}
        private void quad(Vec3 p,Vec3 q,Vec3 r,Vec3 s,int color,double opacity){
            if(faces>=420||!Double.isFinite(opacity)||opacity<=.025)return; faces++;
            int a=(int)Math.max(1,Math.min(240,alpha*opacity));
            Vec3[] points={p,q,r,s}; int red=(color>>16)&255,green=(color>>8)&255,blue=color&255;
            for(int side=0;side<2;side++)for(int i=0;i<4;i++){
                Vec3 v=points[side==0?i:3-i].subtract(camera);
                out.addVertex(pose.last().pose(),(float)v.x,(float)v.y,(float)v.z).setColor(red,green,blue,a)
                    .setUv(i==0||i==1?0:1,i==0||i==3?0:1).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
            }
        }
        private Vec3 circle(Vec3 c,Vec3 u,Vec3 v,double r,double a){return c.add(u.scale(r*Math.cos(a))).add(v.scale(r*Math.sin(a)));}
        void ring(Vec3 c,Vec3 u,Vec3 v,double r,double thickness,double phase,int segments,int color,double opacity){
            if(r<.02)return;double inner=Math.max(0,r-thickness);
            for(int i=0;i<segments;i++){
                double a=phase+i*TAU/segments,b=phase+(i+1)*TAU/segments;
                double halo=thickness*.65;
                quad(circle(c,u,v,Math.max(0,inner-halo),a),circle(c,u,v,r+halo,a),
                    circle(c,u,v,r+halo,b),circle(c,u,v,Math.max(0,inner-halo),b),color,opacity*.20);
                quad(circle(c,u,v,inner,a),circle(c,u,v,r,a),circle(c,u,v,r,b),circle(c,u,v,inner,b),color,opacity);
            }
        }
        void ray(Vec3 a,Vec3 b,double width,int color,double opacity){
            Vec3 d=b.subtract(a);if(d.lengthSqr()<1e-7)return;d=d.normalize();
            Vec3 u=d.cross(Math.abs(d.y)>.8?EAST:UP).normalize().scale(width);
            Vec3 v=d.cross(u).normalize().scale(width);
            Vec3 gu=u.scale(2.4),gv=v.scale(2.4);
            // Bounded halo ribbons make the energy look illuminated without a postprocess shader.
            quad(a.add(gu),a.subtract(gu),b.subtract(gu),b.add(gu),color,opacity*.19);
            quad(a.add(gv),a.subtract(gv),b.subtract(gv),b.add(gv),color,opacity*.19);
            quad(a.add(u),a.subtract(u),b.subtract(u),b.add(u),color,opacity);
            quad(a.add(v),a.subtract(v),b.subtract(v),b.add(v),color,opacity);
        }
        void crescent(Vec3 c,Vec3 u,Vec3 v,double r,double width,double phase,int color,double opacity){
            int n=16;
            for(int i=0;i<n;i++){
                double a=phase+i*Math.PI*1.35/n,b=phase+(i+1)*Math.PI*1.35/n;
                double wa=width*Math.sin(Math.PI*i/n),wb=width*Math.sin(Math.PI*(i+1)/n);
                quad(circle(c,u,v,r-wa,a),circle(c,u,v,r+wa,a),circle(c,u,v,r+wb,b),circle(c,u,v,r-wb,b),color,opacity);
            }
        }
        void star(Vec3 c,double size,int color,double opacity){
            ray(c.add(0,-size,0),c.add(0,size,0),size*.12,color,opacity);
            ray(c.add(size,0,0),c.add(-size,0,0),size*.12,color,opacity);
            ray(c.add(0,0,size),c.add(0,0,-size),size*.12,color,opacity);
            diamond(c,size*.32,size*.42,color,opacity);
        }
        void diamond(Vec3 c,double w,double h,int color,double opacity){
            Vec3 top=c.add(0,h,0),bottom=c.add(0,-h,0);
            for(int i=0;i<4;i++){
                double a=i*TAU/4,b=(i+1)*TAU/4;
                Vec3 p=c.add(Math.cos(a)*w,0,Math.sin(a)*w),q=c.add(Math.cos(b)*w,0,Math.sin(b)*w);
                quad(top,p,q,top,color,opacity);quad(bottom,q,p,bottom,color,opacity*.7);
            }
        }
        void orbit(Vec3 c,double r,double phase,int core,int accent){
            // Open rings make a volumetric core without a large occluding opaque box.
            diamond(c,r*.43,r*.55,core,.95);
            ring(c,EAST,NORTH,r,.10,phase,22,accent,.9);
            ring(c,EAST,UP,r*.83,.08,-phase,20,accent,.85);
            Vec3 tilted=new Vec3(Math.cos(phase),0,Math.sin(phase));
            ring(c,tilted,UP,r*1.1,.07,phase,20,WHITE,.62);
        }
        void spiral(Vec3 c,double r,double phase,int color,double opacity){
            for(int arm=0;arm<3;arm++){
                Vec3 p=null;
                for(int i=0;i<14;i++){
                    double t=i/13.0,a=phase+arm*TAU/3+t*TAU*1.15;
                    Vec3 q=c.add(Math.cos(a)*r*t,t*.9,Math.sin(a)*r*t);
                    if(p!=null)ray(p,q,.055+.065*t,color,opacity*(.45+.55*t));p=q;
                }
            }
        }
        void spikes(Vec3 c,double r,int count,double phase,int base,int tip,double opacity){
            for(int i=0;i<count;i++){
                double a=phase+i*TAU/count;Vec3 dir=new Vec3(Math.cos(a),.12+.12*(i%3),Math.sin(a));
                Vec3 end=c.add(dir.scale(r)),start=c.add(dir.scale(r*.42));
                ray(start,end,.10+Math.min(.12,r*.016),base,opacity);
                ray(start.add(dir.scale(r*.10)),end,.045,tip,opacity*.8);
            }
        }
        void crystals(Vec3 c,double radius,int count,double phase,int color,double opacity){
            for(int i=0;i<count;i++){
                double a=phase+i*TAU/count;
                Vec3 v=c.add(Math.cos(a)*radius,.30+(i%3)*.25,Math.sin(a)*radius);
                double h=.36+Math.min(1.9,radius*.27)+(i%3)*.2;
                diamond(v,.13+Math.min(.24,radius*.045),h,color,opacity);
            }
        }
        void prison(Vec3 c,double r,double h,double phase,int color,double opacity){
            ring(c,EAST,NORTH,r,.12,phase,20,color,opacity);ring(c.add(0,h,0),EAST,NORTH,r,.12,-phase,20,color,opacity);
            for(int i=0;i<8;i++){
                double a=phase+i*TAU/8;Vec3 b=c.add(Math.cos(a)*r,0,Math.sin(a)*r);
                ray(b,b.add(0,h,0),.075,color,opacity);ray(b,b.add(Math.cos(a+.5)*.18,h,Math.sin(a+.5)*.18),.038,PINK,opacity*.7);
            }
        }
        void helix(Vec3 a,Vec3 b,double radius,double phase,int color,double opacity){
            Vec3 d=b.subtract(a);if(d.lengthSqr()<1e-6)return;
            Vec3 n=d.normalize(),u=n.cross(Math.abs(n.y)>.8?EAST:UP).normalize(),v=n.cross(u);Vec3 p=null;
            for(int i=0;i<15;i++){double t=i/14.0,w=phase+t*TAU*2;Vec3 c=a.add(d.scale(t)).add(u.scale(Math.cos(w)*radius)).add(v.scale(Math.sin(w)*radius));if(p!=null)ray(p,c,.045,color,opacity);p=c;}
        }
    }
}
