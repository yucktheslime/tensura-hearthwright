package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles;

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
        case LIGHTNING_BULLET->16; case AERO_SHREDDER->30; case MULTIPLEX_MAGIC->CrossReverieAttackProfiles.MULTIPLEX_WOUND_DELAY+128;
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
                // Native accepted survivor, with a deliberate post-beam quiet interval
                // shared with the server's wound schedule. No effects on misses/dead mobs.
                if(!survived||age<CrossReverieAttackProfiles.MULTIPLEX_WOUND_DELAY)break;
                double local=age-CrossReverieAttackProfiles.MULTIPLEX_WOUND_DELAY;
                double tear=ease(local/18),tail=1-ease((local-104)/24);
                double power=ease(local/9)*tail;
                double rad=bound(width*.52,.13,4.3),high=bound(height,.20,12),mid=y+high*.56;
                // Scale from both actual dimensions, not a fixed player-sized effect.
                // Slender/tall and wide/short bodies have different extent, while tiny
                // mobs never receive an enormous minimum-length stream.
                double size=bound(Math.sqrt(Math.max(.04,width*height)),.20,9);
                int fractures=3+(int)(rnd(0,108)*2),strands=4+(int)(rnd(0,109)*3),steps=30/strands,sides=4;
                double baseAngle=rnd(0,110)*Math.PI*2;
                // Each victim has persistent, seeded irregular wound locations,
                // varying slant, height, breadth, and delay. No frame-random flicker.
                for(int i=0;i<fractures;i++){
                    double angle=baseAngle+i*2.399963+rnd(i,111)*.75,dx=Math.cos(angle),dz=Math.sin(angle);
                    double u0=.18+.64*rnd(i,112),centerY=y+high*u0;
                    double heightFrac=.24+.43*rnd(i,113),w0=rad*(.17+.18*rnd(i,114));
                    double onset=ease((local-rnd(i,115)*8)/12)*tail;
                    for(int j=0;j<6;j++){
                        double u=j/6.0,v=(j+1)/6.0,slant=(rnd(i,116)-.5)*rad*.68;
                        double s0=(rnd(i*11+j,19)-.5)*rad*.32+slant*(u-.5),s1=(rnd(i*11+j+1,19)-.5)*rad*.32+slant*(v-.5);
                        double w=w0*tear*(.30+.70*Math.sin(Math.PI*(u+v)*.5));
                        double h0=bound(centerY+(u-.5)*high*heightFrac*tear,y+.03*high,y+.97*high),h1=bound(centerY+(v-.5)*high*heightFrac*tear,y+.03*high,y+.97*high);
                        double bx=x+dx*(rad+.025)-dz*s0,bz=z+dz*(rad+.025)+dx*s0;
                        double ex=x+dx*(rad+.025)-dz*s1,ez=z+dz*(rad+.025)+dx*s1;
                        int black=color(0x000000,onset);
                        quad(GlowMesh.SOLID,FULL,p(bx-dz*w,h0,bz+dx*w),p(bx+dz*w,h0,bz-dx*w),p(ex+dz*w,h1,ez-dx*w),p(ex-dz*w,h1,ez+dx*w),0,1,black,black,black,black);
                        beam(STREAK,p(bx,h0,bz),p(ex,h1,ez),Math.max(.05,w0*1.8),0xF2082B,onset*.88,onset*.76);
                    }
                }
                // 4–6 variable-length opaque 3D streams from different surface anchors.
                // Each jet slowly extends, ripples, then gradually fades at the end.
                // Geometry uses a tangent-aligned four-sided section, so steep upward
                // and falling jets still read as thick solid black rather than ribbons.
                for(int i=0;i<strands;i++){
                    double lag=rnd(i,121)*15,jetAge=Math.max(0,local-lag),grow=ease(jetAge/(16+10*rnd(i,122)));
                    double jetPower=ease(jetAge/9)*tail;if(jetPower<.004)continue;
                    double angle=baseAngle+i*2.399963+(rnd(i,123)-.5)*1.22;
                    double originY=y+high*(.14+.73*rnd(i,124)),originR=rad*(.90+.12*rnd(i,125));
                    double startX=x+Math.cos(angle)*originR,startZ=z+Math.sin(angle)*originR;
                    double reach=bound(size*(1.45+2.35*rnd(i,126)),.32,24)*grow;
                    double lift=reach*(rnd(i,127)*1.46-.64),curve=(rnd(i,128)-.5)*reach*.74;
                    double w0=bound(size*(.14+.17*rnd(i,129)),.045,2.2);
                    double[][] prev=null;double[] last=null,prevAxis=null;
                    for(int j=0;j<=steps;j++){
                        double q=j/(double)steps,turn=angle+(rnd(i,130)-.5)*1.0*q+.13*Math.sin(local*.11+q*8+i);
                        double dist=reach*q;
                        double sideBend=curve*Math.sin(q*Math.PI)+reach*.07*Math.sin(q*8+local*.10+i)*q;
                        double sy=originY+lift*q+high*(.07+.14*rnd(i,131))*Math.sin(q*Math.PI)*grow;
                        double[] center=p(startX+Math.cos(turn)*dist-Math.sin(angle)*sideBend,sy,startZ+Math.sin(turn)*dist+Math.cos(angle)*sideBend);
                        double w=w0*grow*(1-.48*q)*(.78+.32*rnd(i*13+j,42)+.14*Math.sin(local*.19+j+i));
                        double[] axis=last==null?p(Math.cos(angle),lift/Math.max(.001,reach),Math.sin(angle)):p(center[0]-last[0],center[1]-last[1],center[2]-last[2]);
                        double len=Math.max(1e-6,Math.sqrt(axis[0]*axis[0]+axis[1]*axis[1]+axis[2]*axis[2]));axis=p(axis[0]/len,axis[1]/len,axis[2]/len);
                        if(prevAxis!=null&&len<1e-4)axis=prevAxis;
                        double sx=-axis[2],sz=axis[0],sl=Math.max(1e-6,Math.hypot(sx,sz));sx/=sl;sz/=sl;
                        double ux0=axis[1]*sz,uy0=axis[2]*sx-axis[0]*sz,uz0=-axis[1]*sx;
                        double[][] ring=new double[sides][];
                        for(int k=0;k<sides;k++){
                            double th=k*Math.PI*2/sides+.24*j+.20*rnd(i,132),cs=Math.cos(th),sn=Math.sin(th);
                            ring[k]=p(center[0]+w*(sx*cs+ux0*sn),center[1]+w*uy0*sn,center[2]+w*(sz*cs+uz0*sn));
                        }
                        if(prev!=null){
                            int black=color(0x000000,jetPower);
                            for(int k=0;k<sides;k++){int l=(k+1)%sides;quad(GlowMesh.SOLID,FULL,prev[k],ring[k],ring[l],prev[l],0,1,black,black,black,black);}
                            // Strong crimson bloom remains, not pink or a thin glow.
                            double flare=jetPower*(.83+.17*Math.sin(local*.16+i*1.4+j*.7));
                            beam(STREAK,last,center,w*5.8,0xF90827,flare*.99,flare*.91);
                            beam(LINE,p(center[0],center[1]+w*.8,center[2]),p(last[0],last[1]+w*.8,last[2]),w*.88,0xFF2038,flare*.95,flare*.76);
                            double bubble=Math.max(.07,size*.08+w*1.95)*(.68+.32*Math.sin(local*.21+i+j));
                            dot(center[0],center[1]+w*1.1,center[2],bubble,bubble*.85,0xFF0B2C,flare*.94);
                        }
                        last=center;prev=ring;prevAxis=axis;
                    }
                }
                // Turbulent deep/red central envelope moves with each random wound's
                // bounding body, then gradually dims after the sustained damage period.
                double bloom=power*(.80+.20*Math.sin(local*.14+baseAngle));
                if(!calm){
                    dot(x,mid,z,size*2.4,high*.92,0xF20023,bloom*.74);
                    dot(x,mid+high*(.08+.17*rnd(0,142)),z,size*1.65,high*.60,0xFF172E,bloom*.84);
                    dot(x,mid-high*.15,z,size*1.85,high*.52,0xA90019,bloom*.58);
                }
                for(int i=0;i<20;i++){
                    double u=(local*(.018+.018*rnd(i,143))+rnd(i,71))%1,g=baseAngle+i*2.399963+u*.85;
                    double d=(rad+size*(.25+2.4*u))*tear;
                    double hq=(rnd(i,72)-.5)*high*.82+u*high*.33;
                    double px=x+Math.cos(g)*d,py=mid+hq,pz=z+Math.sin(g)*d;
                    double bubble=Math.max(.065,size*.36)*(1-.55*u);
                    dot(px,py,pz,bubble,bubble*.76,i%3==0?0xFF3647:0xF9002B,power*.95*Math.sin(Math.PI*u));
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


