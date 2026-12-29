package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

/** Native accepted-hit reaction art, independent of the central casting shapes.
 * All paths are world-space around the observed victim; no model/physics mutations. */
public final class DiabloHitScenes extends GlowPieces {
    public DiabloHitScenes(GlowMesh mesh){super(mesh);}
    public static int life(Page page){return switch(page){
        case ABSOLUTE_ZERO,CROSS_BLIZZARD->120;
        case FREEZE_ZONE->60;
        case MAGIC_MINE->20;
        case FLARE_BURST,INFINITY_DETONATION->60;
        case BLACK_HOLE_ARROW,GRAVITY_ABYSS,DARKNESS_LANCE,NARAKU->44;
        case DARK_PRESS,APOCALYPSE_ABYSS,SHINING_LANCE,ANNIHILATION_SPHERE->36;
        case WHITE_NOVA,DARK_ARC_SEEK->28;
        case LIGHTNING_BULLET->16; case AERO_SHREDDER->30; case MULTIPLEX_MAGIC->72;
        case MATOI_IZUNA->68;
        case HEAVENS_FALL,DARK_BULLET->10;
        default->0;
    };}
    public static int life(Page page,int coldTicks){return coldTicks==-1?24:coldTicks!=0?Math.abs(coldTicks):life(page);}
    private static double bound(double x,double lo,double hi){return Double.isFinite(x)?Math.max(lo,Math.min(hi,x)):lo;}
    private void fan(double x,double y,double z,double r,double high,double a,int color){
        for(int i=0;i<many(14);i++){
            double q=clamp((t-rnd(i,1)*4)/19),g=rnd(i,2)*6.283,dist=r*(.38+1.25*q),sy=y+high*(.15+.85*rnd(i,3))*q;
            if(q<=0||q>=1)continue;
            beam(STREAK,p(x+Math.cos(g)*dist*.65,sy-.25,z+Math.sin(g)*dist*.65),p(x+Math.cos(g)*dist,sy+.10,z+Math.sin(g)*dist),.06,color,a*(1-q),a*(1-q)*.3);
        }
    }
    private void wrap(double x,double y,double z,double r,double height,double fade,int color,int turns){
        for(int i=0;i<many(4);i++){
            final double angle=i*6.283/many(4)+clock*.11;
            thread(q->{double g=angle+q*6.283*turns,rad=r*(.76+.24*Math.sin(q*Math.PI));return p(x+Math.cos(g)*rad,y+height*q,z+Math.sin(g)*rad);},q->fade*Math.sin(Math.PI*q),18,.055,color);
        }
    }
    private void slash(double x,double y,double z,double r,double height,double alpha,int color,int direction){
        thread(q->{double g=q*Math.PI*1.7+direction*.8;return p(x+Math.cos(g)*r,y+height*(.18+.66*q),z+Math.sin(g)*r);},q->alpha*Math.sin(Math.PI*q),28,.10,color);
    }
    /** Broad sculpted ice prism, with staggered facets rather than crossed light streaks. */
    private void iceCrystal(double x,double y,double z,double width,double height,double rotation,double alpha){
        if(height<.02||width<.02)return;
        int n=6; double[][] base=new double[n][],mid=new double[n][];
        for(int i=0;i<n;i++){
            double g=rotation+i*Math.PI*2/n;
            base[i]=p(x+Math.cos(g)*width*.70,y,z+Math.sin(g)*width*.70);
            mid[i]=p(x+Math.cos(g)*width,y+height*.56,z+Math.sin(g)*width);
        }
        double[] tip=p(x+Math.cos(rotation)*width*.28,y+height,z+Math.sin(rotation)*width*.28);
        int[] palette={0x83C9E9,0xCBEAF7,0x62A8D3,0xAFDFF1,0x4C94BD,0xE8F9FF};
        for(int i=0;i<n;i++){
            int j=(i+1)%n,c=color(palette[i],alpha),b=color(mix(palette[i],0xF3FBFF,.28),alpha);
            quad(GlowMesh.SOLID,FULL,base[i],mid[i],mid[j],base[j],0,1,c,b,b,c);
            quad(GlowMesh.SOLID,FULL,mid[i],tip,tip,mid[j],0,1,b,color(0xF4FDFF,alpha),color(0xF4FDFF,alpha),b);
        }
    }
    private void pressureFractures(double x,double y,double z,double r,double a){
        for(int i=0;i<7;i++){
            double angle=i*2.399963+rnd(i,22)*.4,dx=Math.cos(angle),dz=Math.sin(angle);
            double[] last=p(x+dx*r*.22,y+.025,z+dz*r*.22);
            for(int j=1;j<=4;j++){
                double d=r*(.22+j*.38),bend=(rnd(i,j+29)-.5)*r*.32;
                double[] next=p(x+dx*d-dz*bend,y+.026,z+dz*d+dx*bend);
                double vx=next[0]-last[0],vz=next[2]-last[2],len=Math.max(.001,Math.hypot(vx,vz)),w=r*.042*(1-.1*j);
                int c=color(0x201829,a*.86);
                quad(GlowMesh.SOLID,FULL,p(last[0]-vz/len*w,last[1],last[2]+vx/len*w),p(last[0]+vz/len*w,last[1],last[2]-vx/len*w),p(next[0]+vz/len*w,next[1],next[2]-vx/len*w),p(next[0]-vz/len*w,next[1],next[2]+vx/len*w),0,1,c,c,c,c);
                last=next;
            }
        }
    }
    public void draw(Page page,int nonce,double age,double x,double y,double z,double width,double height,boolean survived){
        draw(page,nonce,age,x,y,z,width,height,survived,0);
    }
    public void draw(Page page,int nonce,double age,double x,double y,double z,double width,double height,boolean survived,int coldTicks){
        int lifetime=life(page,coldTicks);if(lifetime<=0||!Double.isFinite(age)||age<0||age>=lifetime)return;
        t=clock=age;life=lifetime;seed=nonce;
        double r=bound(width*.85,.42,3),h=bound(height,.55,7),in=ease((age+1)/3),out=1-ease((age-(lifetime-15))/15),a=in*out*(survived?1:.65);
        double pulse=1-ease(age/16),opening=out(0,12);
        double cy=y+h*.52;
        switch(page){
            case LIGHTNING_BULLET -> {dot(x,cy,z,r*.8,h*.3,0xFFF1FA,a*pulse);fan(x,cy,z,r*1.45,h*.55,a,0xFFD9ED);}
            case AERO_SHREDDER -> {wrap(x,y,z,r*1.4,h,a*.75,0xDDF39B,1);slash(x,y,z,r*1.5,h,a*.8,0xF6FFD7,1);fan(x,cy,z,r*1.5,h,a*.6,0xBDD45C);}
            case MULTIPLEX_MAGIC -> {
                // The authoritative hit was accepted before this cue. Allow a full quiet
                // beat before revealing the surviving actual victim's abyssal fracture.
                if(!survived||age<20)break;
                double tear=ease((age-20)/7),power=tear*(1-ease((age-55)/17));
                double rad=bound(width*.54,.30,4.6),high=bound(height,.55,12),mid=y+high*.52;
                // Four jagged opaque body fissures conform to the estimated mob bounds.
                // No entity model swap: tear is attached to observed victim position.
                for(int i=0;i<4;i++){
                    double ang=i*Math.PI/2+.37,dx=Math.cos(ang),dz=Math.sin(ang);
                    for(int j=0;j<9;j++){
                        double u=j/9.0,v=(j+1)/9.0,s0=(rnd(i*11+j,19)-.5)*rad*.36,s1=(rnd(i*11+j+1,19)-.5)*rad*.36;
                        double w=.12*rad*tear*(.26+.74*Math.sin(Math.PI*(u+v)*.5));
                        double h0=mid+(u-.5)*high*.78*tear,h1=mid+(v-.5)*high*.78*tear;
                        double bx=x+dx*(rad+.055)-dz*s0,bz=z+dz*(rad+.055)+dx*s0;
                        double ex=x+dx*(rad+.055)-dz*s1,ez=z+dz*(rad+.055)+dx*s1;
                        int black=color(0x000000,power),rim=color(0x6F0515,power*.94);
                        quad(GlowMesh.SOLID,FULL,p(bx-dz*w,h0,bz+dx*w),p(bx+dz*w,h0,bz-dx*w),p(ex+dz*w,h1,ez-dx*w),p(ex-dz*w,h1,ez+dx*w),0,1,black,black,black,black);
                        beam(LINE,p(bx-dz*w,h0,bz+dx*w),p(ex-dz*w,h1,ez+dx*w),.038*rad,0xB30F28,power*.9,power*.8);
                        if(j%3==1)beam(LINE,p(bx,h0,bz),p(bx-dz*.34*rad,h0+.12*high,bz+dx*.34*rad),.034*rad,0x72152B,power*.68,0);
                    }
                }
                // Crimson strands pour OUT of the slit, not from an area portal.
                int strands=Math.max(4,many(14));
                for(int i=0;i<strands;i++){
                    double angle=i*2.399963+rnd(i,22)*.25,drop=(age*.055+rnd(i,35))%1;
                    double originY=mid+(rnd(i,20)-.5)*high*.58*tear;
                    double[] last=p(x+Math.cos(angle)*rad,originY,z+Math.sin(angle)*rad);
                    for(int j=1;j<=9;j++){
                        double q=j/9.0,length=rad*(.13+1.85*q)*tear,turn=angle+q*.9+.24*Math.sin(age*.12+q*7+i);
                        double sy=originY+high*(.25*Math.sin(q*Math.PI)-.75*q*q)*tear;
                        double[] next=p(x+Math.cos(turn)*length,sy,z+Math.sin(turn)*length);
                        double a0=power*Math.sin(Math.PI*(.15+.85*q))*(.48+.52*Math.sin(Math.PI*drop));
                        beam(STREAK,last,next,.08+.045*rad,0x4C061D,a0*.84,a0*.8);
                        beam(LINE,last,next,.035+.024*rad,0xD3132F,a0*.85,a0*.70);
                        last=next;
                    }
                }
            }
            case MATOI_IZUNA -> {
                double glow=a*(calm?.38:1),radius0=bound(width*.72,.55,5.8),high=bound(height,.65,12);
                int n=Math.max(5,many(15));
                for(int i=0;i<n;i++){
                    double g=i*2.399963+clock*.045,radius=radius0*(.87+.25*rnd(i,28)),dx=Math.cos(g),dz=Math.sin(g);
                    double[] last=p(x+dx*radius,y-.04,z+dz*radius);
                    for(int j=1;j<=10;j++){
                        double hq=j/10.0,side=(rnd(i*13+j,40+(int)(clock/4))-.5)*radius0*1.35;
                        double taper=.75+.32*Math.sin(Math.PI*hq),w=Math.max(.075,Math.min(.32,radius0*.10));
                        double[] next=p(x+dx*radius*taper-dz*side,y+high*hq,z+dz*radius*taper+dx*side);
                        beam(LINE,last,next,w*4.3,0x8D26FF,glow*.62,glow*.48);
                        beam(LINE,last,next,w*2.2,0xD67CFF,glow*.90,glow*.78);
                        beam(LINE,last,next,w*.78,0xFFF8FF,glow,glow*.96);
                        if(j==3||j==7){
                            double branchReach=radius0*.38;
                            beam(LINE,next,p(next[0]+dx*branchReach,next[1]+high*.12,next[2]+dz*branchReach),w*.82,0xFFE2FF,glow*.85,0);
                        }
                        last=next;
                    }
                }
                dot(x,y+high*.52,z,radius0*1.2,high*.55,0xF4BCFF,glow*.55);
            }
            case HEAVENS_FALL -> {
                double end=1-ease(age/10);
                for(int i=0;i<6;i++){double g=i*2.399963,d=r*(.4+.7*(1-end));dot(x+Math.cos(g)*d,cy+(.5-rnd(i,17))*h,z+Math.sin(g)*d,.09,.09,0x817563,end*.52);}
            }
            case DARK_BULLET -> {
                double end=1-ease(age/10);
                dot(x,cy,z,r*.45,h*.16,0xAB294D,end*.73);
                for(int i=0;i<5;i++){
                    double g=i*2.399963+rnd(i,4),d=r*(.25+.65*(1-end));
                    dot(x+Math.cos(g)*d,cy+(rnd(i,12)-.5)*h*.55,z+Math.sin(g)*d,.065,.065,0xFFC0D0,end*.75);
                }
            }
            case DARK_ARC_SEEK -> {
                slash(x,y,z,r*(.85+.3*opening),h,a*1.0,0xC065FF,1);
                slash(x,y,z,r*1.2,h,a*.64,0xF0B5FF,-1);
                fan(x,cy,z,r*2.0,h,a,0x944FFF);
            }
            case BLACK_HOLE_ARROW -> {
                wrap(x,y-.03,z,r*(1.65-.6*ease(age/30)),h,a*.9,0x7E3DD6,2);
                dot(x,cy,z,r*.66,r*.66,0x40136B,a*.5);
                ring(x,y+.05,z,r*(1.6-.85*ease(age/35)),.07,0xD3AAFF,a*.78);
            }
            case ABSOLUTE_ZERO,FREEZE_ZONE,CROSS_BLIZZARD -> {
                if(coldTicks==-1){fan(x,y+h*.35,z,r*1.6,h,a*.7,0xCAEEFF);dot(x,cy,z,r*.85,h*.6,0xD7F5FF,a*.25);break;}
                if(coldTicks< -1){
                    // Sustained, low-cost frost on the slowed body, not a hard frozen prison.
                    for(int i=0;i<6;i++){
                        double g=i*Math.PI/3+clock*.025,dy=.12+.68*rnd(i,21);
                        double bx=x+Math.cos(g)*r*.82,bz=z+Math.sin(g)*r*.82;
                        dot(bx,y+h*dy,bz,r*.23,h*.12,0xDCF7FF,a*.56);
                        iceCrystal(bx,y+h*dy-.08,bz,r*.13,h*.17,g,a*.58);
                    }
                    wrap(x,y,z,r*.94,h,a*.42,0x9ADFFF,1);
                    ring(x,y+.06,z,r*.92,.05,0xD9F7FF,a*.72);
                    dot(x,cy,z,r*.90,h*.55,0xD7F5FF,a*.16);
                    break;
                }
                // A solid, translucent faceted frozen prison rises from the feet.
                double grow=ease(age/5),release=1-ease((age-(lifetime-15))/15);
                double solid=a*release*.91;
                if(survived){
                    // Eight overlapping broad ice prisms visibly surround the actual mob.
                    for(int i=0;i<8;i++){
                        double g=i*Math.PI/4+rnd(i,4)*.16,d=r*.69,ht=h*(.92+.28*rnd(i,5))*grow;
                        iceCrystal(x+Math.cos(g)*d,y-.05,z+Math.sin(g)*d,r*.56,ht,g,solid);
                    }
                }
                for(int i=0;i<many(10);i++){
                    double g=i*2.399963,d=r*(1.1+.25*rnd(i,6));
                    iceCrystal(x+Math.cos(g)*d,y-.04,z+Math.sin(g)*d,r*.38,h*(.3+.45*rnd(i,7))*grow,g,solid*.76);
                }
                dot(x,cy,z,r*.95,h*.55,0xB5E8FF,a*.12);
                if(age<14||age>lifetime-18)fan(x,y+h*.35,z,r*1.9,h,a*.75,0xC8F2FF);
            }
            case FLARE_BURST, INFINITY_DETONATION -> {
                for(int i=0;i<many(22);i++){
                    double g=i*2.399963+clock*.05,r0=r*(.7+.5*rnd(i,15)),ht=h*(.55+.6*rnd(i,16))*(.76+.24*Math.sin(age*.5+i));
                    double bx=x+Math.cos(g)*r0,bz=z+Math.sin(g)*r0;
                    beam(STREAK,p(bx,y-.06,bz),p(bx+Math.cos(g)*.3,y+ht,bz+Math.sin(g)*.3),.14,0xFF6329,a*.78,0);
                    beam(LINE,p(bx,y,bz),p(bx,y+ht*.67,bz),.05,0xFFE4A0,a*.82,0);
                }
                fan(x,cy,z,r*2.4,h,a*.82,0xFFAC48);
                if(page==Page.INFINITY_DETONATION)for(int i=0;i<3;i++){double q=clamp((age-i*8)/13);if(q>0&&q<1)ring(x,y+.12+i*.16,z,r*(1+1.7*q),.09,0xFF8135,a*(1-q));}
            }
            case GRAVITY_ABYSS -> {
                // Broad pressure bands visibly descend, ending at a dark fracture
                // decal under the feet; no destructive world mutation.
                pressureFractures(x,y,z,r*1.9,a);
                for(int i=0;i<4;i++){
                    double q=clamp((age-i*4)/18);
                    if(q>0&&q<1)ring(x,y+.06+h*1.8*(1-q),z,r*(2.1-.6*q),.10,0xA77AD9,a*Math.sin(Math.PI*q));
                }
                for(int i=0;i<many(12);i++){
                    double g=i*2.399963,d=r*(1.3+.25*rnd(i,31)),drop=1-clamp((age-rnd(i,33)*5)/18);
                    beam(STREAK,p(x+Math.cos(g)*d,y+h*2.0*drop,z+Math.sin(g)*d),p(x+Math.cos(g)*d,y+.03,z+Math.sin(g)*d),.065,0x8360B6,a*.7,a*.15);
                }
            }
            case SHINING_LANCE -> {
                fan(x,cy,z,r*2.7,h,a*.9,0xF3FAFF);
                dot(x,cy,z,r*1.2*opening,h*.72*opening,0xF1F9FF,pulse*.6);
                ring(x,y+.09,z,r*(1+opening),.10,0xC4F0FF,a*.82);
                slash(x,y,z,r*1.05,h,a*.64,0xF6D6FF,1);
            }
            case DARKNESS_LANCE -> {
                wrap(x,y,z,r*.96,h,a*.88,0xB65BCA,1);
                dot(x,cy,z,r*.74,h*.44,0x55246C,a*.3);
                slash(x,y,z,r*1.4,h,a*.74,0xEE84DC,-1);
            }
            case DARK_PRESS -> {
                double lift=h*(1.6-.9*ease(age/24));
                for(int i=0;i<many(9);i++){double g=i*6.283/many(9),d=r*(1.5-.55*opening);beam(STREAK,p(x+Math.cos(g)*d,y+lift,z+Math.sin(g)*d),p(x+Math.cos(g)*r,y+.02,z+Math.sin(g)*r),.10,0xB56CFF,a*.65,a*.18);}
                ring(x,y+.10,z,r*(1.9-.85*opening),.11,0xD2A1FF,a*.78);
            }
            case NARAKU -> {
                // Dark violet wrapping while alive; shrinking dust only after actual native defeat.
                if(survived){
                    wrap(x,y,z,r*1.1,h,a*.8,0x7C2D95,2);
                    ring(x,y+.08,z,r*1.28,.075,0xCA58AF,a*.7);
                }else{
                    double vanish=1-ease(age/28);
                    for(int i=0;i<many(36);i++){double g=i*2.399963+age*.14,d=r*(.4+.9*rnd(i,77))*vanish;
                        dot(x+Math.cos(g)*d,cy+(rnd(i,82)-.5)*h*vanish,z+Math.sin(g)*d,.085*vanish,.07*vanish,i%2==0?0xCD53BB:0x6D227F,a*vanish);
                    }
                }
            }
            case ANNIHILATION_SPHERE -> {
                wrap(x,y-.08,z,r*(2.1-1.0*ease(age/22)),h*1.22,a,0xE172FF,2);
                ring(x,y+.1,z,r*(2.5-1.7*ease(age/22)),.14,0xD394FF,a);
                fan(x,cy,z,r*2.2,h,a*.8,0xAC48E0);
            }
            case APOCALYPSE_ABYSS -> {
                // Accepted-hit body envelope; main server-timed domain carries the elemental sequence.
                for(int i=0;i<4;i++){final double g=i*Math.PI/2;thread(q->{double d=r*(1.8-.9*q);return p(x+Math.cos(g)*d,y+h*Math.sin(q*Math.PI),z+Math.sin(g)*d);},q->a*Math.sin(Math.PI*q),18,.10,0xE392FF);}
                ring(x,y+.1,z,r*(1.8-.6*opening),.09,0xFCE4FF,a*.7);
                dot(x,cy,z,r*.75,h*.55,0xFFFFFF,a*(calm?.12:.28));
            }
            case MAGIC_MINE,WHITE_NOVA -> {
                // Strictly post-hit only, never a trail on the descending star.
                fan(x,cy,z,r*3.0,h*1.45,a*.55,0xF3F8FF);
                dot(x,cy,z,r*1.1,h*.7,0xE2F4FF,pulse*.65);
            }
            default -> {}
        }
    }
}
