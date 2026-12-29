package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles;

/** New Diablo choreography using the proven Shadow soft-light geometry primitives, not the
 * Shadow attack choreography or palette. Phase clocks/range are server supplied. No world access. */
public final class DiabloFluidScenes extends GlowPieces {
    private static final int COLD=0x1C7EFF, ICE=0xA6E6FF, STAR=0xFFF4D3,
        VOID=0x451C93, AMETHYST=0xB24AFF, VIOLET_LIGHT=0xEAC3FF,
        CRIMSON=0xC31924,FIRE=0xFF7C21,GOLD=0xFFCF68, PALE=0xFFF3BB;
    public DiabloFluidScenes(GlowMesh mesh){super(mesh);}
    boolean staffHeld;
    boolean closeIce;
    double victimRadius=.5;
    private static double safe(double x){return Double.isFinite(x)?Math.max(0,Math.min(1,x)):0;}
    private static double smooth(double x){x=safe(x);return x*x*(3-2*x);}
    private static double out3(double x){x=1-safe(x);return 1-x*x*x;}
    public static double whiteFront(double seconds,double radius){return Math.max(.6,Math.min(64,radius))*safe(seconds/24.0);}
    public static double focusedOrb(double time,double duration){return 3.7-2.8*smooth(time/Math.max(1,duration));}
    public static int visualLife(Page page,int phase,int ticks){
        return phase==3&&page.grand?Math.max(ticks,page==Page.WHITE_NOVA?84:page==Page.ABYSSAL_THRONE?CrossReverieAttackProfiles.THRONE_SHATTER:page==Page.ANNIHILATION_SPHERE?56:page==Page.APOCALYPSE_ABYSS?CrossReverieAttackProfiles.APOCALYPSE_IMPACT:64):phase==3&&page==Page.SHINING_LANCE?Math.max(ticks,32):phase==3&&(page==Page.ABSOLUTE_ZERO||page==Page.CROSS_BLIZZARD)?Math.max(ticks,100):ticks;
    }
    private int hue(Page p){return switch(p){case WHITE_NOVA,SHINING_LANCE->0xC6E7FF;case DARK_ARC_SEEK->0xBA74FF;case BLACK_HOLE_ARROW,BLACK_WELL,GRAVITY_ABYSS->0x8550DD;case ABSOLUTE_ZERO->0x8EDFFF;case FLARE_BURST,INFINITY_DETONATION->FIRE;case DARKNESS_LANCE->0xCE57B5;case ANNIHILATION_SPHERE->AMETHYST;case DARK_PRESS->0xAC75FF;case NARAKU->0x649FCB;case APOCALYPSE_ABYSS->0xDD69F4;default->ICE;};}
    private int deep(Page p){return switch(p){case WHITE_NOVA,SHINING_LANCE->0x728EDC;case DARK_ARC_SEEK,BLACK_HOLE_ARROW,BLACK_WELL,GRAVITY_ABYSS,ANNIHILATION_SPHERE,DARK_PRESS->VOID;case ABSOLUTE_ZERO->0x246FAA;case FLARE_BURST,INFINITY_DETONATION->CRIMSON;case DARKNESS_LANCE->0x420C54;case NARAKU->0x163C70;case APOCALYPSE_ABYSS->0x6720A9;default->COLD;};}
    private int core(Page p){return switch(p){case WHITE_NOVA,SHINING_LANCE->0xEDF8FF;case ABSOLUTE_ZERO->0xEDFAFF;case DARK_ARC_SEEK,BLACK_HOLE_ARROW,BLACK_WELL,GRAVITY_ABYSS,ANNIHILATION_SPHERE,DARK_PRESS->VIOLET_LIGHT;case NARAKU->0xBBF1F5;case DARKNESS_LANCE->0xF1AFE6;default->PALE;};}
    private double alpha(double at,double duration,double in,double tail){return smooth(at/in)*smooth((duration-at)/tail);}
    /** Deterministic curved strands with tapered tips, moving pulse and broad source-specific palette. */
    private void ribbons(double x,double y,double z,double r,double height,int count,double shrink,double a,int rgb,int inner){
        for(int i=0;i<many(count);i++){
            final double start=i*2.3999632297+rnd(i,12)*.5,spin=(i%2==0?1:-1),offset=rnd(i,17),head=clock*.055;
            thread(q->{double theta=start+spin*(q*5.6+head);double d=r*(1-shrink*q*q)*(.86+.14*Math.sin(q*13+offset*6+clock*.17));
                return p(x+Math.cos(theta)*d,y+height*q,z+Math.sin(theta)*d);},
                q->a*Math.sin(Math.PI*q)*(.40+.60*Math.pow(.5+.5*Math.sin(q*12-clock*.24+offset*6.28),2)),22,Math.max(.035,r*.012),rgb);
        }
    }
    /** Colored torn tongues with three soft layers, not the default Shadow violet fire. */
    private void plume(double x,double y,double z,double r,double h,int count,double a,int rgb,int dark,int bright){
        if(r<.05||a<.01)return;
        int n=many(count);
        for(int i=0;i<n;i++){
            double ang=i*6.2831853/n+rnd(i,28)*.22,d=r*(.89+.20*rnd(i,31)),
                wave=.70+.30*Math.sin(clock*.33+i*.79),l=h*(.35+.65*rnd(i,30))*wave;
            double bx=x+Math.cos(ang)*d,bz=z+Math.sin(ang)*d,w=Math.max(.06,r*4/n);
            double[] a0=p(bx,y-.15*l,bz),b0=p(bx+Math.cos(ang)*l*.22,y+l,bz+Math.sin(ang)*l*.22);
            beam(STREAK,a0,b0,w*1.8,dark,a*.28,a*.04);
            beam(STREAK,a0,b0,w,rgb,a*.68,a*.20);
            beam(STREAK,a0,b0,w*.3,bright,a*.77,a*.03);
        }
    }
    private void pillarColor(double x,double y,double z,double height,double w,double a,int rgb,int dark,int bright){
        double[] lo=p(x,y,z),hi=p(x,y+height,z);
        beam(LINE,lo,hi,w*4,dark,a*.38,a*.02);
        beam(LINE,lo,hi,w*1.7,rgb,a*.68,a*.08);
        beam(LINE,lo,hi,w*.52,bright,a*.9,a*.16);
    }
    private void embers(double x,double y,double z,double r,double height,double a,int rgb,int bright){
        for(int i=0;i<many(65);i++){
            double q=safe((t-rnd(i,51)*15)/42);if(q<=0||q>=1)continue;
            double ang=rnd(i,58)*6.283+q*.6,d=r*(.25+.9*rnd(i,52))*out3(q),
                y1=y+height*(.2+.8*rnd(i,53))*Math.sin(Math.PI*q),s=.08+r*.006*rnd(i,54);
            dot(x+Math.cos(ang)*d,y1,z+Math.sin(ang)*d,s,s*1.5,i%3==0?bright:rgb,a*Math.sin(Math.PI*q));
        }
    }
    private void pulse(double x,double y,double z,double r,double width,double a,int rgb,int bright){
        ring(x,y,z,r,width*2,rgb,a*.35);ring(x,y+.05,z,r,width*.55,bright,a*.7);
    }
    /** Restrained diffraction: mostly white core; pink/gold/cyan/lavender edges at very low opacity. */
    private void prismBeam(double x,double y,double z,double tx,double ty,double tz,double w,double a){
        double[] A=p(x,y,z),B=p(tx,ty,tz);
        // Real three-dimensional tapered light envelope. The former flat streak
        // vanished when the camera looked straight down the beam axis.
        double vx=tx-x,vy=ty-y,vz=tz-z,len=Math.sqrt(vx*vx+vy*vy+vz*vz);
        if(len<.01||a<.005||w<.01)return;
        vx/=len;vy/=len;vz/=len;
        double sx=-vz,sy=0,sz=vx,sl=Math.hypot(sx,sz);
        if(sl<.001){sx=1;sz=0;sl=1;} sx/=sl;sz/=sl;
        double ux0=vy*sz-vz*sy,uy0=vz*sx-vx*sz,uz0=vx*sy-vy*sx;
        int n=18;
        for(int i=0;i<n;i++){
            double f=i*Math.PI*2/n,g=(i+1)*Math.PI*2/n;
            double x0=sx*Math.cos(f)+ux0*Math.sin(f),y0=sy*Math.cos(f)+uy0*Math.sin(f),z0=sz*Math.cos(f)+uz0*Math.sin(f);
            double x1=sx*Math.cos(g)+ux0*Math.sin(g),y1=sy*Math.cos(g)+uy0*Math.sin(g),z1=sz*Math.cos(g)+uz0*Math.sin(g);
            int hue=i%3==0?0xD7CFFF:i%3==1?0xB6F0FF:0xFFDFE8;
            int col=color(hue,a*.29),tail=color(0xEDF8FF,a*.10);
            double r=w*.92,tip=w*.25;
            quad(GlowMesh.LIGHT,FULL,p(x+x0*r,y+y0*r,z+z0*r),p(tx+x0*tip,ty+y0*tip,tz+z0*tip),
                p(tx+x1*tip,ty+y1*tip,tz+z1*tip),p(x+x1*r,y+y1*r,z+z1*r),0,1,col,tail,tail,col);
        }
        // The source and confirmed contact stay visible even viewed end-on.
        dot(x,y,z,w*.85,w*.85,0xE5F4FF,a*.56);
        dot(tx,ty,tz,w*.65,w*.65,0xFFFFFF,a*.76);
        beam(LINE,A,B,w*2.0,0xACD8FF,a*.30,a*.10);
        double[] colors={0xF7BCEB,0xFDE9AB,0xB6F5F0,0xC9D6FF};
        for(int i=0;i<4;i++){
            double shift=(i-1.5)*w*.49,ox=rx*shift,oy=ry*shift,oz=rz*shift;
            beam(LINE,p(x+ox,y+oy,z+oz),p(tx+ox*.26,ty+oy*.26,tz+oz*.26),w*.55,(int)colors[i],a*.27,a*.06);
        }
        beam(LINE,A,B,w*.94,0xEDF8FF,a*.95,a*.73);
        beam(LINE,A,B,w*.25,0xFFFFFF,a,a*.90);
    }
    /** Straight cylinder of light with constant radius. */
    private void cylinder(double[] A,double[] B,double r,int rgb,double a,int n){
        double[] d=unit(sub(B,A)),s=planeSide(d),u=unit(cross3(d,s));
        int c=color(rgb,a);
        for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,h=(i+1)*Math.PI*2/n;
            quad(GlowMesh.LIGHT,FULL,planePoint(A,s,u,g,r),planePoint(B,s,u,g,r),planePoint(B,s,u,h,r),planePoint(A,s,u,h,r),0,1,c,c,c,c);
        }
    }
    /** Shining Lance: thick straight gold-white shaft with a hazy fiery aura and sparkles. */
    private void shiningLance(double[] A,double[] B,double w,double a){
        if(a<.01||w<.01)return;
        cylinder(A,B,w,0xFFE9A0,a*.35,12);
        cylinder(A,B,w*.55,0xFFFFF0,a*.6,10);
        beam(STREAK,A,B,w*3.4,0xFF9A1E,a*.35,a*.35);
        beam(LINE,A,B,w*1.8,0xFFC93C,a*.6,a*.6);
        beam(LINE,A,B,w*.7,0xFFFBE0,a,a);
        dot(A[0],A[1],A[2],w*1.4,w*1.4,0xFFF2B0,a*.7);
        dot(B[0],B[1],B[2],w*1.4,w*1.4,0xFFF2B0,a*.7);
        double[] d=unit(sub(B,A)),s=planeSide(d),u=unit(cross3(d,s));
        for(int i=0;i<many(28);i++){
            double q=(rnd(i,61)+clock*.03)%1,g=rnd(i,62)*6.283+clock*.1,o=w*(1.2+1.8*rnd(i,63));
            double[] P=planePoint(lerp(A,B,q),s,u,g,o);
            double k=.03+.05*rnd(i,64);
            dot(P[0],P[1],P[2],k,k,i%2==0?0xFFE27A:0xFFFFFF,a*Math.sin(Math.PI*q));
        }
    }
    /** Darkness Lance: jagged white shard core inside a flickering purple-magenta dark-fire aura. */
    private void darknessLance(double[] A,double[] B,double w,double a){
        if(a<.01||w<.01)return;
        double[] d=unit(sub(B,A)),s=planeSide(d),u=unit(cross3(d,s));
        double[] v=sub(B,A);double len=Math.sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]);
        int n=Math.max(6,Math.min(28,(int)(len*5))),frame=(int)(clock/2);
        double[] last=A;
        beam(STREAK,A,B,w*3.2,0x5A0F8A,a*.45,a*.45);
        for(int i=1;i<=n;i++){
            double q=i/(double)n,env=Math.sin(Math.PI*q);
            double[] C=lerp(A,B,q);
            double[] P=i==n?B:planePoint(C,s,u,rnd(i,frame+3)*6.283,w*1.1*env*(.4+.6*rnd(i,frame+9)));
            beam(LINE,last,P,w*1.3,0xC02BD8,a*.6,a*.6);
            beam(LINE,last,P,w*.45,0xFFFFFF,a,a);
            if(i%2==0){
                double[] tip=planePoint(C,s,u,rnd(i,frame+17)*6.283,w*(1.8+1.4*rnd(i,frame+21)));
                int c=color(0xFFFFFF,a*.85);
                quad(GlowMesh.LIGHT,FULL,last,P,tip,tip,0,1,c,c,color(0xE6B0FF,a*.3),color(0xE6B0FF,a*.3));
                double[] fl=add(C,u,w*(1.5+2*rnd(i,frame+30)));
                beam(STREAK,C,fl,w*1.2,i%4==0?0xE040C0:0x7A1FC0,a*.55,0);
            }
            last=P;
        }
    }
    /** A lance fired alone travels as its own straight spear. */
    private void lanceFlight(double[] S,double[] T,double q,double a,boolean light){
        double[] D=unit(sub(T,S)),tip=lerp(S,T,safe(q)),tail=add(tip,D,-2.8);
        if(light)shiningLance(tail,tip,.16,calm?.5:1);else darknessLance(tail,tip,.16,calm?.5:1);
    }
    /** Gold dust streaming into a forming lance. */
    private void dust(double[] A,double[] B,double a,int rgb){
        double[] d=unit(sub(B,A)),s=planeSide(d),u=unit(cross3(d,s));
        for(int i=0;i<many(30);i++){
            double k=(clock*.04+rnd(i,71))%1,q=rnd(i,72),g=rnd(i,73)*6.283;
            double[] C=lerp(A,B,q),P=planePoint(C,s,u,g+k*2,1.2*(1-k)),Q=planePoint(C,s,u,g+k*2-.3,1.2*(1-k)+.25);
            beam(STREAK,Q,P,.03,rgb,0,a*Math.sin(Math.PI*k));
        }
    }
    private void prismRing(double x,double y,double z,double r,double w,double a){
        ring(x,y,z,r+w*.7,w*.58,0xF5C6E8,a*.32);
        ring(x,y+.025,z,Math.max(.05,r-w*.5),w*.55,0xB7E8FF,a*.35);
        ring(x,y+.05,z,r,w*.35,0xEEF8FF,a*.84);
        ring(x,y+.08,z,Math.max(.05,r-w*.9),w*.22,0xFFF1CD,a*.26);
    }
    private void arc(double x,double y,double z,double tx,double ty,double tz,double width,double a,int rgb,int core,boolean curve){
        double dx=tx-x,dy=ty-y,dz=tz-z,len=Math.sqrt(dx*dx+dy*dy+dz*dz);if(len<.05)return;
        double sideX=-dz/Math.max(.001,Math.hypot(dx,dz)),sideZ=dx/Math.max(.001,Math.hypot(dx,dz));
        thread(v->{double sweep=curve?Math.sin(Math.PI*v)*Math.min(2.5,len*.28):0;return p(x+dx*v+sideX*sweep,y+dy*v+Math.sin(Math.PI*v)*.32,z+dz*v+sideZ*sweep);},v->a*(.24+.76*Math.sin(Math.PI*v*.8)),32,width,rgb);
        dot(tx,ty,tz,width*3,width*3,core,a*.9);
    }
    private void vortices(double x,double y,double z,double r,double high,double a,int rgb,int dark,int core,boolean inward){
        int n=many(7);
        for(int i=0;i<n;i++){
            final double phase=i*6.283/n,angle=clock*(inward?.14:-.10)+phase,rr=r;
            thread(v->{double d=rr*(inward?1-.90*v:.2+.8*v),g=angle+v*5.9;return p(x+Math.cos(g)*d,y+.12+high*Math.sin(Math.PI*v),z+Math.sin(g)*d);},v->a*Math.sin(Math.PI*v),32,.10+rr*.007,rgb);
        }
        dot(x,y+.5,z,r*.3,r*.3,dark,a*.58);
        dot(x,y+.6,z,r*.08,r*.08,core,a*.77);
    }
    /** Rounded obsidian-black spheres with a restrained glossy highlight, not flat disks. */
    private void blackSphere(double x,double y,double z,double r,double a,int n,int rows){
        if(r<.025||a<.01)return;
        double vx=camX-x,vy=camY-y,vz=camZ-z,vl=Math.max(.001,Math.sqrt(vx*vx+vy*vy+vz*vz));
        vx/=vl;vy=(vy/vl+.45);vz/=vl;double hl=Math.max(.001,Math.sqrt(vx*vx+vy*vy+vz*vz));vx/=hl;vy/=hl;vz/=hl;
        for(int j=0;j<rows;j++)for(int i=0;i<n;i++){
            double f=Math.PI*(j/(double)rows-.5),g=Math.PI*((j+1)/(double)rows-.5),u=i*Math.PI*2/n,v=(i+1)*Math.PI*2/n;
            double[] n0=p(Math.cos(f)*Math.cos(u),Math.sin(f),Math.cos(f)*Math.sin(u)),n1=p(Math.cos(g)*Math.cos(u),Math.sin(g),Math.cos(g)*Math.sin(u)),
                n2=p(Math.cos(g)*Math.cos(v),Math.sin(g),Math.cos(g)*Math.sin(v)),n3=p(Math.cos(f)*Math.cos(v),Math.sin(f),Math.cos(f)*Math.sin(v));
            double[][] normals={n0,n1,n2,n3}; int[] colors=new int[4];double[][] vertices=new double[4][];
            for(int k=0;k<4;k++){var d=normals[k];double h=Math.pow(Math.max(0,d[0]*vx+d[1]*vy+d[2]*vz),36);
                colors[k]=color(mix(0x05050A,0xE7E1DC,h*.85),Math.min(1,a*1.6));vertices[k]=p(x+r*d[0],y+r*d[1],z+r*d[2]);}
            quad(GlowMesh.SOLID,FULL,vertices[0],vertices[1],vertices[2],vertices[3],0,1,colors[0],colors[1],colors[2],colors[3]);
        }
    }
    /** Irregular, opaque, faceted gray-brown stone. Two rings plus pole caps; not a light sprite. */
    private void boulder(double x,double y,double z,double r,double rotation,double alpha){
        double[][][] points=new double[4][8][];
        for(int j=0;j<4;j++)for(int i=0;i<8;i++){
            double f=-Math.PI/2+j*Math.PI/3,g=i*Math.PI/4+rotation;
            double d=r*(.84+.29*rnd(i+j*8,41));
            points[j][i]=p(x+d*Math.cos(f)*Math.cos(g),y+d*Math.sin(f),z+d*Math.cos(f)*Math.sin(g));
        }
        for(int j=0;j<3;j++)for(int i=0;i<8;i++){
            int k=(i+1)%8;
            int c=color(mix(0x423E39,0xA79B84,.22+.58*rnd(i+j*8,68)),alpha);
            quad(GlowMesh.SOLID,FULL,points[j][i],points[j][k],points[j+1][k],points[j+1][i],0,1,c,c,c,c);
        }
    }
    /** Jagged, forked energy with a luminous core. Discharge is not a straight beam.
     * Seed changes on a restrained four-tick rhythm, preventing single-frame flicker. */
    private void lightning(double[] A,double[] B,int salt,double width,double alpha){
        int n=9,frame=(int)(clock/4);double[] last=A;
        double dx=B[0]-A[0],dy=B[1]-A[1],dz=B[2]-A[2],len=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(len<.01||alpha<.01)return;
        for(int i=1;i<=n;i++){
            double q=i/(double)n,d=Math.sin(Math.PI*q)*Math.min(2.8,len*.23);
            double[] next=p(A[0]+dx*q+(rnd(salt+i,11+frame)-.5)*d,
                A[1]+dy*q+(rnd(salt+i,22+frame)-.5)*d,A[2]+dz*q+(rnd(salt+i,33+frame)-.5)*d);
            beam(LINE,last,next,width*5.0,0x711CE8,alpha*.44,alpha*.28);
            beam(LINE,last,next,width*2.6,0xDE73FF,alpha*.82,alpha*.65);
            beam(LINE,last,next,width*1.08,0xFFF9FF,alpha,alpha*.97);
            if(i==3||i==6){
                double side=(i==3?-1:1),b=Math.min(2,len*.30);
                double[] mid=p(next[0]+side*b*.55,next[1]+b*.35,next[2]-b*.29),tip=p(next[0]+side*b,next[1]+b*.06,next[2]+b*.36);
                beam(LINE,next,mid,width*.68,0xE0CAFF,alpha*.7,alpha*.48);
                beam(LINE,mid,tip,width*.42,0xC29CFF,alpha*.48,0);
            }
            last=next;
        }
    }
    private void lightningSigil(double x,double y,double z,double r,double a){
        ring(x,y,z,r,.055,0xF2E7FF,a);ring(x,y+.035,z,r*.91,.11,0x8256FF,a*.85);
        ring(x,y+.05,z,r*.72,.038,0xDCCCFF,a*.82);
        for(int i=0;i<16;i++){
            double g=i*Math.PI/8+clock*.012,dx=Math.cos(g),dz=Math.sin(g),gx=x+dx*r*.82,gz=z+dz*r*.82;
            double[] a0=p(gx-dz*r*.040,y+.055,gz+dx*r*.04),b0=p(gx+dx*r*.075,y+.055,gz+dz*r*.075),c0=p(gx+dz*r*.04,y+.055,gz-dx*r*.04);
            beam(LINE,a0,b0,.035,0xFAEDFF,a,a);beam(LINE,b0,c0,.035,0xFAEDFF,a,a);
            if(i%2==0)beam(LINE,b0,p(gx-dx*r*.06,y+.055,gz-dz*r*.06),.028,0xBDA3FF,a,a);
        }
        for(int i=0;i<8;i++){
            double g=i*Math.PI/4+clock*.012,h=g+Math.PI*.75;
            beam(LINE,p(x+Math.cos(g)*r*.71,y+.04,z+Math.sin(g)*r*.71),p(x+Math.cos(h)*r*.71,y+.04,z+Math.sin(h)*r*.71),.04,0xD8C0FF,a*.85,a*.8);
        }
    }
    /** Original abstract radial grammar: layered, paired violet sigils and physical pillar wall.
     * No copied rune layout or texture; bounded geometry at each quality tier. */
    private void apocalypseSeal(double x,double y,double z,double r,double a,double turn){
        if(pngSeals)return;
        ring(x,y,z,r,.10,0xE878FF,a);
        ring(x,y+.025,z,r*.94,.035,0xFFE6FF,a);
        ring(x,y+.05,z,r*.80,.055,0xA759F8,a*.9);
        ring(x,y+.07,z,r*.58,.035,0xEAC4FF,a*.82);
        for(int i=0;i<24;i++){
            double g=i*Math.PI/12+turn,dx=Math.cos(g),dz=Math.sin(g),gx=x+dx*r*.87,gz=z+dz*r*.87;
            double[] lo=p(gx-dz*r*.028,y+.08,gz+dx*r*.028),tip=p(gx+dx*r*.05,y+.08,gz+dz*r*.05),hi=p(gx+dz*r*.028,y+.08,gz-dx*r*.028);
            beam(LINE,lo,tip,.038,0xF9D7FF,a,a);beam(LINE,tip,hi,.038,0xF9D7FF,a,a);
            if(i%2==0)beam(LINE,tip,p(gx-dx*r*.07,y+.08,gz-dz*r*.07),.03,0xE29EFF,a*.85,a);
        }
        for(int i=0;i<12;i++){double g=i*Math.PI/6+turn,h=g+Math.PI*2/3;
            beam(LINE,p(x+Math.cos(g)*r*.76,y+.09,z+Math.sin(g)*r*.76),p(x+Math.cos(h)*r*.76,y+.09,z+Math.sin(h)*r*.76),.045,0xDC9EFF,a*.85,a*.8);
        }
        for(int i=0;i<6;i++){double g=i*Math.PI/3-turn*.6,h=g+Math.PI*2/3;
            beam(LINE,p(x+Math.cos(g)*r*.56,y+.10,z+Math.sin(g)*r*.56),p(x+Math.cos(h)*r*.56,y+.10,z+Math.sin(h)*r*.56),.06,0xFFE0FF,a*.8,a*.8);
        }
    }
    // V46 dark-family geometry. FULL atlas pixels, alpha-blended solid surfaces:
    // never represent black material with additive dots or a luminous streak.
    private static double[] sub(double[] a,double[] b){return p(a[0]-b[0],a[1]-b[1],a[2]-b[2]);}
    private static double[] add(double[] a,double[] b,double scale){return p(a[0]+b[0]*scale,a[1]+b[1]*scale,a[2]+b[2]*scale);}
    private static double[] cross3(double[] a,double[] b){return p(a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]);}
    private static double[] unit(double[] v){double d=Math.sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]);return d<1e-7?p(0,0,1):p(v[0]/d,v[1]/d,v[2]/d);}
    private void darkTube(double[] a,double[] b,double ra,double rb,int n,int dark,int edge,double alpha){
        if(alpha<.004||ra<=0||rb<0)return;
        double[] axis=unit(sub(b,a)),side=unit(cross3(axis,Math.abs(axis[1])>.92?p(1,0,0):p(0,1,0))),up=unit(cross3(axis,side));
        for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,h=(i+1)*Math.PI*2/n;double[] u=add(p(0,0,0),side,Math.cos(g)),v=add(p(0,0,0),side,Math.cos(h));u=add(u,up,Math.sin(g));v=add(v,up,Math.sin(h));
            int c=color(mix(dark,edge,(i%3==0?.63:.12)),alpha),d=color(mix(dark,edge,(i%3==1?.43:.08)),alpha);
            quad(GlowMesh.SOLID,FULL,add(a,u,ra),add(b,u,rb),add(b,v,rb),add(a,v,ra),0,1,c,c,d,d);
            // Cap both ends; a solid black projectile also reads looking down its direction.
            quad(GlowMesh.SOLID,FULL,a,add(a,v,ra),add(a,u,ra),a,0,1,c,c,c,c);
            if(rb>.00001)quad(GlowMesh.SOLID,FULL,b,add(b,u,rb),add(b,v,rb),b,0,1,d,d,d,d);
        }
    }
    /** Gate plane is shared with the native upward-projectile crossing test. */
    private static double[] planeSide(double[] n){return unit(cross3(Math.abs(n[1])>.98?p(0,0,1):p(0,1,0),n));}
    private static double[] planePoint(double[] center,double[] side,double[] up,double a,double r){return add(add(center,side,Math.cos(a)*r),up,Math.sin(a)*r);}
    /** Set by the live renderer: texture seals replace these procedural rings. */
    boolean pngSeals; Page drawing;
    /** Live body centers of the enemies the chain's beam hit. */
    double[][] chainVictims=new double[0][];
    /** True when this release came off the Dark Arc Seek hold ladder. */
    public boolean ladderRelease;
    /** Live targets of the Multiplex Magic copies, main target first. */
    public double[][] copies=new double[0][];
    /** Sky vortex anchor above the caster, shared with the seal renderer and cameras. */
    public static double[] skyVortex(double ax,double ay,double az,double fx,double fz){return new double[]{ax+fx*2,ay+CrossReverieAttackProfiles.SKY_VORTEX_HEIGHT,az+fz*2};}
    public static double[] staffGem(double ax,double ay,double az,double fx,double fz){return new double[]{ax+fx*.75-fz*.4,ay+1.5,az+fz*.75+fx*.4};}
    private void disc(double[] C,double[] U,double[] V,double r,int rgb,double a,int n){
        int c=color(rgb,a);
        for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,h=(i+1)*Math.PI*2/n;
            quad(GlowMesh.SOLID,FULL,C,planePoint(C,U,V,g,r),planePoint(C,U,V,h,r),C,0,1,c,c,c,c);
        }
    }
    private void storm(double[] C,double[] U,double[] V,double r,double a,int glow,int deepC){
        if(r<.1||a<.01)return;
        disc(C,U,V,r*.55,0x000000,a,Math.max(20,many(48)));
        int n=Math.max(24,many(64));
        for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,h=(i+1)*Math.PI*2/n;
            double w0=1+.12*Math.sin(g*5+clock*.2),w1=1+.12*Math.sin(h*5+clock*.2);
            int in=color(glow,a*.8),out=color(deepC,0);
            quad(GlowMesh.LIGHT,FULL,planePoint(C,U,V,g,r*.52),planePoint(C,U,V,g,r*1.15*w0),planePoint(C,U,V,h,r*1.15*w1),planePoint(C,U,V,h,r*.52),0,1,in,out,out,in);
        }
        for(int i=0;i<many(16);i++){
            final double g0=i*2.399963;
            thread(q->planePoint(C,U,V,g0+q*1.8-clock*.08,r*(1.2-.65*q)),q->a*.8*Math.sin(Math.PI*q),12,r*.035,i%2==0?glow:mix(glow,0xFFFFFF,.35));
        }
    }
    private void skyStorm(double[] C,double r,double a){
        double[] U=p(1,0,0),V=p(0,0,1);
        storm(C,U,V,r,a,0xE030D0,0x5A0A70);
        for(int i=0;i<many(30);i++){
            double k=(clock*.03+rnd(i,41))%1,g=rnd(i,42)*6.283+k*3,d=r*(1.8-1.3*k);
            double[] P=p(C[0]+Math.cos(g)*d,C[1]-r*.8*(1-k)*rnd(i,43),C[2]+Math.sin(g)*d);
            dot(P[0],P[1],P[2],.12,.12,0xFF80F0,a*Math.sin(Math.PI*k));
        }
        for(int i=0;i<many(10);i++){
            double k=(clock*.015+rnd(i,44))%1,g=rnd(i,45)*6.283+k*2,d=r*(1.7-1.1*k);
            dot(C[0]+Math.cos(g)*d,C[1]+.3,C[2]+Math.sin(g)*d,r*.25*(1-k*.6),r*.12,0x6A2A80,a*.35*Math.sin(Math.PI*k));
        }
    }
    private void jaggedArrow(double[] tip,double[] d,double s,double a){
        if(a<.01)return;
        double[] sd=planeSide(d),up=unit(cross3(d,sd));
        double[] tail=add(tip,d,-3.2*s);
        darkTube(tail,add(tip,d,-.8*s),.12*s,.22*s,6,0x000000,0x1A0018,a);
        darkTube(add(tip,d,-.8*s),tip,.3*s,0,6,0x000000,0x1A0018,a);
        int frame=(int)(clock/2);
        for(int i=0;i<8;i++){
            double q=i/8.0,g=i*2.4;
            double[] b0=lerp(tip,tail,.15+q*.7),b1=lerp(tip,tail,.3+q*.7);
            double[] fin=planePoint(add(b1,d,-.6*s),sd,up,g,(.45+.35*rnd(i,frame))*s);
            int c=color(0x000000,a);
            quad(GlowMesh.SOLID,FULL,b0,fin,b1,b1,0,1,c,c,c,c);
            beam(LINE,b0,fin,.05*s,0xFF40E0,a*.9,a*.5);
        }
        beam(STREAK,tip,add(tail,d,-5*s),.7*s,0xE020C8,a*.6,0);
        beam(LINE,tip,add(tail,d,-3*s),.25*s,0xFF70F0,a*.7,0);
    }
    private void comet(double[] head,double[] d,double s,double a){
        if(a<.01)return;
        darkTube(add(head,d,-1.4*s),add(head,d,.3*s),.12*s,.32*s,8,0x000000,0x1A0028,a);
        blackSphere(head[0],head[1],head[2],.32*s,a,12,6);
        dot(head[0],head[1],head[2],1.8*s,1.8*s,0xA040FF,a);
        beam(STREAK,head,add(head,d,-6*s),1.1*s,0x8A30FF,a*.7,0);
        beam(LINE,head,add(head,d,-4*s),.4*s,0xC890FF,a*.8,0);
        double[] sd=planeSide(d),up=unit(cross3(d,sd));
        for(int i=0;i<6;i++){
            double g=i*1.047+clock*.3;
            beam(STREAK,planePoint(head,sd,up,g,.4*s),planePoint(add(head,d,-4*s),sd,up,g+1,.8*s),.2*s,0xB060FF,a*.6,0);
        }
    }
    private void tendril(double[] A,double[] B,double w,double a,int seedI,double bend){
        double[] d=unit(sub(B,A)),sd=planeSide(d),up=unit(cross3(d,sd));
        double[] last=A;int n=8;
        for(int j=1;j<=n;j++){
            double q=j/(double)n,env=Math.sin(Math.PI*q);
            double[] P=planePoint(lerp(A,B,q),sd,up,rnd(seedI,3)*6.283+(rnd(seedI*13+j,4)-.5)*1.2+Math.sin(clock*.1+j)*.2,bend*env*(.6+.4*rnd(seedI*13+j,5)));
            double w0=w*(1-.6*(q-1.0/n)),w1=w*(1-.6*q);
            if(CrossReverieAttackProfiles.abyssChain(drawing)){beam(STREAK,last,P,w0*4.5,0xFF0028,a,a);beam(LINE,last,P,w0*3,0xFF2040,a,a);}
            else beam(LINE,last,P,w0*2.4,0xFF1030,a*.85,a*.85);
            darkTube(last,P,w0,w1,4,0x000000,0x1A0004,a);
            last=P;
        }
    }
    /** The Gravity Abyss payoff shared by the individual cast and the Multiplex cutscene.
     * L is ticks since the comet struck; W is when the red crack opens; E when it all ends. */
    private void abyssPayoff(double L,double W,double E,double[] tgt,double[] D,double[] H,double size){
        double scale=calm?.5:1;
        double[] R=p(-H[2],0,H[0]),up=p(0,1,0);
        double x=tgt[0],y=tgt[1],z=tgt[2];
        double hit=smooth(L/2)*(1-smooth((L-W*.2)/(W*.2)));
        double[] face=add(tgt,H,-victimRadius);
        if(L>=0&&hit>0){
            double[] sd=planeSide(H),u2=up;
            double k=out3(L/6)*size;
            int n=Math.max(16,many(32));
            double[] mouth=add(face,H,-2.2*k);
            int c=color(0x000000,hit);
            for(int i=0;i<n;i++){
                double g=i*Math.PI*2/n,h=(i+1)*Math.PI*2/n;
                quad(GlowMesh.SOLID,FULL,planePoint(face,sd,u2,g,.5),planePoint(mouth,sd,u2,g,2.2*k),planePoint(mouth,sd,u2,h,2.2*k),planePoint(face,sd,u2,h,.5),0,1,c,c,c,c);
                beam(LINE,planePoint(mouth,sd,u2,g,2.2*k),planePoint(mouth,sd,u2,h,2.2*k),.12,0xB060FF,scale*hit,scale*hit);
            }
            disc(face,sd,u2,.5,0x000000,hit,n);
        }
        if(L<W)return;
        double w=L-W,span=E-W,tail=1-smooth((L-(E-14))/14),a=scale*tail;
        double crack=smooth(w/4);
        double[] last=add(face,up,.5);
        for(int j=1;j<=6;j++){
            double[] P=add(add(face,up,.5-j/6.0),R,(rnd(j,7)-.5)*.25);
            beam(LINE,last,P,.1,0xFF1030,a*crack,a*crack);
            beam(LINE,last,P,.03,0xFFB0B0,a*crack,a*crack);
            last=P;
        }
        for(int i=0;i<many(24);i++){
            double k=(clock*.05+rnd(i,11))%1,g=rnd(i,12)*6.283;
            double[] P=add(add(add(face,H,-k*1.5),R,Math.cos(g)*k),up,Math.sin(g)*k);
            dot(P[0],P[1],P[2],.07,.07,0xFF2040,a*crack*(1-k));
        }
        double t0=span*.1,m0=span*.38;
        double ten=out3((w-t0)/(span*.12)),merge=smooth((w-m0)/(span*.18));
        if(ten>0&&merge<1){
            int n=Math.max(6,many(16));
            for(int i=0;i<n;i++){
                double g=i*2.399963,e=(rnd(i,21)-.1)*1.4,len=(5+4*rnd(i,22))*ten*size;
                double[] dir=unit(p(Math.cos(g),e,Math.sin(g)));
                double[] out=add(tgt,dir,len);
                double wr=victimRadius+1.5;
                double[] wrap=p(x+Math.cos(g+2.5)*wr,y+(rnd(i,23)-.2)*3,z+Math.sin(g+2.5)*wr);
                double[] end=lerp(out,wrap,.55*smooth((w-t0-span*.12)/(span*.14)));
                tendril(face,lerp(end,add(tgt,up,6*size),merge*.6),.55*size,tail*(1-merge),i,1.6*size);
            }
        }
        
    }
    /** The round red abyss vortex that closes the Gravity Abyss aftermath. */
    private void abyssVortex(double[] tgt,double[] H,double w,double span,double size,double merge,double tail){
        double[] up=p(0,1,0);
        double r=(2+5*merge)*size*(1-.25*smooth((w-span*.7)/(span*.2)));
        double[] V0=add(tgt,up,(1.5+2*merge)*size);
        storm(V0,planeSide(H),up,r,tail*merge,0xFF1030,0x500008);
        storm(add(V0,up,r*.8),p(1,0,0),p(0,0,1),r*1.2,tail*merge,0xE0102A,0x400006);
        for(int i=0;i<many(8);i++){
            double g=i*.785+clock*.1;
            tendril(tgt,p(tgt[0]+Math.cos(g)*r*.7,V0[1]+r*.8,tgt[2]+Math.sin(g)*r*.7),.3*size,tail*merge,100+i,.8*size);
        }
    }
    private void skyCall(double T,double[] gem,double[] sky,double a,double SR){
        double scale=calm?.5:1;
        double beamA=smooth(T/2)*(1-smooth((T-12)/6));
        if(beamA>0){
            double[] top=lerp(gem,sky,safe(T/5));
            beam(STREAK,gem,top,.7,0xFF1030,scale*beamA*.6,scale*beamA*.6);
            beam(LINE,gem,top,.25,0xFF4050,scale*beamA,scale*beamA);
            beam(LINE,gem,top,.08,0xFFD0D0,scale*beamA,scale*beamA);
        }
        if(T>=5){
            ring(sky[0],sky[1],sky[2],SR*1.3*out3((T-5)/5),.35,0xFF30E0,scale*a*(1-smooth((T-14)/8)));
            double open=smooth((T-8)/10);
            if(open>0)skyStorm(sky,SR*open,a);
        }
    }
    private void groundTouch(double T,double ax,double ay,double az,double[] gem){
        double touch=smooth(T/2)*(1-smooth((T-8)/6))*(calm?.5:1);
        if(touch<=0)return;
        dot(gem[0],ay+.2,gem[2],.6,.35,0xC060FF,touch);
        ring(ax,ay+.08,az,2.1*out3(T/8),.08,0xB050FF,touch);
    }
    private void rearGlow(double ax,double ay,double az,double[] H,double k,double r){
        if(k<=0)return;
        double[] R=p(-H[2],0,H[0]),S=add(p(ax,ay+r,az),H,-3);
        double a=(calm?.5:1)*k;
        dot(S[0],S[1],S[2],r*1.1,r*1.1,0x8A30FF,a*.25);
        for(int i=0;i<many(20);i++){double g=i*2.4+clock*.05,d=r*(.85+rnd(i,1)*.3);dot(S[0]+R[0]*Math.cos(g)*d,S[1]+Math.sin(g)*d,S[2]+R[2]*Math.cos(g)*d,.15,.15,0xC080FF,a*.7);}
    }
    /** Pure black sphere with a glowing rim that always faces the viewer. */
    private void voidOrb(double[] C,double r,int rim,double a){
        if(r<.03||a<.01)return;
        double[] U=p(rx,ry,rz),V=p(ux,uy,uz);
        int n=Math.max(24,many(56));
        disc(C,U,V,r,0x000000,a,n);
        double glow=(calm?.5:1)*a;
        for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,h=(i+1)*Math.PI*2/n;
            int in=color(rim,glow*.9),out=color(rim,0);
            quad(GlowMesh.LIGHT,FULL,planePoint(C,U,V,g,r*.97),planePoint(C,U,V,g,r*1.45),planePoint(C,U,V,h,r*1.45),planePoint(C,U,V,h,r*.97),0,1,in,out,out,in);
        }
        hoop(C,U,V,r,r*.07,mix(rim,0xFFFFFF,.35),glow);
    }
    /** Upright ring of light in a vertical plane. */
    private void hoop(double[] C,double[] U,double[] V,double r,double w,int rgb,double a){
        if(r<.05||a<.01)return;
        int n=Math.max(24,many(64));
        for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,h=(i+1)*Math.PI*2/n;
            beam(LINE,planePoint(C,U,V,g,r),planePoint(C,U,V,h,r),w,rgb,a,a);
        }
    }
    /** Demonic overhead gate: a black disc facing down, ringed with fangs and crimson runes. */
    private void chainGate(double[] G,double[] H,double open,double a,double feed){
        if(a<.01||open<.02)return;
        double[] U=p(1,0,0),V=p(0,0,1),up=p(0,1,0);
        double r=CrossReverieAttackProfiles.BOW_GATE_RADIUS*1.25*open,glow=(calm?.5:1)*a;
        disc(G,U,V,r*.95,0x000000,a,Math.max(20,many(48)));
        int n=Math.max(24,many(64));
        for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,h=(i+1)*Math.PI*2/n;
            double w0=1+.14*Math.sin(g*7+clock*.25),w1=1+.14*Math.sin(h*7+clock*.25);
            int in=color(0xFF1040,glow*.85),out=color(0x400010,0);
            quad(GlowMesh.LIGHT,FULL,planePoint(G,U,V,g,r*.9),planePoint(G,U,V,g,r*1.4*w0),planePoint(G,U,V,h,r*1.4*w1),planePoint(G,U,V,h,r*.9),0,1,in,out,out,in);
        }
        double[] low=add(G,up,-.06);
        hoop(low,U,V,r,.2,0xFF2040,glow);
        hoop(low,U,V,r*1.15,.07,0xC040FF,glow*.9);
        hoop(low,U,V,r*.55,.06,0xE02060,glow*.8);
        // Fangs hanging from the rim.
        for(int i=0;i<16;i++){
            double g=i*Math.PI/8+clock*.02,len=(.5+.5*rnd(i,71))*open*(i%2==0?1.3:.8);
            double[] A=planePoint(G,U,V,g-.12,r),B=planePoint(G,U,V,g+.12,r),T=add(planePoint(G,U,V,g,r*.82),up,-len);
            int c=color(0x000000,a);
            quad(GlowMesh.SOLID,FULL,A,B,T,T,0,1,c,c,c,c);
            beam(LINE,A,T,.05,0xFF3050,glow*.8,glow*.4);
        }
        // Horns rising off the rim.
        for(int i=0;i<6;i++){
            double g=i*Math.PI/3-clock*.015;
            double[] A=planePoint(G,U,V,g,r),M=add(planePoint(G,U,V,g,r*1.35),up,.5*open),T=add(planePoint(G,U,V,g+.15,r*1.45),up,1.3*open);
            darkTube(A,M,.22*open,.14*open,4,0x000000,0x300010,a);
            darkTube(M,T,.14*open,0,4,0x000000,0x300010,a);
            beam(LINE,A,M,.08,0xFF2040,glow*.7,glow*.7);beam(LINE,M,T,.06,0xFF2040,glow*.7,0);
        }
        // Rune star on the underside.
        for(int i=0;i<5;i++){
            double g=i*2*Math.PI/5+clock*.03,h=g+4*Math.PI/5;
            beam(LINE,planePoint(low,U,V,g,r*.9),planePoint(low,U,V,h,r*.9),.06,0xFF4060,glow*.8,glow*.8);
        }
        for(int i=0;i<many(12);i++){
            final double g0=i*2.399963;
            thread(q->planePoint(low,U,V,g0+q*1.8-clock*.1,r*(1.2-.95*q)),q->glow*.7*Math.sin(Math.PI*q),10,r*.025,i%2==0?0xFF2040:0xC040FF);
        }
        if(feed>0){
            hoop(add(G,up,-.15),U,V,r*(.2+.9*(1-feed)),.25,0xFF70F0,glow*feed);
            double[] E=add(G,H,r*.9);dot(E[0],E[1],E[2],r*.7,r*.7,0xA040FF,glow*feed*.5);
        }
    }
    /** Black Well: a flat disc that opens into deep space, rimmed by a broken, cracked ring. */
    private void blackWell(double[] W,double[] H,double r,double a,double charge){
        if(a<.01||r<.05)return;
        double glow=(calm?.5:1)*a;
        double[] U=p(-H[2],0,H[0]),V=p(0,1,0);
        double[] cam=p(camX,camY,camZ),toCam=sub(cam,W);
        double facing=toCam[0]*H[0]+toCam[2]*H[2];
        double[] N=facing>=0?H:p(-H[0],0,-H[2]);
        double dist=Math.max(.5,Math.abs(facing));
        int n=Math.max(32,many(64));
        disc(W,U,V,r,0x000000,a,n);
        double[] face=add(W,N,.03);
        // Parallax: each layer sits deeper behind the disc and is projected back onto it.
        double cu=toCam[0]*U[0]+toCam[2]*U[2],cv=toCam[1];
        for(int layer=0;layer<4;layer++){
            double depth=r*(.6+layer*1.3),k=dist/(dist+depth);
            int stars=Math.max(30,many(60));
            for(int i=0;i<stars;i++){
                int id=layer*100+i;
                double g=rnd(id,201)*6.283+clock*(.004+.003*layer),d=r*1.6*Math.sqrt(rnd(id,202));
                double su=Math.cos(g)*d,sv=Math.sin(g)*d;
                double pu=cu+(su-cu)*k,pv=cv+(sv-cv)*k;
                if(pu*pu+pv*pv>r*r*.86)continue;
                double[] P=add(add(face,U,pu),V,pv);
                double tw=.6+.4*Math.sin(clock*.2+id),sz=(.07+.08*rnd(id,203))*(1-.12*layer)*Math.max(.8,r/2);
                dot(P[0],P[1],P[2],sz,sz,i%4==0?0xFF80C0:i%4==1?0xC0A0FF:0xE8E0FF,glow*tw*(1-.15*layer));
            }
            // Receding void rings give the hole its depth.
            double rr=r*(.85-.18*layer)*k,ou=cu*(1-k),ov=cv*(1-k);
            int m=Math.max(20,many(40));
            for(int i=0;i<m;i++){
                double g0=i*Math.PI*2/m,g1=(i+1)*Math.PI*2/m;
                double x0=ou+Math.cos(g0)*rr,y0=ov+Math.sin(g0)*rr,x1=ou+Math.cos(g1)*rr,y1=ov+Math.sin(g1)*rr;
                if(x0*x0+y0*y0>r*r*.9||x1*x1+y1*y1>r*r*.9)continue;
                double al=glow*(.7-.12*layer);
                beam(LINE,add(add(face,U,x0),V,y0),add(add(face,U,x1),V,y1),r*.035,layer%2==0?0x9A40FF:0xFF3070,al,al);
            }
        }
        // Nebula haze deep inside.
        for(int i=0;i<6;i++){
            double depth=r*3,k=dist/(dist+depth),g=i*1.047+clock*.01;
            double pu=cu+(Math.cos(g)*r*.5-cu)*k,pv=cv+(Math.sin(g)*r*.5-cv)*k;
            if(pu*pu+pv*pv>r*r*.4)continue;
            double[] P=add(add(face,U,pu),V,pv);
            dot(P[0],P[1],P[2],r*.35,r*.35,i%2==0?0x7020E0:0xC02060,glow*.4);
        }
        // Cracked, jagged rim.
        int segs=28;
        for(int i=0;i<segs;i++){
            if(rnd(i,301)<.18)continue;
            double g0=i*Math.PI*2/segs,g1=(i+.8)*Math.PI*2/segs,gm=(g0+g1)/2;
            double r0=r*(1+.06*(rnd(i,302)-.3)),r1=r*(1.04+.1*rnd(i,303)),rm=r*(1.1+.12*rnd(i,304));
            double[] A=planePoint(face,U,V,g0,r0),B=planePoint(face,U,V,gm,rm),C2=planePoint(face,U,V,g1,r1);
            int col=i%2==0?0xFF2050:0xB040FF;
            double fl=glow*(.75+.25*Math.sin(clock*.3+i));
            beam(STREAK,A,B,r*.2,col,fl,fl);beam(STREAK,B,C2,r*.2,col,fl,fl);
            beam(LINE,A,B,r*.08,col,fl,fl);beam(LINE,B,C2,r*.08,col,fl,fl);
            beam(FULL,A,B,r*.012,0xFF70B0,fl,fl);beam(FULL,B,C2,r*.012,0xFF70B0,fl,fl);
            // Broken shard of void on the rim.
            int c=color(0x000000,a);
            quad(GlowMesh.SOLID,FULL,planePoint(W,U,V,g0,r*.95),A,B,planePoint(W,U,V,gm,r*.95),0,1,c,c,c,c);
        }
        // Crack lines spreading outward.
        int cracks=14;
        for(int i=0;i<cracks;i++){
            double g=i*2*Math.PI/cracks+rnd(i,401)*.3,len=r*(.5+.9*rnd(i,402));
            double[] last=planePoint(face,U,V,g,r);
            int col=i%2==0?0xFF3060:0xC050FF;
            for(int j=1;j<=5;j++){
                double q=j/5.0;
                g+=(rnd(i*10+j,403)-.5)*.18;
                double[] P=planePoint(face,U,V,g,r+len*q);
                double w=r*.06*(1-.7*q),al=glow*(1-.5*q);
                beam(LINE,last,P,w*2,col,al*.6,al*.6);
                beam(FULL,last,P,w*.35,0xFF60A0,al,al);
                if(j==2||j==3){
                    double[] Br=planePoint(face,U,V,g+(j==2?.15:-.15),r+len*(q+.2));
                    beam(LINE,P,Br,w*1.4,col,al*.6,0);
                }
                last=P;
            }
        }
        // Motes pulled into the hole.
        for(int i=0;i<many(28);i++){
            double k=(clock*.04+rnd(i,61))%1,g=rnd(i,62)*6.283+k*2,d=r*(2.6-1.6*k);
            double[] P=add(planePoint(W,U,V,g,d),N,r*1.5*(1-k)*rnd(i,63));
            dot(P[0],P[1],P[2],.09,.09,i%2==0?0xFF70B0:0xC890FF,glow*Math.sin(Math.PI*k));
        }
        if(charge>0)hoop(face,U,V,r*(1.6-.55*charge),r*(.04+.08*charge),0xF0C0FF,glow*charge);
    }
    /** One of the four demonic sigils of the dark ladder. */
    private void demonSigil(int charge,double[] C,double[] U,double[] V,double r,double a){
        if(a<.01||r<.05)return;
        int col=switch(charge){case 1->0xFF3050;case 2->0xE040E0;case 3->0xA040FF;default->0xFF1030;};
        double turn=clock*(charge%2==0?-.04:.04);
        sigHoop(C,U,V,r,r*.035,col,a);
        sigHoop(C,U,V,r*.88,r*.018,mix(col,0xFFFFFF,.3),a*.8);
        switch(charge){
            case 1->{ // horned eye
                for(int i=0;i<3;i++){double g=turn+i*2.094;sigLine(planePoint(C,U,V,g,r*.85),planePoint(C,U,V,g+2.094,r*.85),r*.025,col,a,a);}
                for(int i=0;i<8;i++){double g=turn+i*.785;sigLine(planePoint(C,U,V,g,r),planePoint(C,U,V,g+.12,r*1.18),r*.03,col,a,0);}
            }
            case 2->{ // inverted pentagram
                for(int i=0;i<5;i++){double g=turn+i*1.2566;sigLine(planePoint(C,U,V,g,r*.86),planePoint(C,U,V,g+2.5133,r*.86),r*.025,col,a,a);}
                for(int i=0;i<5;i++){double g=turn+i*1.2566;sigHoop(planePoint(C,U,V,g,r*.86),U,V,r*.07,r*.015,col,a);}
            }
            case 3->{ // broken well ring with inward spikes
                for(int i=0;i<12;i++){double g=turn+i*.5236;sigLine(planePoint(C,U,V,g,r*.88),planePoint(C,U,V,g+.2,r*(i%2==0?.45:.65)),r*.025,col,a,a*.3);}
                sigHoop(C,U,V,r*.4,r*.03,col,a);
            }
            default->{ // hexagram crown with fangs
                for(int t2=0;t2<2;t2++)for(int i=0;i<3;i++){double g=turn+t2*1.047+i*2.094;sigLine(planePoint(C,U,V,g,r*.86),planePoint(C,U,V,g+2.094,r*.86),r*.022,col,a,a);}
                for(int i=0;i<16;i++){double g=-turn+i*.3927;sigLine(planePoint(C,U,V,g,r),planePoint(C,U,V,g,r*(i%2==0?1.2:1.1)),r*.025,col,a,0);}
                sigHoop(C,U,V,r*.5,r*.02,0xFF6080,a);
            }
        }
    }
    private void sigHoop(double[] C,double[] U,double[] V,double r,double w,int rgb,double a){hoop(C,U,V,r,Math.max(.06,w*2.4),rgb,a);}
    private void sigLine(double[] A,double[] B,double w,int rgb,double a0,double a1){beam(LINE,A,B,Math.max(.05,w*2.6),rgb,a0,a1);beam(FULL,A,B,Math.max(.012,w*.4),mix(rgb,0xFFFFFF,.2),a0*.7,a1*.7);}
    /** Stacked sigils in front of the caster: each later charge is a larger ring set further out. */
    private void sigilStack(int first,int last,double[] feet,double[] F,double a,double[] grow,double fire){
        double[] U=p(-F[2],0,F[0]),V=p(0,1,0);
        double[] base=add(p(feet[0],feet[1]+2.1,feet[2]),F,1.8);
        for(int c=first;c<=last;c++){
            double k=grow==null?1:grow[c-1];
            if(k<=0)continue;
            int slot=c-first;
            double r=(.6+.45*(c-1))*(.35+.65*k)*(1+.3*fire);
            double[] C=add(base,F,.8*slot+1.2*fire);
            demonSigil(c,C,U,V,r,a*k);
            if(fire>0){
                double[] tip=add(C,F,3+5*fire);
                beam(STREAK,C,tip,r*.5,c==4?0xFF1030:0xC040FF,a*.6,0);
            }
        }
    }
    /** Straight, level black beam with a bright purple rim leaving the center of the Black Well's back. */
    private void chainBlast(double L,double[] W,double[] tgt,double[] H,double a){
        if(a<.01)return;
        double glow=(calm?.5:1)*a;
        double[] back=add(W,H,.15),end=add(p(tgt[0],W[1],tgt[2]),H,16);
        double reach=out3((L+1)/3),r=1.1*(.4+.6*a);
        double[] tip=lerp(back,end,reach);
        double[] mid=lerp(back,tip,.5),view=unit(sub(mid,p(camX,camY,camZ))),side=unit(cross3(H,view));
        double[] sd=planeSide(H),up=p(0,1,0);
        int segs=10;
        for(int i=0;i<segs;i++){
            double u0=i/(double)segs,u1=(i+1)/(double)segs;
            double t0=1-smooth((u0-.6)/.4),t1=1-smooth((u1-.6)/.4);
            double[] A=lerp(back,tip,u0),B=lerp(back,tip,u1);
            double r0=r*(.25+.75*t0),r1=r*(.25+.75*t1);
            int c0=color(0x000000,a*t0),c1=color(0x000000,a*t1);
            for(int k=0;k<16;k++){
                double g=k*Math.PI/8,h=(k+1)*Math.PI/8;
                quad(GlowMesh.SOLID,FULL,planePoint(A,sd,up,g,r0),planePoint(B,sd,up,g,r1),planePoint(B,sd,up,h,r1),planePoint(A,sd,up,h,r0),0,1,c0,c1,c1,c0);
            }

            for(int k=0;k<6;k++){
                double g=k*Math.PI/3+clock*.2;
                beam(LINE,planePoint(A,sd,up,g,r0*1.05),planePoint(B,sd,up,g,r1*1.05),.07,0xB060FF,glow*.7*t0,glow*.7*t1);
            }
        }
        double[] knee=lerp(back,tip,.6);
        for(int s=-1;s<=1;s+=2){
            double[] P=add(add(back,side,s*r*1.15),view,-r*.6),Q=add(add(knee,side,s*r*1.15),view,-r*.6),E=add(add(tip,side,s*r*.3),view,-r*.6);
            for(int pass=0;pass<2;pass++){
                double[] X0=pass==0?P:Q,X1=pass==0?Q:E;double e1=pass==0?glow:0;
                beam(STREAK,X0,X1,1.8,0x8A20FF,glow,e1);
                beam(LINE,X0,X1,.6,0xB050FF,glow,e1);
                beam(FULL,X0,X1,.13,0xC070FF,glow,e1);
            }
        }
        for(int i=0;i<3;i++){
            double k=((L*.1)+i/3.0)%1;
            hoop(lerp(back,tip,k*.7),sd,up,r*(1.3+1.0*k),.12,0xC080FF,glow*(1-k)*.8);
        }
        double hit=smooth((L-1)/2);
        dot(tgt[0],W[1],tgt[2],3+2*hit,3+2*hit,0xB060FF,glow*hit*.5);
    }
    private void abyssCombo(double T,double ax,double ay,double az,double x,double y,double z){
        double scale=calm?.5:1;
        double[] H=Math.hypot(x-ax,z-az)<1e-4?p(0,0,1):unit(p(x-ax,0,z-az)),tgt=p(x,y,z);
        double[] G=CrossReverieAttackProfiles.chainGate(ax,ay,az,x,z),W=CrossReverieAttackProfiles.chainWell(ax,ay,az,x,y,z);
        W[1]+=CrossReverieAttackProfiles.CHAIN_WELL_LIFT;
        int AR=CrossReverieAttackProfiles.ABYSS_ARROW,CU=CrossReverieAttackProfiles.ABYSS_REAR,FI=CrossReverieAttackProfiles.COMBO_ARROW_START,
            WE=CrossReverieAttackProfiles.ABYSS_COMET,BM=CrossReverieAttackProfiles.MULTIPLEX_BEAM,PA=CrossReverieAttackProfiles.CHAIN_PAUSE;
        int END=CrossReverieAttackProfiles.MULTIPLEX_END+CrossReverieAttackProfiles.ABYSS_AFTERMATH;
        double gateA=1-smooth((T-FI-6)/10);
        if(gateA>0)chainGate(G,H,out3((T+1)/12),gateA,T>=CU?1-smooth((T-CU)/10):0);
        double[] hand=add(p(ax,ay+2.3,az),p(-H[2],0,H[0]),.35);
        if(T>=AR-6&&T<AR){double k=smooth((T-AR+6)/6);dot(hand[0],hand[1],hand[2],.2+.5*k,.2+.5*k,0xE030D0,scale*k);}
        if(T>=AR&&T<CU){
            double u=safe((T-AR)/(CU-AR));
            double[] to=p(hand[0],G[1]+.2,hand[2]);
            jaggedArrow(lerp(hand,to,u),p(0,1,0),.7,1);
        }
        if(T>=CU&&T<WE){
            double grow=out3((T-CU)/(FI-CU)),u=safe((T-FI)/(WE-FI));
            double[] from=add(G,H,CrossReverieAttackProfiles.CHAIN_LAUNCH),C=lerp(from,W,u*u*.5+u*.5);
            if(T>=FI){
                double[] d=unit(sub(W,from));
                double[] tail=add(C,d,-Math.min(6,Math.hypot(C[0]-from[0],C[2]-from[2])));
                beam(STREAK,add(C,d,-1.2),tail,1.8,0x8A30FF,scale*.6,0);
                beam(LINE,add(C,d,-1.2),tail,.5,0xC890FF,scale*.7,0);
            }
            voidOrb(C,.9*grow,0xA040FF,1);
        }
        if(T>=WE&&T<PA){
            double open=out3((T-WE)/14),fade=T<BM?1:1-smooth((T-BM-8)/(PA-BM-8));
            if(T>=BM)chainBlast(T-BM,W,tgt,H,fade);
            double core=T<BM?.8+1.4*open:2.2*(1-.2*out3((T-BM)/4));
            blackWell(W,H,core,fade,T<BM?smooth((T-BM+12)/12):0);
        }
        if(T>=CrossReverieAttackProfiles.CHAIN_EFFECT){
            double[][] victims=chainVictims.length>0?chainVictims:new double[][]{tgt};
            double[] sum=p(0,0,0);
            for(double[] v:victims)sum=add(sum,v,1.0/victims.length);
            double tw=T-CrossReverieAttackProfiles.CHAIN_EFFECT,tspan=END-CrossReverieAttackProfiles.CHAIN_EFFECT;
            double grow=out3((tw+1)/8),fadeT=1-smooth((T-(END-14))/14),gather=smooth((tw-tspan*.38)/(tspan*.18));
            int each=Math.max(3,Math.min(8,18/victims.length));
            double[] hub=add(sum,p(0,1,0),2+3*gather);
            for(int k=0;k<victims.length;k++){
                double[] v=victims[k];
                dot(v[0],v[1],v[2],1.6*grow,2*grow,0xFF1030,scale*fadeT*.45);
                for(int i=0;i<each;i++){
                    double g=i*2*Math.PI/each+k*.7+clock*.02,len=(2.6+1.6*rnd(i,k+80))*grow;
                    double[] out=p(v[0]+Math.cos(g)*len,v[1]+(.2+2.4*rnd(i,k+90))*grow,v[2]+Math.sin(g)*len);
                    tendril(v,lerp(out,hub,gather*.6),.32,fadeT,200+k*11+i,.8);
                }
            }
            double w=T-CrossReverieAttackProfiles.CHAIN_EFFECT,span=END-CrossReverieAttackProfiles.CHAIN_EFFECT;
            double merge=smooth((w-span*.38)/(span*.18)),tail=1-smooth((T-(END-14))/14);
            if(merge>0)abyssVortex(sum,H,w,span,CrossReverieAttackProfiles.ABYSS_VORTEX_SCALE,merge,tail);
        }
    }
    /** Multiplex sigil: a ring of mirrored diamonds around a split core. */
    private void multiplexSigil(double[] C,double[] U,double[] V,double r,double a,double mirror){
        if(a<.01||r<.05)return;
        double turn=clock*.05*mirror;
        int col=0xC050FF,hot=0xFF40C0;
        hoop(C,U,V,r,Math.max(.06,r*.05),col,a);
        hoop(C,U,V,r*.82,Math.max(.04,r*.025),hot,a*.8);
        for(int i=0;i<5;i++){
            double g=turn+i*1.2566*mirror;
            double[] o=planePoint(C,U,V,g,r*.62);
            double[] A=planePoint(C,U,V,g,r*.95),B=planePoint(C,U,V,g+.22,r*.62),D=planePoint(C,U,V,g,r*.3),E=planePoint(C,U,V,g-.22,r*.62);
            double w=Math.max(.04,r*.035);
            beam(LINE,A,B,w,hot,a,a);beam(LINE,B,D,w,hot,a,a);beam(LINE,D,E,w,hot,a,a);beam(LINE,E,A,w,hot,a,a);
            dot(o[0],o[1],o[2],r*.08,r*.08,0xF0C0FF,a);
        }
        hoop(C,U,V,r*.25,Math.max(.04,r*.03),col,a);
    }
    /** Lighter Black Well for each Multiplex copy. */
    private void copyWell(double[] W,double[] H,double r,double a,double charge){
        if(a<.01||r<.05)return;
        double glow=(calm?.5:1)*a;
        double[] U=p(-H[2],0,H[0]),V=p(0,1,0),toCam=sub(p(camX,camY,camZ),W);
        double facing=toCam[0]*H[0]+toCam[2]*H[2],dist=Math.max(.5,Math.abs(facing));
        double[] face=add(W,H,facing>=0?.03:-.03);
        disc(W,U,V,r,0x000000,a,24);
        double cu=toCam[0]*U[0]+toCam[2]*U[2],cv=toCam[1];
        for(int layer=0;layer<3;layer++){
            double k=dist/(dist+r*(.8+layer*1.5));
            for(int i=0;i<14;i++){
                int id=layer*50+i;double g=rnd(id,201)*6.283+clock*.006,d=r*1.4*Math.sqrt(rnd(id,202));
                double pu=cu+(Math.cos(g)*d-cu)*k,pv=cv+(Math.sin(g)*d-cv)*k;
                if(pu*pu+pv*pv>r*r*.8)continue;
                double[] P=add(add(face,U,pu),V,pv);
                dot(P[0],P[1],P[2],.1,.1,i%3==0?0xFF80C0:0xD0C0FF,glow*(1-.2*layer));
            }
        }
        for(int i=0;i<16;i++){
            if(rnd(i,301)<.2)continue;
            double g=i*Math.PI/8;
            double[] A=planePoint(face,U,V,g,r),B=planePoint(face,U,V,g+.17,r*(1.12+.1*rnd(i,304))),E=planePoint(face,U,V,g+.34,r*1.03);
            int col=i%2==0?0xFF2050:0xB040FF;
            beam(LINE,A,B,r*.1,col,glow,glow);beam(LINE,B,E,r*.1,col,glow,glow);
            if(i%2==0){double[] M=planePoint(face,U,V,g+.1,r*1.5),T=planePoint(face,U,V,g-.05,r*(1.8+.4*rnd(i,402)));
                beam(LINE,A,M,r*.08,col,glow,glow*.7);beam(LINE,M,T,r*.05,col,glow*.7,0);}
        }
        if(charge>0)hoop(face,U,V,r*(1.5-.45*charge),r*.08,0xF0C0FF,glow*charge);
    }
    private void copyBeam(double[] W,double[] tgt,double[] H,double L,double a){
        double glow=(calm?.5:1)*a;
        double[] back=add(W,H,.1),end=add(p(tgt[0],W[1],tgt[2]),H,4),tip=lerp(back,end,out3((L+1)/3));
        double r=.45*(.4+.6*a);
        double[] sd=planeSide(H),up=p(0,1,0);
        int c=color(0x000000,a);
        for(int k=0;k<10;k++){
            double g=k*Math.PI/5,h=(k+1)*Math.PI/5;
            quad(GlowMesh.SOLID,FULL,planePoint(back,sd,up,g,r),planePoint(tip,sd,up,g,r*.6),planePoint(tip,sd,up,h,r*.6),planePoint(back,sd,up,h,r),0,1,c,c,c,c);
        }
        double[] view=unit(sub(lerp(back,tip,.5),p(camX,camY,camZ))),side=unit(cross3(H,view));
        for(int s=-1;s<=1;s+=2){
            double[] P=add(add(back,side,s*r*1.2),view,-r*.5),Q=add(add(tip,side,s*r*.8),view,-r*.5);
            beam(STREAK,P,Q,.9,0xC030FF,glow,glow*.6);
            beam(LINE,P,Q,.25,0xFF60D0,glow,glow*.6);
        }
        dot(tgt[0],tgt[1],tgt[2],1.8,1.8,0xD060FF,glow*.6);
    }
    private void multiplexSplit(double T,double ax,double ay,double az,double x,double y,double z){
        double scale=calm?.5:1;
        double[] H=Math.hypot(x-ax,z-az)<1e-4?p(0,0,1):unit(p(x-ax,0,z-az)),U=p(-H[2],0,H[0]),V=p(0,1,0);
        double[] core=CrossReverieAttackProfiles.multiplexCore(ax,ay,az,x,z);
        int SP=CrossReverieAttackProfiles.MULTIPLEX_SPLIT,FA=CrossReverieAttackProfiles.MULTIPLEX_FAN,AR=CrossReverieAttackProfiles.MULTIPLEX_ARRIVE,
            BM=CrossReverieAttackProfiles.MULTIPLEX_BEAM,PA=CrossReverieAttackProfiles.CHAIN_PAUSE,EF=CrossReverieAttackProfiles.CHAIN_EFFECT;
        int END=CrossReverieAttackProfiles.MULTIPLEX_END+CrossReverieAttackProfiles.ABYSS_AFTERMATH;
        double[][] targets=copies.length>0?copies:new double[][]{p(x,y,z)};
        int n=targets.length;
        double form=out3((T+1)/14),coreA=1-smooth((T-SP-4)/10);
        if(coreA>0){
            multiplexSigil(core,U,V,2.6*form,scale*coreA,1);
            multiplexSigil(add(core,H,-.6),U,V,1.8*form,scale*coreA*.6,-1);
            if(T<SP){
                double g=out3(T/SP);
                voidOrb(add(core,H,.3),.3+.7*g,0xC050FF,1);
                for(int i=0;i<many(16);i++){double k=(T*.06+rnd(i,5))%1;double[] P=planePoint(core,U,V,i*2.4,2.6*(1-k));dot(P[0],P[1],P[2],.1,.1,0xFF70E0,scale);}
            }
        }
        if(T>=SP&&T<SP+12){
            double k=(T-SP)/12;
            dot(core[0],core[1],core[2],2+4*k,2+4*k,0xF0B0FF,scale*(1-k));
            hoop(core,U,V,1+5*out3(k),.25,0xFF60E0,scale*(1-k));
        }
        if(T>=SP&&T<PA){
            double q0=quality;
            quality=Math.max(.2,q0/Math.max(1,n*.6));
            for(int i=0;i<n;i++){
                double[] tgt=targets[i];
                double[] D=Math.hypot(tgt[0]-core[0],tgt[2]-core[2])<1e-3?H:unit(p(tgt[0]-core[0],0,tgt[2]-core[2]));
                double gap=Math.min(CrossReverieAttackProfiles.MULTIPLEX_WELL_GAP,Math.hypot(tgt[0]-core[0],tgt[2]-core[2])*.5);
                double spread=n==1?0:(i/(double)(n-1)-.5)*2;
                double[] W=add(add(p(tgt[0],tgt[1]+.8+(i%2)*.9,tgt[2]),D,-gap),U,spread*1.2);
                D=Math.hypot(tgt[0]-W[0],tgt[2]-W[2])<1e-3?D:unit(p(tgt[0]-W[0],0,tgt[2]-W[2]));
                double[] fan=add(add(add(core,U,spread*Math.min(7,1.6*n)),V,1.2+1.5*(1-Math.abs(spread))),H,1.5);
                double[] SU=p(-D[2],0,D[0]);
                double mirror=i%2==0?1:-1;
                if(T<AR){
                    double u=out3((T-SP)/(FA-SP)),v=safe((T-FA)/(AR-FA));
                    double[] P=T<FA?lerp(core,fan,u):lerp(fan,W,v*v*(3-2*v));
                    double link=1-smooth((T-FA)/(AR-FA));
                    beam(STREAK,core,P,.7,0xC040FF,scale*link*.8,scale*link);
                    beam(LINE,core,P,.15,0xFF80E0,scale*link,scale*link);
                    multiplexSigil(add(P,D,-.2),SU,V,1.1*u,scale,mirror);
                    voidOrb(P,.5,0xD050FF,1);
                }else{
                    double open=out3((T-AR)/10),fade=T<BM?1:1-smooth((T-BM-8)/(PA-BM-8));
                    if(T>=BM)copyBeam(W,tgt,D,T-BM,fade);
                    double sig=1-smooth((T-AR-6)/10);
                    if(sig>0)multiplexSigil(add(W,D,-.3),SU,V,1.1+1.2*open,scale*sig,mirror);
                    copyWell(W,D,(i==0?1.6:1.3)*open,fade,T<BM?smooth((T-BM+12)/12):0);
                }
            }
            quality=q0;
        }
        if(T>=EF){
            double[][] victims=chainVictims.length>0?chainVictims:targets;
            double tw=T-EF,grow=out3((tw+1)/8),fadeT=1-smooth((T-(END-14))/14);
            int each=Math.max(2,Math.min(6,12/victims.length));
            for(int k=0;k<victims.length;k++){
                double[] v=victims[k];
                dot(v[0],v[1],v[2],1.3*grow,1.7*grow,0xFF1030,scale*fadeT*.45);
                for(int i=0;i<each;i++){
                    double g=i*2*Math.PI/each+k*.7+clock*.02,len=(2+1.2*rnd(i,k+80))*grow;
                    double[] out=p(v[0]+Math.cos(g)*len,v[1]+(.2+2*rnd(i,k+90))*grow,v[2]+Math.sin(g)*len);
                    tendril(v,out,.26,fadeT,300+k*11+i,.7);
                }
            }
        }
    }
    private void darkFamilyScene(Page page,int phase,double age,int ticks,double radius,double ax,double ay,double az,double fx,double fz,double x,double y,double z){
        double[] forward=unit(p(fx,0,fz)),target=p(x,y,z);
        double scale=calm?.5:1;
        double[] gem=staffGem(ax,ay,az,forward[0],forward[2]);
        if(phase==0){
            double a=scale*smooth((age+1)/4);
            dot(gem[0],gem[1],gem[2],.25+.1*Math.sin(age*.4),.25+.1*Math.sin(age*.4),0xFF2040,a*.8);
            for(int i=0;i<many(12);i++){double k=(age*.05+rnd(i,2))%1,g=i*2.4;dot(gem[0]+Math.cos(g)*.8*(1-k),gem[1]+(rnd(i,3)-.5)*(1-k),gem[2]+Math.sin(g)*.8*(1-k),.04,.04,0xFF5070,a);}
            double[] feet=p(ax,ay,az),grow=new double[4];
            if(page==Page.DARK_ARC_SEEK){
                double held=CrossReverieAttackProfiles.cappedHold(page,age,radius);
                int n=CrossReverieAttackProfiles.darkCharges(CrossReverieAttackProfiles.darkForm(page,(long)held));
                for(int c=1;c<=n;c++)grow[c-1]=out3((held-CrossReverieAttackProfiles.darkChargeStart(c)+1)/6);
                sigilStack(1,n,feet,forward,scale,grow,0);
            }else if(page==Page.MULTIPLEX_MAGIC){
                double k=out3((age+1)/12);
                multiplexSigil(add(p(ax,ay+1.8,az),forward,2.6),p(-forward[2],0,forward[0]),p(0,1,0),1.0*k,scale*k,1);
            }else{
                int n=CrossReverieAttackProfiles.darkCharges(page);
                grow[n-1]=out3((age+1)/Math.max(4,Math.min(12,page.chargeTicks)));
                sigilStack(n,n,feet,forward,scale,grow,0);
            }
            return;
        }
        if(page==Page.MULTIPLEX_MAGIC){
            if(phase==2)multiplexSplit(age,ax,ay,az,x,y,z);
            else if(phase==3)multiplexSplit(CrossReverieAttackProfiles.MULTIPLEX_END+age,ax,ay,az,x,y,z);
            return;
        }
        if(phase==2&&age<14){
            int n=CrossReverieAttackProfiles.darkCharges(page);
            double fire=out3((age+1)/12),sa=scale*(1-smooth((age-6)/8));
            double[] F2=page==Page.DARK_ARC_SEEK||Math.hypot(x-ax,z-az)<1e-3?forward:unit(p(x-ax,0,z-az));
            sigilStack(ladderRelease?1:n,n,p(ax,ay,az),F2,sa,null,fire);
        }
        double[] sky=skyVortex(ax,ay,az,forward[0],forward[2]);
        double SR=CrossReverieAttackProfiles.SKY_VORTEX_RADIUS;
        if(page==Page.DARK_ARC_SEEK){
            double[] gate=phase==2?target:CrossReverieAttackProfiles.chainGate(ax,ay,az,ax+forward[0],az+forward[2]);
            if(phase==2){
                double ga=1-smooth((age-(ticks-10))/10);
                chainGate(gate,forward,out3((age+1)/10),ga,0);
            }
            else if(phase==3&&radius>0&&radius<2){
                int F0=CrossReverieAttackProfiles.ARC_FLIGHT;
                double[] mid=add(lerp(gate,target,.5),p(0,1,0),4);
                java.util.function.DoubleFunction<double[]> arc=u->lerp(lerp(gate,mid,u),lerp(mid,target,u),u);
                double u=safe(age/F0),fade=1-smooth((age-F0)/(ticks-F0));
                double[] last=gate;
                for(int i=1;i<=12;i++){
                    double[] nx=arc.apply(u*i/12);
                    beam(STREAK,last,nx,1.4,0xC030FF,scale*fade*.7,scale*fade*.8);
                    beam(LINE,last,nx,.45,0xF0A0FF,scale*fade*.9,scale*fade);
                    last=nx;
                }
                if(age<F0)comet(last,unit(sub(arc.apply(Math.min(1,u+.05)),arc.apply(Math.max(0,u-.05)))),1.3,scale);
                else{
                    double b=safe((age-F0)/(ticks-F0));
                    dot(x,y,z,2+3*b,2+3*b,0xD040FF,scale*fade*.9);
                    ring(x,y-.8,z,.5+2.5*b,.12,0xFF60F0,scale*fade);
                    lightning(p(x,y+2.5,z),target,91,.1,scale*fade);
                }
            }
            else if(phase==3&&radius>=2){double a=1-smooth(age/Math.max(1,ticks));ring(x,y,z,CrossReverieAttackProfiles.BOW_GATE_RADIUS*(.8+.8*(1-a)),.3,0xFF60F0,scale*a);}
            return;
        }
        if(page==Page.BLACK_HOLE_ARROW){
            int DL=CrossReverieAttackProfiles.ARROW_DELAY;
            double[] d=unit(sub(target,sky));
            if(phase==2){
                groundTouch(age,ax,ay,az,gem);
                double va=smooth(age/4)*(1-smooth((age-(ticks-4))/4));
                skyStorm(sky,SR*.8*(.3+.7*va),va);
                if(age<DL)return;
                jaggedArrow(lerp(sky,target,safe((age-DL)/Math.max(1,ticks-DL))),d,1.1,1);
            }else if(phase==3){
                double a=1-smooth(age/Math.max(1,ticks));
                jaggedArrow(target,d,1.0,a);
                dot(x,y,z,1.5,1.5,0xE030D0,scale*a*.6);
            }
            return;
        }
        if(page==Page.BLACK_WELL){
            double[] H=Math.hypot(x-ax,z-az)<1e-3?forward:unit(p(x-ax,0,z-az));
            double[] W=p(x,y+2.6,z);
            if(phase==2){
                double open=out3((age+1)/10);
                if(age<8){double[] g2=staffGem(ax,ay,az,H[0],H[2]);comet(lerp(g2,W,safe(age/8)),unit(sub(W,g2)),.8,scale);}
                double pulse=(age%18)/18;
                blackWell(W,H,2.4*open,1,age>=18?1-pulse:0);
                ring(x,y+.1,z,Math.max(1,radius*(1-((age*.03)%1))),.15,0xC040FF,scale*.5*open);
            }else if(phase==3){
                double a=1-smooth(age/Math.max(1,ticks));
                blackWell(W,H,2.4*a,a,0);
            }
            return;
        }
        if(CrossReverieAttackProfiles.abyssChain(page)){
            if(phase==2)abyssCombo(age,ax,ay,az,x,y,z);
            else if(phase==3)abyssCombo(CrossReverieAttackProfiles.MULTIPLEX_END+age,ax,ay,az,x,y,z);
        }
    }
    private void orb(double x,double y,double z,double r,int base,int rim,double a){
        if(r<.05||a<.01)return;
        int n=Math.max(16,many(48)),rows=n/2;
        for(int j=0;j<rows;j++)for(int i=0;i<n;i++){
            double f=Math.PI*(j/(double)rows-.5),g=Math.PI*((j+1)/(double)rows-.5),u=i*Math.PI*2/n,v=(i+1)*Math.PI*2/n;
            double[][] N={p(Math.cos(f)*Math.cos(u),Math.sin(f),Math.cos(f)*Math.sin(u)),p(Math.cos(g)*Math.cos(u),Math.sin(g),Math.cos(g)*Math.sin(u)),
                p(Math.cos(g)*Math.cos(v),Math.sin(g),Math.cos(g)*Math.sin(v)),p(Math.cos(f)*Math.cos(v),Math.sin(f),Math.cos(f)*Math.sin(v))};
            double[][] V=new double[4][];int[] C=new int[4];
            for(int k=0;k<4;k++){
                V[k]=p(x+r*N[k][0],y+r*N[k][1],z+r*N[k][2]);
                double[] to=unit(sub(p(camX,camY,camZ),V[k]));
                double e=1-Math.abs(to[0]*N[k][0]+to[1]*N[k][1]+to[2]*N[k][2]);
                C[k]=color(mix(base,rim,e*e*.8),a);
            }
            quad(GlowMesh.SOLID,FULL,V[0],V[1],V[2],V[3],0,1,C[0],C[1],C[2],C[3]);
        }
    }
    private void hexShard(double[] C,double s,double spin,double a){
        double[] prev=null,first=null;
        for(int i=0;i<=6;i++){
            double g=spin+i*Math.PI/3;
            double[] P=p(C[0]+(rx*Math.cos(g)+ux*Math.sin(g))*s,C[1]+(ry*Math.cos(g)+uy*Math.sin(g))*s,C[2]+(rz*Math.cos(g)+uz*Math.sin(g))*s);
            if(prev!=null){
                int c=color(0x9A3CFF,a*.45);
                quad(GlowMesh.LIGHT,FULL,C,prev,P,C,0,1,c,c,c,c);
                beam(LINE,prev,P,s*.08,0xFFFFFF,a,a);
            }
            prev=P;
        }
        dot(C[0],C[1],C[2],s*.35,s*.18,0xFFFFFF,a*.8);
        dot(C[0],C[1],C[2],s*.12,s*.12,0x6A10C0,a);
    }
    private void annihilationScene(int phase,double age,int ticks,double radius,double ax,double ay,double az,double fx,double fz,double x,double y,double z){
        double scale=calm?.5:1;
        double[] F=unit(p(fx,0,fz)),R=p(-F[2],0,F[0]);
        double[] feet=p(ax,ay,az);
        double[] rightHand=add(add(p(ax,ay+1.45,az),F,.5),R,.75),leftHand=add(add(p(ax,ay+1.45,az),F,.5),R,-.75);
        if(phase==0){
            double a=scale*smooth(age/6),g=smooth(age/70);
            // Big pink aura around the caster.
            dot(ax,ay+1.2,az,1.6+1.2*g,2.0+1.4*g,0xFF3FA8,a*.35);
            plume(ax,ay,az,1.0+.6*g,2.4+1.6*g,24,a*.8,0xFF4FB0,0xB0106A,0xFFC0E4);
            ring(ax,ay+.06,az,1.2+1.4*g,.1,0xFF5FBA,a*.7);
            double[] up=p(0,1,0);
            double[] A0=add(rightHand,up,-.4),A1=add(rightHand,up,.6+1.6*g);
            double[] B0=add(leftHand,up,-.4),B1=add(leftHand,up,.6+1.6*g);
            dust(A0,A1,a*(1-g*.7),0xFFC93C);dust(B0,B1,a*(1-g*.7),0xC04BFF);
            shiningLance(A0,A1,.05+.09*g,a);darknessLance(B0,B1,.05+.09*g,a);
            return;
        }
        double[] toT=unit(p(x-ax,0,z-az));
        double[] clash=add(p(ax,ay+1.5,az),toT,1.4);
        double[] chest=p(x,y+1.1,z);
        if(phase==2){
            double T=age*CrossReverieAttackProfiles.ANNIHILATION_DURATION/Math.max(1,ticks);
            double a=scale;
            int CL=CrossReverieAttackProfiles.ANNIHILATION_CLASH,BM=CrossReverieAttackProfiles.ANNIHILATION_BEAM,PI=CrossReverieAttackProfiles.ANNIHILATION_PIERCE,SP=CrossReverieAttackProfiles.ANNIHILATION_SPHERE_AT;
            double[] side=p(-toT[2],0,toT[0]),up=p(0,1,0);
            if(T<CL+2){
                double k=smooth(T/CL);
                double[] r0=lerp(add(add(p(ax,ay+1.45,az),toT,.5),side,.75),add(clash,side,.08),k);
                double[] l0=lerp(add(add(p(ax,ay+1.45,az),toT,.5),side,-.75),add(clash,side,-.08),k);
                shiningLance(add(r0,up,-.8),add(r0,up,1.2),.14,a);
                darknessLance(add(l0,up,-.8),add(l0,up,1.2),.14,a);
                dot(ax,ay+1.2,az,2.4,3,0xFF3FA8,a*.3*(1-k));
            }
            double fl=smooth((T-CL+1)/1.5)*(1-smooth((T-CL-2)/8));
            if(fl>0){
                dot(clash[0],clash[1],clash[2],2.2,2.2,0xFFFFFF,a*fl);
                dot(clash[0]+side[0]*.8,clash[1],clash[2]+side[2]*.8,1.8,2.2,0xFFD23C,a*fl*.8);
                dot(clash[0]-side[0]*.8,clash[1],clash[2]-side[2]*.8,1.8,2.2,0xA040FF,a*fl*.8);
            }
            double bm=smooth((T-BM)/2)*(1-smooth((T-PI-3)/5));
            if(bm>0){
                double reach=smooth((T-BM)/(PI-BM));
                double[] D=unit(sub(chest,clash)),end=lerp(clash,add(chest,D,6),reach);
                double w=1.1*(.6+.4*bm);
                cylinder(clash,end,w,0xFFFFFF,a*bm*.35,14);
                beam(LINE,clash,end,w*1.5,0xFFFFFF,a*bm,a*bm);
                beam(LINE,add(clash,up,w*1.05),add(end,up,w*1.05),w*.55,0xFFD23C,a*bm,a*bm);
                beam(LINE,add(clash,up,-w*1.05),add(end,up,-w*1.05),w*.55,0x9A3CFF,a*bm,a*bm);
                beam(STREAK,add(clash,up,w*1.4),add(end,up,w*1.4),w*.9,0xFFB020,a*bm*.35,a*bm*.35);
                beam(STREAK,add(clash,up,-w*1.4),add(end,up,-w*1.4),w*.9,0x7A20E0,a*bm*.35,a*bm*.35);
            }
            double cr=smooth((T-PI)/3)*(1-smooth((T-SP)/10));
            if(cr>0){
                double spread=smooth((T-PI)/6);
                int frame=(int)(clock/2);
                for(int i=0;i<many(18);i++){
                    double g=i*2.4,len=(1.2+2.4*rnd(i,81))*spread;
                    double[] dir=unit(p(Math.cos(g),(rnd(i,82)-.4)*1.4,Math.sin(g)));
                    double[] last=chest;
                    for(int j=1;j<=5;j++){
                        double q=j/5.0;
                        double[] nx=add(chest,dir,len*q);
                        nx=p(nx[0]+(rnd(i*7+j,frame)-.5)*.5,nx[1]+(rnd(i*7+j,frame+1)-.5)*.5,nx[2]+(rnd(i*7+j,frame+2)-.5)*.5);
                        beam(LINE,last,nx,.2,0xFF1A2A,a*cr,a*cr*.8);
                        beam(LINE,last,nx,.04,0xFFB0B0,a*cr,a*cr*.7);
                        last=nx;
                    }
                }
                dot(chest[0],chest[1],chest[2],1.2,1.2,0xFF2030,a*cr*.7);
            }
            if(radius>0&&T>=PI&&T<PI+30){
                double k=safe((T-PI)/30);
                for(int i=0;i<many(40);i++){
                    double g=rnd(i,91)*6.283,d=1.6+4*out3(k)*(.5+rnd(i,92));
                    double[] C=p(x+Math.cos(g)*d,y+1.2+(rnd(i,93)-.3)*3*k,z+Math.sin(g)*d);
                    hexShard(C,.35+.25*rnd(i,94),age*.2+i,a*(1-k*k));
                }
            }
            double sp=smooth((T-SP)/30);
            if(T>=SP){
                double r=.6+4.4*out3((T-SP)/36);
                double[] C=p(x,y+Math.max(1.2,r*.55),z);
                if(!calm)orb(C[0],C[1],C[2],r,0x050A24,0x2A50C8,1);
                else ball(C[0],C[1],C[2],r,0x2A50C8,a*.6,a*.3,a*.05,clock*.02);
                for(int i=0;i<many(36);i++){
                    double th=rnd(i,101)*6.283+clock*.01,ph=(rnd(i,102)-.5)*2.6;
                    double[] last=null;
                    for(int j=0;j<5;j++){
                        th+=(rnd(i*9+j,103)-.5)*.5;ph+=(rnd(i*9+j,104)-.5)*.5;
                        double[] P=p(C[0]+r*1.01*Math.cos(ph)*Math.cos(th),C[1]+r*1.01*Math.sin(ph),C[2]+r*1.01*Math.cos(ph)*Math.sin(th));
                        if(last!=null)beam(LINE,last,P,.05+r*.015,0x6FB0FF,a*(.5+.5*sp),a*(.5+.5*sp));
                        last=P;
                    }
                }
                for(int i=0;i<many(16);i++){
                    double g=i*2.4,e=(rnd(i,105)-.5)*1.6;
                    double[] dir=unit(p(Math.cos(g),e,Math.sin(g)));
                    beam(STREAK,add(C,dir,r*1.8),add(C,dir,r*1.05),.08,0xBFE0FF,0,a*.6*sp);
                }
            }
            return;
        }
        if(phase==3){
            double a=scale*(1-smooth((age-(life-14))/14));
            double[] C=p(x,y+2.75,z);
            double white=1-smooth((age-6)/6);
            if(white>0){
                if(!calm)orb(C[0],C[1],C[2],5,0xFFFFFF,0xFFFFFF,white);
                dot(C[0],C[1],C[2],7,7,0xFFFFFF,a*white*.6);
            }
            double burst=out3((age-5)/10),fadeB=1-smooth((age-14)/30);
            if(age>=5&&fadeB>0){
                int rays=Math.max(10,many(28));
                for(int i=0;i<rays;i++){
                    double g=i*Math.PI*2/rays,len=(i%2==0?11:6.5)*burst;
                    double[] dir=unit(p(rx*Math.cos(g)+ux*Math.sin(g),ry*Math.cos(g)+uy*Math.sin(g),rz*Math.cos(g)+uz*Math.sin(g)));
                    double[] tip=add(C,dir,len);
                    beam(STREAK,C,tip,1.6,0xFF8A1E,a*fadeB*.6,0);
                    beam(LINE,C,tip,.8,0xFFD23C,a*fadeB*.8,0);
                    beam(LINE,C,add(C,dir,len*.6),.35,0xFFFFFF,a*fadeB,0);
                }
                dot(C[0],C[1],C[2],4*burst,4*burst,0xFFF4C0,a*fadeB*.8);
                double wave=2+14*out3((age-5)/24);
                ring(x,y+.2,z,wave,.5,0xFFB040,a*fadeB*.7);
                ring(x,y+.3,z,wave*.97,.18,0xFFFFFF,a*fadeB*.9);
                ring(x,C[1],z,wave*.8,.25,0xFFE08A,a*fadeB*.5);
            }
        }
    }
    /** Staff-tip origin for Cross Blizzard; the seal renderer uses the same point. */
    public static double[] blizzardTip(double ax,double ay,double az,double fx,double fz){return new double[]{ax+fx*1.0-fz*.35,ay+1.45,az+fz*1.0+fx*.35};}
    private void crystal(double x,double y,double z,double w,double h,double lean,double turn,double a){
        if(h<.05||a<.02)return;
        int[] pal={0x5CC8FF,0x1E5FB8,0x8FDCFF,0x174A9A,0x4AB4F5,0x2A78D0};
        double[] tip=p(x+Math.cos(turn)*lean,y+h,z+Math.sin(turn)*lean);
        double[][] b=new double[5][],m=new double[5][];
        for(int i=0;i<5;i++){
            double g=turn+i*1.2566;
            b[i]=p(x+Math.cos(g)*w*.8,y,z+Math.sin(g)*w*.8);
            m[i]=p(x+Math.cos(turn)*lean*.5+Math.cos(g)*w,y+h*.55,z+Math.sin(turn)*lean*.5+Math.sin(g)*w);
        }
        for(int i=0;i<5;i++){
            int j=(i+1)%5,c0=color(mix(pal[i],0x0E2E70,.35),a),c1=color(pal[i],a),c2=color(0xF2FCFF,a);
            quad(GlowMesh.SOLID,FULL,b[i],m[i],m[j],b[j],0,1,c0,c1,c1,c0);
            quad(GlowMesh.SOLID,FULL,m[i],tip,tip,m[j],0,1,c1,c2,c2,c1);
        }
        beam(LINE,m[0],tip,.035,0xFFFFFF,a*.7,a*.9);
    }
    private void iceBoulder(double x,double y,double z,double s,double turn,double a){
        if(s<.05||a<.02)return;
        int[] pal={0x6CCEFF,0x1F5FB5,0x9BE2FF,0x184C9E,0x48B2F2,0x2C7CD4};
        double[] top=p(x+.1*s,y+s*1.1,z),bot=p(x,y-.1,z);
        for(int i=0;i<6;i++){
            double g=turn+i*1.0472,h=g+1.0472;
            double r0=s*(.8+.3*rnd(i+(int)(turn*10),3)),r1=s*(.8+.3*rnd((i+1)%6+(int)(turn*10),3));
            double[] A=p(x+Math.cos(g)*r0,y+s*.45,z+Math.sin(g)*r0),B=p(x+Math.cos(h)*r1,y+s*.45,z+Math.sin(h)*r1);
            int c=color(pal[i],a),d=color(mix(pal[i],0x0C2A66,.5),a),e=color(0xE8F8FF,a);
            quad(GlowMesh.SOLID,FULL,A,top,top,B,0,1,c,e,e,c);
            quad(GlowMesh.SOLID,FULL,A,bot,bot,B,0,1,c,d,d,c);
        }
    }
    private void blizzardScene(int phase,double age,int ticks,double radius,double ax,double ay,double az,double fx,double fz,double x,double y,double z){
        double scale=calm?.5:1;
        double[] F0=unit(p(fx,0,fz)),tip=blizzardTip(ax,ay,az,F0[0],F0[2]);
        if(phase==0){dot(tip[0],tip[1],tip[2],.25,.25,0xBFEFFF,scale*.6);return;}
        double[] G=p(x,y+.2,z),D=unit(sub(G,tip)),seal=add(tip,D,1.2);
        if(phase==2){
            double T=age*CrossReverieAttackProfiles.BLIZZARD_BEAM/Math.max(1,ticks);
            double s=1-smooth((T-11)/3);
            dot(seal[0],seal[1],seal[2],1.3,1.3,0x8FD8FF,scale*s*.45);
            double fire=CrossReverieAttackProfiles.BLIZZARD_FIRE;
            if(T<fire)return;
            double reach=safe((T-fire)/5);
            double[] end=lerp(tip,G,reach);
            double a=scale,w=.55;
            cylinder(tip,end,w,0xFFFFFF,a*.4,12);
            beam(STREAK,tip,end,w*2.6,0x9A7CFF,a*.3,a*.3);
            beam(LINE,tip,end,w*2.0,0x6CCBFF,a*.7,a*.7);
            beam(LINE,tip,end,w*1.1,0xFFFFFF,a,a);
            double[] sd=planeSide(D),up=unit(cross3(D,sd));
            for(int i=0;i<6;i++){
                double g=i*1.047+clock*.3;
                beam(LINE,planePoint(tip,sd,up,g,w*1.15),planePoint(end,sd,up,g,w*1.15),.06,i%2==0?0xB8A0FF:0xA8E4FF,a*.6,a*.6);
            }
            dot(end[0],end[1],end[2],1.2,1.2,0xFFFFFF,a*.8);
            return;
        }
        if(phase!=3)return;
        double r=Math.max(4,Math.min(16,radius)),tail=1-smooth((age-(life-20))/20),a=scale*tail;
        double dome=out3(age/8),domeA=1-smooth((age-10)/16);
        if(domeA>0){
            double R=Math.max(.5,r*1.05*dome);
            if(!calm)solidNovaDome(x,y+.03,z,R,R*.75,domeA);
            else ball(x,y+R*.3,z,R*.7,0xD8F4FF,a*.4*domeA,a*.2*domeA,a*.05*domeA,clock*.02);
            ring(x,y+.1,z,R*1.02,.3,0x8FD8FF,a*domeA*.8);
            ring(x,y+.15,z,R*1.08,.2,0xA890FF,a*domeA*.4);
        }
        double sw=smooth((age-8)/6)*(1-smooth((age-34)/16));
        if(sw>0){
            for(int i=0;i<many(18);i++){
                final double g0=i*2.4,d=r*(.3+.65*rnd(i,5)),h0=.5+3*rnd(i,6);
                thread(q->{double g=g0+q*2.2+clock*.18;return p(x+Math.cos(g)*d,y+h0+q*1.5,z+Math.sin(g)*d);},q->a*sw*.7*Math.sin(Math.PI*q),14,.12,i%3==0?0xFFFFFF:0xA8E4FF);
            }
            for(int i=0;i<many(40);i++){
                double g=rnd(i,8)*6.283+clock*.12,d=r*rnd(i,9);
                dot(x+Math.cos(g)*d,y+.3+4*rnd(i,10),z+Math.sin(g)*d,.08,.08,0xFFFFFF,a*sw);
            }
        }
        int n=many(70);
        for(int i=0;i<n;i++){
            double g=i*2.399963+rnd(i,21)*.4,d=r*Math.sqrt((i+.5)/n)*(.85+.15*rnd(i,22));
            double grow=out3((age-10-d/r*12)/8);
            if(grow<=0)continue;
            double px=x+Math.cos(g)*d,pz=z+Math.sin(g)*d;
            if(i%3==0)iceBoulder(px,y,pz,(.7+1.0*rnd(i,23))*grow,g,tail*.96);
            else crystal(px,y-.05,pz,(.3+.45*rnd(i,24))*grow,(1.6+4.2*rnd(i,25)*(1-.5*d/r))*grow,.4+1.2*rnd(i,26),g,tail*.96);
        }
    }
    /** Front-of-staff seal point shared with the seal renderer. */
    public static final double STAFF_SEAL_GAP=1.1;
    public static double[] palm(double ax,double ay,double az,double fx,double fz){return new double[]{ax+fx*.8-fz*.22,ay+1.38,az+fz*.8+fx*.22};}
    /** A faceted crystal spike from A to B. */
    private void shard(double[] A,double[] B,double w,double a,int rgb){
        if(a<.02||w<.01)return;
        double[] d=unit(sub(B,A)),sd=planeSide(d),up=unit(cross3(d,sd)),M=lerp(A,B,.35);
        for(int i=0;i<4;i++){
            double g=i*Math.PI/2,h=g+Math.PI/2;
            double[] P=planePoint(M,sd,up,g,w),Q=planePoint(M,sd,up,h,w);
            int c=color(i%2==0?rgb:mix(rgb,0xFFFFFF,.45),a),e=color(0xF4FCFF,a),o=color(mix(rgb,0x0A3A90,.4),a);
            quad(GlowMesh.SOLID,FULL,A,P,Q,A,0,1,o,c,c,o);
            quad(GlowMesh.SOLID,FULL,P,B,B,Q,0,1,c,e,e,c);
        }
        beam(LINE,M,B,.03,0xE8FAFF,a*.6,a*.8);
    }
    private void iceAura(double ax,double ay,double az,double age){
        double a=(calm?.5:1)*smooth((age+1)/6)*(1-.6*smooth((age-CrossReverieAttackProfiles.FREEZIA_HOLD_TICKS+15)/15));
        dot(ax,ay+1,az,1.1,1.5,0x70F0FF,a*.4);
        for(int i=0;i<many(18);i++){
            double k=(age*.06+rnd(i,5))%1,g=i*2.399963,d=.45+.25*rnd(i,6);
            double[] P=p(ax+Math.cos(g)*d,ay+k*2.2,az+Math.sin(g)*d);
            beam(STREAK,P,add(P,p(0,1,0),.6),.14,i%2==0?0x80F4FF:0xF0FFFF,a*Math.sin(Math.PI*k)*.8,0);
        }
    }
    /** Absolute Zero encase: icy blast, then a temporary winged crystal sculpture around the victim. */
    private void encaseScene(int phase,double age,double ax,double ay,double az,double fx,double fz,double x,double y,double z){
        double scale=calm?.5:1;
        double[] H=unit(p(x-ax,0,z-az)),R=p(-H[2],0,H[0]),up=p(0,1,0);
        double[] P=palm(ax,ay,az,H[0],H[2]),C=p(x,y+1,z);
        double T=phase==2?age:age+3;
        double blast=1-smooth((T-8)/8);
        if(blast>0){
            double[] S=add(P,H,.6),E=lerp(S,C,safe((T+1)/3));
            beam(STREAK,S,E,1.6,0x2A8CFF,scale*blast*.6,scale*blast*.7);
            beam(LINE,S,E,.8,0x6CC8FF,scale*blast,scale*blast);
            beam(LINE,S,E,.3,0xF0FCFF,scale*blast,scale*blast);
            dot(C[0],C[1],C[2],1.4,1.4,0x8FD8FF,scale*blast*.7);
            for(int i=0;i<many(14);i++){
                double k=(T*.12+rnd(i,3))%1;
                double[] Q=planePoint(lerp(S,E,k),R,up,i*2.4+T*.3,.3+.4*k);
                dot(Q[0],Q[1],Q[2],.08,.08,0xE8FAFF,scale*blast);
            }
        }
        if(phase!=3)return;
        // Grow, hold, shatter.
        double grow=out3((age-16)/20),brk=safe((age-(life-16))/16);
        if(grow<=0)return;
        double a=.85*(1-brk);
        double[] base=p(x,y,z),back=add(p(x,y+1.4,z),H,.6);
        if(brk>0){
            for(int i=0;i<many(40);i++){
                double g=i*2.399963,d=(.5+3*rnd(i,21))*brk+.6,hy=Math.max(0,(.5+3*rnd(i,22))+brk*1.5-brk*brk*4);
                double[] Q=p(x+Math.cos(g)*d,y+hy,z+Math.sin(g)*d);
                shard(Q,add(Q,unit(p(Math.cos(g+brk*6),.5,Math.sin(g+brk*6))),.35),.1,a,0x5CC4FF);
            }
            dot(x,y+1.4,z,2.5,2.5,0xCFF4FF,scale*(1-brk)*.6);
            return;
        }
        // Large faceted crystal shell.
        int n=6;double rr=1.15*grow,hh=3.2*grow;
        double[] apex=p(x,y+hh,z);
        for(int i=0;i<n;i++){
            double g=i*Math.PI/3+.5,h=g+Math.PI/3;
            double[] A0=p(x+Math.cos(g)*rr*.8,y,z+Math.sin(g)*rr*.8),B0=p(x+Math.cos(h)*rr*.8,y,z+Math.sin(h)*rr*.8);
            double[] A1=p(x+Math.cos(g)*rr,y+hh*.35,z+Math.sin(g)*rr),B1=p(x+Math.cos(h)*rr,y+hh*.35,z+Math.sin(h)*rr);
            double[] A2=p(x+Math.cos(g)*rr*.75,y+hh*.72,z+Math.sin(g)*rr*.75),B2=p(x+Math.cos(h)*rr*.75,y+hh*.72,z+Math.sin(h)*rr*.75);
            int c0=color(i%2==0?0x3AA8F0:0x7FD6FF,.38),c1=color(0xBDEEFF,.32),c2=color(0xF0FCFF,.45);
            quad(GlowMesh.SOLID,FULL,A0,A1,B1,B0,0,1,c0,c0,c0,c0);
            quad(GlowMesh.SOLID,FULL,A1,A2,B2,B1,0,1,c0,c1,c1,c0);
            quad(GlowMesh.SOLID,FULL,A2,apex,apex,B2,0,1,c1,c2,c2,c1);
            beam(LINE,A0,A1,.03,0xE8FAFF,scale*.6,scale*.6);beam(LINE,A1,A2,.03,0xE8FAFF,scale*.6,scale*.6);beam(LINE,A2,apex,.03,0xE8FAFF,scale*.6,scale*.8);
            double[] o=p(Math.cos(g),0,Math.sin(g));
            shard(add(base,o,rr*.8),add(add(base,o,rr*1.7),up,(.8+.8*rnd(i,9))*grow),.22*grow,a,0x4FB8FF);
        }
        // Winged crystal flare.
        for(int sg=-1;sg<=1;sg+=2){
            double[] elbow=add(add(back,R,sg*1.3*grow),up,1.6*grow);
            shard(back,elbow,.38*grow,a,0x8FDCFF);
            for(int i=0;i<8;i++){
                double q=i/7.0,ang=1.1-q*2.0,len=(3.2-1.4*q)*grow;
                double[] root=lerp(elbow,back,q*.6);
                double[] dir=unit(add(add(add(p(0,0,0),R,sg*Math.cos(ang)),up,Math.sin(ang)),H,.2));
                shard(root,add(root,dir,len),.3*grow,a,i%2==0?0x5CC4FF:0x2F8CF0);
            }
        }
        dot(x,y+1.6,z,2.4*grow,2.4*grow,0x3A9CFF,scale*.25);
        flat(GlowMesh.LIGHT,DOT,x,y+.03,z,2.6*grow,0x7FD0FF,scale*.35);
    }
    /** The floating pink-magenta seal that gathers Heaven's Fall stones. */
    public void stoneSealDraw(double ax,double ay,double az,double fx,double fz,double age,double a){
        clock=age;t=age;
        double[] F0=unit(p(fx,0,fz)),S=stoneSeal(ax,ay,az,F0[0],F0[2]),R=p(-F0[2],0,F0[0]),up=p(0,1,0);
        hexSeal(S,R,up,1.5*(.6+.4*a),age*.05,0xFF3FA8,(calm?.5:1)*a);
        for(int i=0;i<6;i++){
            double k=(age*.05+i/6.0)%1;
            double[] P=planePoint(add(S,F0,-.3),R,up,i*1.047+age*.03,2.6-1.8*k);
            blackRock(P[0],P[1],P[2],.22*a,age*.2+i,a,i+10);
        }
    }
    public static double[] stoneSeal(double ax,double ay,double az,double fx,double fz){return new double[]{ax+fx*1.6,ay+3.4,az+fz*1.6};}
    private void blackRock(double x,double y,double z,double r,double rotation,double alpha,int salt){
        double[][][] pts=new double[3][6][];
        for(int j=0;j<3;j++)for(int i=0;i<6;i++){
            double f=-.9+j*.9,g=i*1.0472+rotation+j*.4;
            double d=r*(.6+.8*rnd(salt*31+i+j*6,41));
            pts[j][i]=p(x+d*Math.cos(f)*Math.cos(g),y+d*Math.sin(f),z+d*Math.cos(f)*Math.sin(g));
        }
        double[] top=p(x,y+r*1.1,z),bot=p(x,y-r*1.1,z);
        for(int i=0;i<6;i++){
            int k=(i+1)%6;
            int c=color(mix(0x0C0A0E,0x3A2A3A,rnd(salt*17+i,68)),alpha),e=color(0x5A3A55,alpha);
            quad(GlowMesh.SOLID,FULL,pts[0][i],pts[0][k],pts[1][k],pts[1][i],0,1,c,c,c,c);
            quad(GlowMesh.SOLID,FULL,pts[1][i],pts[1][k],pts[2][k],pts[2][i],0,1,e,e,e,e);
            quad(GlowMesh.SOLID,FULL,pts[2][i],pts[2][k],top,top,0,1,c,c,c,c);
            quad(GlowMesh.SOLID,FULL,pts[0][i],bot,bot,pts[0][k],0,1,c,c,c,c);
        }
    }
    private void hexSeal(double[] C,double[] U,double[] V,double r,double spin,int rgb,double a){
        if(a<.01||r<.05)return;
        int n=Math.max(24,many(48));
        for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,h=(i+1)*Math.PI*2/n;
            beam(LINE,planePoint(C,U,V,g,r),planePoint(C,U,V,h,r),r*.06,rgb,a,a);
            beam(LINE,planePoint(C,U,V,g,r*.82),planePoint(C,U,V,h,r*.82),r*.03,rgb,a,a);
            if(i%2==0)beam(LINE,planePoint(C,U,V,g+spin,r*.85),planePoint(C,U,V,g+spin+.05,r*.96),r*.025,rgb,a*.9,a*.9);
        }
        for(int k=0;k<2;k++)for(int i=0;i<3;i++){
            double g=spin+k*Math.PI/3+i*Math.PI*2/3;
            beam(LINE,planePoint(C,U,V,g,r*.82),planePoint(C,U,V,g+Math.PI*2/3,r*.82),r*.045,mix(rgb,0xFFFFFF,.3),a,a);
        }
        for(int i=0;i<6;i++){
            double g=-spin+i*Math.PI/3;
            beam(LINE,planePoint(C,U,V,g,r*.3),planePoint(C,U,V,g+Math.PI/3,r*.3),r*.035,rgb,a,a);
        }
        dot(C[0],C[1],C[2],r*1.2,r*1.2,rgb,a*.3);
    }
    private void redArcs(double[] A,double[] B,double a){
        double[] d=unit(sub(B,A)),sd=planeSide(d),up=unit(cross3(d,sd));
        int frame=(int)(clock/1.5);
        for(int i=0;i<3;i++){
            double[] last=A;
            for(int j=1;j<=6;j++){
                double q=j/6.0;
                double[] P=j==6?B:planePoint(lerp(A,B,q),sd,up,rnd(i*9+j,frame)*6.283,.22*Math.sin(Math.PI*q));
                beam(LINE,last,P,.05,0xFF1A2A,a,a);
                beam(LINE,last,P,.018,0xFFC0C0,a,a);
                last=P;
            }
        }
    }
    private void flareScene(int phase,double age,int ticks,double radius,double ax,double ay,double az,double fx,double fz,double x,double y,double z){
        double scale=calm?.5:1;
        double[] F0=unit(p(fx,0,fz)),gem=staffHeld?staffGem(ax,ay,az,F0[0],F0[2]):palm(ax,ay,az,F0[0],F0[2]);
        if(phase==0){
            double[] S=add(gem,F0,STAFF_SEAL_GAP);
            redArcs(gem,S,scale);
            dot(gem[0],gem[1],gem[2],.2,.2,0xFF3040,scale*.8);
            dot(S[0],S[1],S[2],1.1,1.1,0xFF2030,scale*.3);
            return;
        }
        double[] T=p(x,y+1,z),D=unit(sub(T,gem)),S=add(gem,D,STAFF_SEAL_GAP);
        if(phase==2){
            double u=safe(age/Math.max(1,ticks*.5));
            redArcs(gem,S,scale);
            double[] end=lerp(S,T,u);
            double w=.9,a=scale;
            cylinder(S,end,w,0xFFB040,a*.3,12);
            beam(STREAK,S,end,w*3,0xFF3010,a*.5,a*.5);
            beam(LINE,S,end,w*2,0xFF7A1A,a*.8,a*.8);
            beam(LINE,S,end,w*.9,0xFFF0B0,a,a);
            double[] sd=planeSide(D),up=unit(cross3(D,sd));
            for(int i=0;i<many(14);i++){
                final double g0=i*2.4;
                thread(q->planePoint(lerp(S,end,q),sd,up,g0+q*6-clock*.5,w*(1+.25*Math.sin(q*20+clock*.8+g0))),q->a*.7,16,.18,i%2==0?0xFF4010:0xFF9020);
            }
            dot(end[0],end[1],end[2],1.6,1.6,0xFFE0A0,a*.8);
            return;
        }
        if(phase!=3)return;
        double r=Math.max(3,radius),a=scale*(1-smooth((age-(life-15))/15));
        double boom=out3(age/8),fadeB=1-smooth((age-12)/20);
        if(fadeB>0){
            double R=r*.75*boom;
            ball(x,y+R*.5,z,Math.max(.2,R),0xFF5A1A,a*fadeB*.8,a*fadeB*.6,a*fadeB*.1,clock*.05);
            dot(x,y+R*.5,z,R*.8,R*.8,0xFFE0A0,a*fadeB*.6);
            plume(x,y,z,Math.max(.2,r*boom),3+r*.4*boom,40,a*fadeB,0xFF7C21,0xC31924,0xFFF3BB);
            pulse(x,y+.08,z,Math.max(.2,r*boom),.22,a*fadeB*.85,0xFF7C21,0xFFF3BB);
        }
        embers(x,y,z,r,5,a,0xFF7C21,0xFFF3BB);
        double sm=smooth((age-10)/10);
        for(int i=0;i<many(16);i++){
            double k=(age*.02+rnd(i,31))%1,g=rnd(i,32)*6.283,d=r*.5*rnd(i,33);
            blot(GlowMesh.SOLID,x+Math.cos(g)*d,y+.5+k*4,z+Math.sin(g)*d,.8+k,0x2A2422,a*sm*.45*Math.sin(Math.PI*k),false);
        }
    }
    /** Growing hold indicator: fills toward the next tier threshold and flashes when it is crossed. */
    private void holdGauge(double x,double y,double z,double fx,double fz,double age,int[] marks,int[] colors){
        int tier=0;while(tier<marks.length&&age>=marks[tier])tier++;
        double from=tier==0?0:marks[tier-1];
        double fill=tier<marks.length?safe((age-from)/(marks[tier]-from)):1;
        double r=.35+.22*tier+.12*fill;
        int c=colors[Math.min(tier,colors.length-1)];
        double a=(calm?.5:1)*smooth((age+1)/3);
        double[] C=p(x,y,z),U=p(-fz,0,fx),V=p(0,1,0);
        int n=32;
        for(int i=0;i<n;i++){
            double g=Math.PI/2-i*Math.PI*2/n,h=Math.PI/2-(i+1)*Math.PI*2/n;
            boolean on=(i+1)/(double)n<=fill+1e-6;
            beam(LINE,planePoint(C,U,V,g,r),planePoint(C,U,V,h,r),on?.06:.025,c,a*(on?1:.3),a*(on?1:.3));
        }
        for(int k=0;k<=tier;k++){
            double rr=r*(.7-.15*k);
            if(rr<=.05)break;
            for(int i=0;i<6;i++){
                double g=i*Math.PI/3+clock*.05*(k%2==0?1:-1),h=g+Math.PI/3;
                beam(LINE,planePoint(C,U,V,g,rr),planePoint(C,U,V,h,rr),.03,c,a*.8,a*.8);
            }
        }
        if(tier>0){
            double f=1-smooth((age-from)/8);
            if(f>0)dot(x,y,z,r*2.2,r*2.2,c,a*f*.8);
        }
    }
    private void holdTier(Page page,double age,double ax,double ay,double az,double fx,double fz){
        double[] F0=unit(p(fx,0,fz));
        double[] G=add(add(p(ax,ay+2.45,az),F0,.6),p(0,0,0),0);
        switch(page){
            case FREEZE_ZONE,ABSOLUTE_ZERO->holdGauge(G[0],G[1],G[2],F0[0],F0[2],age,new int[]{CrossReverieAttackProfiles.FREEZIA_HOLD_TICKS},new int[]{page==Page.FREEZE_ZONE?0x9FE6FF:0x40E0FF,0xE8FBFF});
            case MAGIC_MINE->holdGauge(G[0],G[1],G[2],F0[0],F0[2],age,new int[]{CrossReverieAttackProfiles.SUPER_MINE_HOLD},new int[]{0xC8D8FF,0xFFD060});
            case DARK_PRESS->holdGauge(G[0],G[1],G[2],F0[0],F0[2],age,new int[]{CrossReverieAttackProfiles.DARK_PRESS_GREATER_HOLD},new int[]{0xE2CFB0,0xFFB040});
            case SHINING_LANCE->holdGauge(G[0],G[1],G[2],F0[0],F0[2],age,new int[]{CrossReverieAttackProfiles.LANCE_DARK_HOLD,CrossReverieAttackProfiles.LANCE_ANNIHILATION_HOLD},new int[]{0xFFC93C,0xC040FF,0xFF4FB0});
            case DARK_ARC_SEEK->holdGauge(G[0],G[1],G[2],F0[0],F0[2],age,new int[]{CrossReverieAttackProfiles.DARK_ARROW_HOLD,CrossReverieAttackProfiles.DARK_WELL_HOLD,CrossReverieAttackProfiles.DARK_GRAVITY_HOLD},new int[]{0xFF3050,0xE040E0,0xA040FF,0xFF1030});
            default->{}
        }
    }
    private void snowfall(double x,double y,double z,double r,double a){
        for(int i=0;i<many(160);i++){
            double g=rnd(i,51)*6.283,d=r*Math.sqrt(rnd(i,52)),k=(clock*.025+rnd(i,53))%1;
            dot(x+Math.cos(g)*d+Math.sin(clock*.1+i)*.3,y+8*(1-k),z+Math.sin(g)*d,.06,.06,0xFFFFFF,a*.9);
        }
    }
    /** One flat stroke lying on the floor. */
    private void floorLine(double x0,double y,double z0,double x1,double z1,double w,int rgb,double a){
        bar(x0,y,z0,x1,z1,w,rgb,a);
    }
    private void floorStar(double x,double y,double z,double r,int n,int step,double turn,double w,int rgb,double a){
        for(int i=0;i<n;i++){
            double g=turn+i*Math.PI*2/n,h=turn+(i+step)*Math.PI*2/n;
            floorLine(x+Math.cos(g)*r,y,z+Math.sin(g)*r,x+Math.cos(h)*r,z+Math.sin(h)*r,w,rgb,a);
        }
    }
    /** Thick white pillar with an even core from base to tip. */
    private void whitePillar(double x,double y,double z,double height,double w,double a){
        if(height<.05||a<.01)return;
        double[] lo=p(x,y,z),hi=p(x,y+height,z);
        beam(LINE,lo,hi,w*3.2,0xB9C8FF,a*.30,a*.22);
        beam(LINE,lo,hi,w*1.6,0xE8EEFF,a*.65,a*.55);
        beam(LINE,lo,hi,w*.8,0xFFFFFF,a,a*.92);
    }
    /** Elemental funnel: broad colored bands spiraling upward. */
    private void tornado(double x,double y,double z,double r,double height,double a,int rgb,int dark,int bright,double phase){
        if(r<.1||height<.2||a<.01)return;
        int bands=Math.max(3,many(8)),steps=Math.max(10,many(28));
        for(int i=0;i<bands;i++){
            double start=phase+i*Math.PI*2/bands+clock*.16;
            double[] last=null;
            for(int j=0;j<=steps;j++){
                double q=j/(double)steps,g=start+q*7.5,d=r*(.45+.55*q)*(.9+.1*Math.sin(q*9+i+clock*.2));
                double[] next=p(x+Math.cos(g)*d,y+height*q,z+Math.sin(g)*d);
                if(last!=null){
                    double f=a*Math.sin(Math.PI*Math.min(1,q*1.05+.04));
                    beam(STREAK,last,next,r*.30,i%2==0?rgb:dark,f*.55,f*.55);
                    beam(LINE,last,next,r*.07,bright,f*.6,f*.6);
                }
                last=next;
            }
        }
        // A translucent body so each element reads as a mass, not only strands.
        int seg=Math.max(8,many(20)),rows=4;
        for(int j=0;j<rows;j++)for(int i=0;i<seg;i++){
            double v0=j/(double)rows,v1=(j+1)/(double)rows;
            double g0=phase+clock*.12+i*Math.PI*2/seg+v0*1.5,g1=g0+Math.PI*2/seg;
            double d0=r*(.45+.5*v0),d1=r*(.45+.5*v1);
            double tw=.35;
            int c0=color(i%2==0?rgb:dark,a*.30*Math.sin(Math.PI*(.1+.8*v0))),c1=color(i%2==0?rgb:dark,a*.30*Math.sin(Math.PI*(.1+.8*v1)));
            quad(GlowMesh.LIGHT,FULL,p(x+Math.cos(g0+tw)*d1,y+height*v1,z+Math.sin(g0+tw)*d1),p(x+Math.cos(g0)*d0,y+height*v0,z+Math.sin(g0)*d0),
                p(x+Math.cos(g1)*d0,y+height*v0,z+Math.sin(g1)*d0),p(x+Math.cos(g1+tw)*d1,y+height*v1,z+Math.sin(g1+tw)*d1),0,1,c1,c0,c0,c1);
        }
        int puffs=Math.max(4,many(12));
        for(int i=0;i<puffs;i++){
            double q=(i/(double)puffs+clock*.02)%1,g=phase+i*2.4+clock*.16,d=r*(.3+.5*q);
            double s=r*(.35+.35*q);
            dot(x+Math.cos(g)*d,y+height*q,z+Math.sin(g)*d,s,s*.8,i%3==0?bright:rgb,a*.32*Math.sin(Math.PI*q));
        }
    }
    /** Swirling elemental wind: a tapered funnel of translucent spiraling bands and drifting motes. */
    private void funnel(double x,double y,double z,double r,double height,double a,int rgb,int dark,int bright,double dir){
        if(r<.1||height<.2||a<.01)return;
        java.util.function.DoubleBinaryOperator rad=(q,g)->r*(.12+.88*Math.pow(q,1.6))*(1+.08*Math.sin(g*3+q*8));
        java.util.function.DoubleFunction<double[]> axis=q->p(x+Math.sin(q*4+clock*.08)*r*.18*q,y+height*q,z+Math.cos(q*3+clock*.07)*r*.18*q);
        int bands=Math.max(7,many(18)),steps=Math.max(16,many(44));
        for(int b=0;b<bands;b++){
            double start=b*Math.PI*2/bands+clock*.28*dir;
            double[] prev=null,prevUp=null;
            for(int j=0;j<=steps;j++){
                double q=j/(double)steps,g=start+q*9*dir,d=rad.applyAsDouble(q,g);
                double[] c=axis.apply(q);
                double[] pt=p(c[0]+Math.cos(g)*d,c[1],c[2]+Math.sin(g)*d);
                double w=height*(.02+.045*q);
                double[] up=p(pt[0],pt[1]+w,pt[2]);
                if(prev!=null){
                    double f=a*Math.sin(Math.PI*Math.min(1,.08+q*.9));
                    int col=b%3==0?dark:rgb;
                    int c0=color(col,f*.7),c1=color(col,f*.25);
                    quad(GlowMesh.SOLID,FULL,prev,pt,up,prevUp,0,1,c0,c0,c1,c1);
                    beam(LINE,prev,pt,Math.max(.05,w*.5),b%2==0?bright:rgb,f*.6,f*.6);
                }
                prev=pt;prevUp=up;
            }
        }
        int motes=many(90);
        for(int i=0;i<motes;i++){
            double q=(rnd(i,51)+clock*.018)%1,g=rnd(i,52)*6.283+clock*.35*dir+q*9*dir;
            double d=rad.applyAsDouble(q,g)*(.7+.5*rnd(i,53));
            double[] c=axis.apply(q);
            double s=r*(.05+.08*q);
            dot(c[0]+Math.cos(g)*d,c[1],c[2]+Math.sin(g)*d,s,s,i%3==0?bright:rgb,a*.7*Math.sin(Math.PI*q));
        }
        for(int i=0;i<8;i++){
            double q=(i+.5)/8;double[] c=axis.apply(q);double d=rad.applyAsDouble(q,0);
            dot(c[0],c[1],c[2],d*.9,height/10,rgb,a*.18);
        }
        ring(x,y+.05,z,r*.45,.08,rgb,a*.5);
    }
    /** Soft round blot built from a fading fan, usable on either mesh. */
    private void blot(int list,double x,double y,double z,double s,int rgb,double a,boolean floor){
        if(s<.05||a<.01)return;
        int n=10,c=color(rgb,a),e=color(rgb,0);
        double[] o=p(x,y,z);
        for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,h=(i+1)*Math.PI*2/n;
            double[] A=floor?p(x+Math.cos(g)*s,y,z+Math.sin(g)*s):p(x+(rx*Math.cos(g)+ux*Math.sin(g))*s,y+(ry*Math.cos(g)+uy*Math.sin(g))*s,z+(rz*Math.cos(g)+uz*Math.sin(g))*s);
            double[] B=floor?p(x+Math.cos(h)*s,y,z+Math.sin(h)*s):p(x+(rx*Math.cos(h)+ux*Math.sin(h))*s,y+(ry*Math.cos(h)+uy*Math.sin(h))*s,z+(rz*Math.cos(h)+uz*Math.sin(h))*s);
            quad(list,FULL,o,A,B,o,0,1,c,e,e,c);
        }
    }
    private void apocalypseScene(int phase,double age,int ticks,double radius,double ax,double ay,double az,double fx,double fz,double x,double y,double z){
        double scale=calm?.50:1.0;double r=Math.max(7,Math.min(10,radius)),height=CrossReverieAttackProfiles.APOCALYPSE_HEIGHT;
        int n=CrossReverieAttackProfiles.APOCALYPSE_ANCHORS;
        if(phase==0){
            double a=scale*smooth(age/12),grow=smooth(age/90);
            // Gathering at the caster; the staff strike that plants the last anchor crackles near full charge.
            double sx=ax+fx*.9-fz*.45,sz=az+fz*.9+fx*.45;
            ring(ax,ay+.06,az,.8+.8*grow,.06,0xC45CFF,a*.6);
            for(int i=0;i<many(14);i++){
                double q=(age*.03+rnd(i,7))%1,g=i*2.4+age*.05,d=1.6*(1-q);
                dot(ax+Math.cos(g)*d,ay+.2+q*2.2,az+Math.sin(g)*d,.08,.08,0xE2A8FF,a*Math.sin(Math.PI*q));
            }
            if(age>=76&&age<100){
                double c=1-smooth((age-80)/20);
                dot(sx,ay+.15,sz,.9,.5,0xFFFFFF,a*c);
                for(int i=0;i<6;i++){double g=i*1.047+.3;bar(sx,ay+.08,sz,sx+Math.cos(g)*1.4,sz+Math.sin(g)*1.4,.05,0xFFFFFF,a*c);}
                lightning(p(sx,ay+1.2,sz),p(sx,ay+.05,sz),71,.06,a*c);
            }
            return;
        }
        double[] toCaster=unit(p(ax-x,0,az-z));
        double base=Math.atan2(toCaster[2],toCaster[0]);
        // Snap the anchors onto the ground seal's thirteen points.
        double step=Math.PI*2/n,anchor=-Math.PI/2+Math.round((base+Math.PI/2)/step)*step;
        if(phase==2){
            double k=ticks/(double)CrossReverieAttackProfiles.APOCALYPSE_DURATION,T=age/k;
            double a=scale*smooth(age/4);
            int LIGHT=CrossReverieAttackProfiles.APOCALYPSE_LIGHT,PIL=CrossReverieAttackProfiles.APOCALYPSE_PILLARS,
                GROUND=CrossReverieAttackProfiles.APOCALYPSE_GROUND,SHOUT=CrossReverieAttackProfiles.APOCALYPSE_SHOUT,CAGE=CrossReverieAttackProfiles.APOCALYPSE_CAGE;
            // Purple sky lid behind the sky seal.
            double lid=smooth(age/8)*a;
            if(lid>0){
                double lr=r*1.2;
                int in=color(0x7A20D0,lid*.45),out=color(0xB050FF,lid*.15);
                for(int i=0;i<32;i++){
                    double g=i*Math.PI/16,h2=(i+1)*Math.PI/16;
                    quad(GlowMesh.LIGHT,FULL,p(x,y+height+.15,z),p(x+Math.cos(g)*lr,y+height+.15,z+Math.sin(g)*lr),p(x+Math.cos(h2)*lr,y+height+.15,z+Math.sin(h2)*lr),p(x,y+height+.15,z),0,1,in,out,out,in);
                }
                ring(x,y+height+.1,z,lr,.4,0xC060FF,lid*.8);
            }
            // Thirteen anchors, the last planted on the caster's side with a white crackle.
            for(int i=0;i<n;i++){
                int order=(i+n-1)%n; // index 0 faces the caster and is planted last
                double set=smooth((T-order*.9)/3);
                if(set<=0)continue;
                double g=anchor+i*Math.PI*2/n,px=x+Math.cos(g)*r,pz=z+Math.sin(g)*r;
                double lit=smooth((T-LIGHT-order*.5)/5);
                flat(GlowMesh.LIGHT,DOT,px,y+.07,pz,.7,0xB98CFF,a*set*.5);
                dot(px,y+.25,pz,.16+.22*lit,.16+.22*lit,lit>0?0xFFFFFF:0xC9A6FF,a*set*(.45+.55*lit));
                if(lit>0)dot(px,y+.25,pz,.9*lit,.9*lit,0xC8D4FF,a*lit*.4);
                double rise=smooth((T-PIL-order*.35)/10),lock=smooth((T-CAGE)/8);
                double h=height*(.72*rise+.28*lock);
                whitePillar(px,y+.1,pz,h,.22+.06*lock,a*rise);
                if(lock>0){
                    double g2=g+Math.PI*2/n;
                    beam(LINE,p(px,y+height,pz),p(x+Math.cos(g2)*r,y+height,z+Math.sin(g2)*r),.12,0xE6ECFF,a*lock*.7,a*lock*.7);
                    beam(LINE,p(px,y+height*.5,pz),p(x+Math.cos(g2)*r,y+height*.5,z+Math.sin(g2)*r),.05,0xB9C8FF,a*lock*.35,a*lock*.35);
                }
            }
            double crack=smooth((T-10)/2)*(1-smooth((T-14)/8));
            if(crack>0){
                double px=x+Math.cos(anchor)*r,pz=z+Math.sin(anchor)*r;
                dot(px,y+.3,pz,1.4,.8,0xFFFFFF,a*crack);
                for(int i=0;i<7;i++){double g=i*.9;bar(px,y+.09,pz,px+Math.cos(g)*1.8,pz+Math.sin(g)*1.8,.06,0xFFFFFF,a*crack);}
            }
            // White ground seal joining the pillar bases.
            double gs=smooth((T-GROUND)/12)*a;
            if(gs>0&&pngSeals){ring(x,y+.08,z,r,.25,0xFFFFFF,gs*.6);flat(GlowMesh.LIGHT,DOT,x,y+.07,z,r,0xAFC0FF,gs*.18);}
            else if(gs>0){
                double gy=y+.08;
                ring(x,gy,z,r,.32,0xFFFFFF,gs*.9);
                ring(x,gy+.01,z,r*.9,.08,0xDDE6FF,gs*.8);
                floorStar(x,gy+.02,z,r*.9,n,5,base,.07,0xFFFFFF,gs*.85);
                floorStar(x,gy+.03,z,r*.62,n,4,base+Math.PI/n,.05,0xDDE6FF,gs*.7);
                ring(x,gy+.03,z,r*.62,.06,0xFFFFFF,gs*.7);
                for(int i=0;i<3;i++)ring(x,gy+.04,z,r*(.08+.06*i),.05,0xFFFFFF,gs*.9);
                flat(GlowMesh.LIGHT,DOT,x,gy-.01,z,r,0xAFC0FF,gs*.18);
            }
            // The shout: purple flare around the caster and a small star circle at the feet.
            double sh=smooth((T-SHOUT)/4)*(1-smooth((T-SHOUT-18)/12))*a;
            if(sh>0){
                double up=smooth((T-SHOUT)/10);
                for(int i=0;i<many(16);i++){
                    double g=i*2.4+age*.08,d=.6+.5*rnd(i,3),h=1.5+2.2*up*rnd(i,4);
                    beam(STREAK,p(ax+Math.cos(g)*d,ay+.05,az+Math.sin(g)*d),p(ax+Math.cos(g)*d*1.2,ay+h,az+Math.sin(g)*d*1.2),.35,0xA43CFF,sh*.6,0);
                }
                dot(ax,ay+1.2,az,1.6,2.2,0x8E2CFF,sh*.35);
                ring(ax,ay+.07,az,1.5,.07,0xC46BFF,sh);
                floorStar(ax,ay+.08,az,1.45,6,2,age*.03,.05,0xD9A0FF,sh);
            }
            // Elements: water and ice on the right, fire on the left, then a four-color column.
            int[] colors={0x3FA8FF,0xFF6A1E,0x3EE07A,0xFFE23A};
            int[] darks={0x1B5FC8,0xD02A10,0x1E9A4A,0xE0A800};
            int[] brights={0xCFF4FF,0xFFD27A,0xC8FFD8,0xFFFBD0};
            double[] right=p(toCaster[2],0,-toCaster[0]);
            double fill=smooth((T-CrossReverieAttackProfiles.APOCALYPSE_PULSE_2+6)/16);
            for(int i=0;i<2;i++){
                double start=CrossReverieAttackProfiles.APOCALYPSE_PULSE_0-10+i*6;
                if(T<start)continue;
                double grow=smooth((T-start)/10),twin=1-fill;
                if(twin<=.02)continue;
                double side=i==0?1:-1,off=r*.5*twin;
                double[] across=unit(p(rx,0,rz));
                double ox=across[0]*off*side,oz=across[2]*off*side,rr=r*.36*(.4+.6*grow),th=height*(.5+.45*grow),ta=a*grow*twin;
                funnel(x+ox,y+.1,z+oz,rr,th,ta,colors[i],darks[i],brights[i],side);
                if(i==0&&T<start+20)for(int j=0;j<many(10);j++){
                    double g=j*2.4,d=rr*(.5+.6*rnd(j,9));
                    beam(LINE,p(x+ox+Math.cos(g)*d,y+.1,z+oz+Math.sin(g)*d),p(x+ox+Math.cos(g)*d*1.2,y+1.5+2*rnd(j,8)*grow,z+oz+Math.sin(g)*d*1.2),.18,0xBFF0FF,a*grow*.8,a*grow*.3);
                }
            }
            if(fill>0){
                // Four-color column.
                double cr=r*(.25+.2*fill),ca=a*fill;
                int seg=16,rows=8;
                for(int j=0;j<rows;j++)for(int i=0;i<seg;i++){
                    double v0=j/(double)rows,v1=(j+1)/(double)rows,tw=clock*.12;
                    double g0=i*Math.PI*2/seg+tw+v0*2.2,g1=g0+Math.PI*2/seg,dt=2.2/rows;
                    int k0=i/4,c0=color(i%2==0?colors[k0]:darks[k0],ca*.55),c1=color(i%2==0?colors[k0]:darks[k0],ca*.45);
                    double[] A=p(x+Math.cos(g0)*cr,y+height*v0,z+Math.sin(g0)*cr),B=p(x+Math.cos(g1)*cr,y+height*v0,z+Math.sin(g1)*cr);
                    double[] C=p(x+Math.cos(g1+dt)*cr,y+height*v1,z+Math.sin(g1+dt)*cr),D=p(x+Math.cos(g0+dt)*cr,y+height*v1,z+Math.sin(g0+dt)*cr);
                    quad(GlowMesh.LIGHT,FULL,D,A,B,C,0,1,c1,c0,c0,c1);
                    if(i%4==0)beam(LINE,A,D,cr*.12,brights[k0],ca*.8,ca*.8);
                }
                for(int i=0;i<many(24);i++){
                    double q=(i/24.0+clock*.03)%1,g=i*2.4+clock*.12;
                    dot(x+Math.cos(g)*cr,y+height*q,z+Math.sin(g)*cr,cr*.4,cr*.4,colors[i%4],ca*.5*Math.sin(Math.PI*q));
                }
                if(T>=CrossReverieAttackProfiles.APOCALYPSE_PULSE_3-10)for(int j=0;j<3;j++){
                    double g=j*2.1+age*.1;
                    lightning(p(x+Math.cos(g)*r*.6,y+height,z+Math.sin(g)*r*.6),p(x+Math.cos(g+1)*r*.4,y+.2,z+Math.sin(g+1)*r*.4),300+j,.12,a*.8);
                }
            }
            double conv=smooth((T-140)/20);
            if(conv>0){
                dot(x,y+height*.45,z,r*.8*conv,height*.5*conv,0xFFFFFF,a*conv*.5);
                whitePillar(x,y,z,height,.4+1.2*conv,a*conv);
            }
            // Translucent blue-white curved barrier on the caster's side.
            double bar0=smooth((T-CrossReverieAttackProfiles.APOCALYPSE_BARRIER)/10)*a;
            if(bar0>0){
                double dist=Math.hypot(ax-x,az-z),at=Math.min(r+1.6,Math.max(1,dist-1.2));
                int cols=Math.max(8,many(20)),rows=4;
                for(int c=0;c<cols;c++)for(int w=0;w<rows;w++){
                    double u0=c/(double)cols,u1=(c+1)/(double)cols,v0=w/(double)rows,v1=(w+1)/(double)rows;
                    double[] A=shield(x,y,z,base,at,u0,v0),B=shield(x,y,z,base,at,u1,v0),C=shield(x,y,z,base,at,u1,v1),D=shield(x,y,z,base,at,u0,v1);
                    int c0=color(0x8FD8FF,bar0*.4*(1-v0*.5)),c1=color(0xDDF4FF,bar0*.4*(1-v1*.5));
                    quad(GlowMesh.LIGHT,FULL,D,A,B,C,0,1,c1,c0,c0,c1);
                    if(w==rows-1)beam(LINE,D,C,.08,0xE8F8FF,bar0*.7,bar0*.7);
                    if(w==0)beam(LINE,A,B,.08,0x8FD8FF,bar0*.7,bar0*.7);
                }
            }
            return;
        }
        if(phase==3){
            double life0=life,bloom=out3(age/5),opaque=smooth(age/2)*(1-smooth((age-12)/4));
            double a=scale*(1-smooth((age-(life0-16))/16));
            double front=r*1.05*bloom;
            if(!calm&&front>.08)solidNovaDome(x,y+.06,z,front,height*1.05,opaque);
            double flash=1-smooth(age/18);
            if(flash>0){
                dot(x,y+height*.4,z,r*1.6,r*1.6,0xFFFFFF,a*flash*(calm?.15:.6));
                prismRing(x,y+.12,z,Math.max(.08,front),.14,a*flash);
            }
            // Sky seal shatters into glass-like shards.
            double sh=safe((age-10)/34);
            if(age>=10&&sh<1){
                int count=many(110);
                for(int i=0;i<count;i++){
                    double g=rnd(i,21)*Math.PI*2,d=r*Math.sqrt(rnd(i,22));
                    double out=1+sh*(.3+.6*rnd(i,23)),fall=sh*sh*(4+6*rnd(i,24));
                    double sx=x+Math.cos(g)*d*out,sy=y+height-fall,sz=z+Math.sin(g)*d*out;
                    double s=(.5+.9*rnd(i,25))*(1-sh*.5),spin=age*.2+i;
                    double fa=a*(1-sh);
                    double[] A=p(sx+Math.cos(spin)*s,sy+s,sz+Math.sin(spin)*s),B=p(sx-Math.cos(spin)*s*.6,sy-s,sz-Math.sin(spin)*s*.6),C=p(sx+Math.sin(spin)*s*.8,sy,sz-Math.cos(spin)*s*.8);
                    int c=color(i%3==0?0xF0D0FF:0xB060FF,fa*.75);
                    quad(GlowMesh.LIGHT,FULL,A,B,C,C,0,1,c,c,c,c);
                    beam(LINE,A,B,.03,0xFFFFFF,fa,fa*.6);
                }
            }
            // Smoke clears over a rubble-strewn floor.
            double smoke=smooth((age-30)/10)*(1-smooth((age-48)/24));
            if(smoke>0&&!calm){
                int puffs=many(40);
                for(int i=0;i<puffs;i++){
                    double g=i*2.4+age*.01,d=r*(.2+.8*rnd(i,31))*(1+age*.006),s=1.6+1.6*rnd(i,32);
                    double sx=x+Math.cos(g)*d,sy=y+.8+3*rnd(i,33)+age*.03,sz=z+Math.sin(g)*d;
                    blot(GlowMesh.SOLID,sx,sy,sz,s,i%2==0?0x3A3640:0x55505C,smoke*.6,false);
                }
            }
            double rubble=smooth((age-14)/6)*(1-smooth((age-(life0-14))/14));
            if(rubble>0&&!calm){
                blot(GlowMesh.SOLID,x,y+.05,z,r*.95,0x1C1A20,rubble*.85,true);
                for(int i=0;i<many(36);i++){
                    double g=rnd(i,41)*Math.PI*2,d=r*(.25+.7*rnd(i,42)),s=.25+.5*rnd(i,43);
                    block(x+Math.cos(g)*d,y+s*.3,z+Math.sin(g)*d,s,g,.3*rnd(i,44),i%2==0?0x4A4750:0x2E2C33,rubble);
                }
            }
        }
    }
    private static double[] shield(double x,double y,double z,double base,double at,double u,double v){
        double g=base+(u-.5)*1.3,h=7*Math.sin(Math.PI*(.15+.7*u));
        double d=at-.8*v*v;
        return p(x+Math.cos(g)*d,y+h*v,z+Math.sin(g)*d);
    }
    /** Opaque world-space light column, not a screen flash. */
    private void matoiColumn(double x,double y,double z,double r,double high,double a){
        if(r<.05||a<=.004)return;
        int sides=Math.max(18,many(44)),rows=5;
        for(int j=0;j<rows;j++)for(int i=0;i<sides;i++){
            double q=i*Math.PI*2/sides,g=(i+1)*Math.PI*2/sides,v=j/(double)rows,t=(j+1)/(double)rows;
            double r0=r*(1-.18*v),r1=r*(1-.18*t),y0=y+v*high,y1=y+t*high;
            int c0=color(mix(0xFFE4FF,0xFFFFFF,.65+.35*v),a),c1=color(mix(0xFFE4FF,0xFFFFFF,.65+.35*t),a);
            quad(GlowMesh.SOLID,FULL,p(x+Math.cos(q)*r0,y0,z+Math.sin(q)*r0),p(x+Math.cos(q)*r1,y1,z+Math.sin(q)*r1),p(x+Math.cos(g)*r1,y1,z+Math.sin(g)*r1),p(x+Math.cos(g)*r0,y0,z+Math.sin(g)*r0),0,1,c0,c1,c1,c0);
        }
        int c=color(0xFFF9FF,a);
        for(int i=0;i<sides;i++){
            double q=i*Math.PI*2/sides,g=(i+1)*Math.PI*2/sides;
            quad(GlowMesh.SOLID,FULL,p(x,y,z),p(x,y,z),p(x+Math.cos(q)*r,y,z+Math.sin(q)*r),p(x+Math.cos(g)*r,y,z+Math.sin(g)*r),0,1,c,c,c,c);
        }
    }
    private void paleRing(double x,double y,double z,double r,double w,double a){
        for(int i=0;i<5;i++)ring(x,y+i*.008,z,Math.max(.05,r+(i-2)*w*.45),w*.26,i%2==0?0xFFF0C1:0xFFFDF3,a*(.25+.13*i));
    }
    private void darkPressArray(double x,double y,double z,double height,double r,double phase,double a,boolean greater){
        int n=greater?18:20;
        blackSphere(x,y+height,z,r,a,n,n/2);
        paleRing(x,y+height,z,r*1.55,r*.15,a);
        if(!greater)return;
        for(int i=0;i<4;i++){
            double g=i*Math.PI/2+phase,dist=r*1.48;
            blackSphere(x+Math.cos(g)*dist,y+height+.03,z+Math.sin(g)*dist,Math.max(.12,r*.47),a,14,7);
        }
        paleRing(x,y+height,z,r*2.15,r*.18,a);
        paleRing(x,y+height+r*.80,z,r*1.17,r*.12,a*.78);
        paleRing(x,y+height-r*.80,z,r*1.17,r*.12,a*.78);
    }
    private void dimensionRing(double x,double y,double z,double r,double rotation,boolean vertical,double a){
        int n=40,c=color(0x100B1C,a),edge=color(0x3F344B,a*.86);
        for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,q=(i+1)*Math.PI*2/n,w=r*.075;
            double[] A=dimensionPoint(x,y,z,r-w,g,rotation,vertical),B=dimensionPoint(x,y,z,r+w,g,rotation,vertical);
            double[] C=dimensionPoint(x,y,z,r+w,q,rotation,vertical),D=dimensionPoint(x,y,z,r-w,q,rotation,vertical);
            quad(GlowMesh.SOLID,FULL,A,B,C,D,0,1,c,edge,edge,c);
        }
    }
    private static double[] dimensionPoint(double x,double y,double z,double r,double g,double rotation,boolean vertical){
        double u=r*Math.cos(g),v=r*Math.sin(g);
        return vertical?p(x+Math.cos(rotation)*u,y+v,z+Math.sin(rotation)*u):p(x+u*Math.cos(rotation)-v*Math.sin(rotation),y+u*.12,z+u*Math.sin(rotation)+v*Math.cos(rotation));
    }
    private void dimensionVoid(double x,double y,double z,double radius,double a){
        blackSphere(x,y,z,radius,Math.min(1,a*1.2),24,12);
        dimensionRing(x,y,z,radius*2.9,clock*.10,false,a);
        dimensionRing(x,y,z,radius*2.9,-clock*.085,true,a);
        // Two black rotating rings with a narrow dark-violet visible edge under shaders.
        for(int ring=0;ring<2;ring++)for(int i=0;i<40;i++){
            double g=i*Math.PI*2/40,q=(i+1)*Math.PI*2/40,turn=ring==0?clock*.10:-clock*.085,r=radius*3.1;
            beam(LINE,dimensionPoint(x,y,z,r,g,turn,ring==1),dimensionPoint(x,y,z,r,q,turn,ring==1),.042,0xA24CBB,a*.52,a*.45);
        }
    }
    /** A geometric gravity-lens approximation: wide, bent semi-transparent bands
     * of compressed space with a near-black center. No terrain displacement. */
    private void narakuSpace(double x,double y,double z,double extent,double a){
        if(a<.01)return;
        // Broad space-lensing arcs lead into an accelerating stream of visual-only stones/dust.
        // Each particle shrinks and disappears at the singularity; no real terrain is removed.
        for(int i=0;i<many(18);i++){
            double u=(clock*.032+rnd(i,91))%1,angle=i*2.399963+u*u*8.5;
            double d=extent*Math.pow(1-u,2.05),py=y+.32+2.8*Math.sin(Math.PI*u);
            double px=x+Math.cos(angle)*d,pz=z+Math.sin(angle)*d,size=(.06+.14*rnd(i,92))*(1-.75*u);
            double opacity=a*smooth(u/.08)*smooth((1-u)/.11);
            if(i%3==0)boulder(px,py,pz,size,clock*.12+i,opacity*.88);
            else dot(px,py,pz,size*1.16,size*.78,i%2==0?0xB85BD3:0xE34A90,opacity*.65);
            double back=Math.max(0,u-.045),gd=i*2.399963+back*back*8.5,dd=extent*Math.pow(1-back,2.05);
            beam(STREAK,p(x+Math.cos(gd)*dd,y+.32+2.8*Math.sin(Math.PI*back),z+Math.sin(gd)*dd),p(px,py,pz),.07,i%2==0?0xB354CE:0xAD325B,opacity*.22,opacity*.75);
        }
        for(int i=0;i<many(13);i++){
            double angle=i*2.399963+clock*.035;
            for(int j=0;j<20;j++){
                double u=j/20.0,v=(j+1)/20.0;
                double d0=extent*(1-.88*u),d1=extent*(1-.88*v),g0=angle+u*u*4.4,g1=angle+v*v*4.4;
                double y0=y+.18+1.7*Math.sin(Math.PI*u),y1=y+.18+1.7*Math.sin(Math.PI*v);
                double w0=.14+.28*Math.sin(Math.PI*u),w1=.14+.28*Math.sin(Math.PI*v),f=a*.22*Math.sin(Math.PI*u),f1=a*.22*Math.sin(Math.PI*v);
                int c0=color(0x261026,f*1.8),c1=color(0x61254E,f1*1.6);
                quad(GlowMesh.SOLID,FULL,p(x+Math.cos(g0)*(d0-w0),y0,z+Math.sin(g0)*(d0-w0)),p(x+Math.cos(g0)*(d0+w0),y0,z+Math.sin(g0)*(d0+w0)),
                    p(x+Math.cos(g1)*(d1+w1),y1,z+Math.sin(g1)*(d1+w1)),p(x+Math.cos(g1)*(d1-w1),y1,z+Math.sin(g1)*(d1-w1)),0,1,c0,c0,c1,c1);
            }
        }
    }
    private void frostSpire(double x,double y,double z,double width,double height,double a,int n){
        if(height<.025||a<.01)return;
        double[][] base=new double[6][],mid=new double[6][];
        double turn=rnd(n,51)*6.283;
        for(int i=0;i<6;i++){
            double g=turn+i*Math.PI/3;
            base[i]=p(x+Math.cos(g)*width*.72,y,z+Math.sin(g)*width*.72);
            mid[i]=p(x+Math.cos(g)*width,y+height*.55,z+Math.sin(g)*width);
        }
        double[] tip=p(x+Math.cos(turn)*width*.38,y+height,z+Math.sin(turn)*width*.38);
        int[] rgb={0x75B9DE,0xC5EEFF,0x5A94BC,0x9CD7EC,0x6EABD1,0xE5F6FF};
        for(int i=0;i<6;i++){int j=(i+1)%6,c=color(rgb[i],a),b=color(mix(rgb[i],0xFFFFFF,.23),a),white=color(0xE9F9FF,a);
            quad(GlowMesh.SOLID,FULL,base[i],mid[i],mid[j],base[j],0,1,c,b,b,c);
            quad(GlowMesh.SOLID,FULL,mid[i],tip,tip,mid[j],0,1,b,white,white,b);
        }
    }
    /** Frozen surfaces are positioned from a bounded client-world snapshot, never real block edits. */
    public void frostFace(double x,double y,double z,int face,double a){
        if(a<=.01)return;
        double e=.012,lo=-e,hi=1+e;
        int c=color(0xA3D9ED,a*.86),b=color(0xE1F4FF,a*.86);
        double[] p0,p1,p2,p3;
        switch(face){
            case 0->{p0=p(x+lo,y+hi,z+lo);p1=p(x+lo,y+hi,z+hi);p2=p(x+hi,y+hi,z+hi);p3=p(x+hi,y+hi,z+lo);}
            case 1->{p0=p(x+lo,y,z+lo);p1=p(x+lo,y+hi,z+lo);p2=p(x+lo,y+hi,z+hi);p3=p(x+lo,y,z+hi);}
            case 2->{p0=p(x+hi,y,z+hi);p1=p(x+hi,y+hi,z+hi);p2=p(x+hi,y+hi,z+lo);p3=p(x+hi,y,z+lo);}
            case 3->{p0=p(x+hi,y,z+lo);p1=p(x+hi,y+hi,z+lo);p2=p(x+lo,y+hi,z+lo);p3=p(x+lo,y,z+lo);}
            default->{p0=p(x+lo,y,z+hi);p1=p(x+lo,y+hi,z+hi);p2=p(x+hi,y+hi,z+hi);p3=p(x+hi,y,z+hi);}
        }
        quad(GlowMesh.SOLID,FULL,p0,p1,p2,p3,0,1,c,b,b,c);
    }
    private void iceSeal(double x,double y,double z,double dx,double dz,double radius,double a){
        for(int i=0;i<32;i++){
            double g=i*Math.PI/16,h=(i+1)*Math.PI/16;
            beam(LINE,p(x-dz*Math.cos(g)*radius,y+Math.sin(g)*radius,z+dx*Math.cos(g)*radius),
                p(x-dz*Math.cos(h)*radius,y+Math.sin(h)*radius,z+dx*Math.cos(h)*radius),.045,0xE7FAFF,a,a);
        }
        for(int i=0;i<6;i++){
            double g=i*Math.PI/3,h=g+Math.PI*2/3;
            beam(LINE,p(x-dz*Math.cos(g)*radius*.79,y+Math.sin(g)*radius*.79,z+dx*Math.cos(g)*radius*.79),
                p(x-dz*Math.cos(h)*radius*.79,y+Math.sin(h)*radius*.79,z+dx*Math.cos(h)*radius*.79),.035,0xA1DFFF,a*.9,a*.9);
        }
    }
    private void mineSeal(double x,double y,double z,double a){
        prismRing(x,y+.04,z,1.30,.09,a);
        ring(x,y+.07,z,.97,.045,0xF3FAFF,a);
        for(int i=0;i<6;i++){
            double g=i*Math.PI/3,h=g+Math.PI*2/3;
            beam(LINE,p(x+Math.cos(g)*.96,y+.08,z+Math.sin(g)*.96),p(x+Math.cos(h)*.96,y+.08,z+Math.sin(h)*.96),
                .045,0xFFFFFF,a,a);
            dot(x+Math.cos(g)*1.15,y+.1,z+Math.sin(g)*1.15,.075,.075,0xFFFFFF,a*.9);
        }
    }
    private void iceMine(Page page,int phase,double q,double fade,double ax,double ay,double az,double dx,double dz,double x,double y,double z,double radius){
        double hx=ax+dx*.82-dz*.49,hy=ay+1.36,hz=az+dz*.82+dx*.49;
        if(page==Page.MAGIC_MINE){
            if(phase==0){
                mineSeal(ax,ay,az,fade);
                if(t>=CrossReverieAttackProfiles.SUPER_MINE_HOLD){
                    double a=fade*smooth((t-CrossReverieAttackProfiles.SUPER_MINE_HOLD+1)/6);
                    for(int i=0;i<5;i++){
                        double g=i*2.399963+clock*.025;
                        double r=2.2+.4*rnd(i,44);
                        mineSeal(ax+Math.cos(g)*r,ay,az+Math.sin(g)*r,a*.45);
                    }
                }
                return;
            }
            if(phase==2){
                double a=Math.min(1,(t+1)/8)*Math.min(1,(life-t)/10);
                mineSeal(x,y,z,a);
                blackSphere(x,y+.22,z,.16,a,10,5);
                dot(x,y+.22,z,.10,.10,0xFFFFFF,a*.85);
                return;
            }
            double r=Math.max(1,radius)*out3(t/7);
            if(!calm&&t<10)solidNovaDome(x,y+.035,z,r,r*.62,1);
            prismRing(x,y+.07,z,Math.max(.05,r),.09,fade);
            embers(x,y,z,r,1.2,fade,0xDCEEFF,0xFFFFFF);return;
        }
        if(phase==0){
            if(!pngSeals)iceSeal(hx,hy,hz,dx,dz,page==Page.CROSS_BLIZZARD?1.8:.68,fade);
            if(!pngSeals&&page==Page.FREEZE_ZONE&&t>=CrossReverieAttackProfiles.FREEZIA_HOLD_TICKS-12)
                for(int i=0;i<6;i++){double g=i*Math.PI/3;ring(ax+Math.cos(g)*4,ay+6,az+Math.sin(g)*4,1.7,.075,0xD4F4FF,fade);}
            return;
        }
        if(page==Page.FREEZE_ZONE){
            if(phase==2){
                double u=safe(q),px=hx+(x-hx)*u,py=hy+(y-hy)*u,pz=hz+(z-hz)*u;
                double[] P=p(px,py,pz),D=unit(p(x-hx,y-hy,z-hz));
                darkTube(add(P,D,-.6),add(P,D,.5),.2,0,6,0x7FD4FF,0xE8FBFF,fade);
                beam(STREAK,P,add(P,D,-2),.25,0x8DDCFF,fade*.8,0);
                dot(px,py,pz,.45,.45,0xDFFFFF,fade*.6);
            }else{
                for(int i=0;i<5;i++){double g=i*2.399963;dot(x+Math.cos(g)*.8*out3(t/8),y+.3+t*.04,z+Math.sin(g)*.8*out3(t/8),.1,.23,0xE7FFFF,fade);}
            }
            return;
        }
        if(phase!=3)return;
        double front=Math.max(.15,radius)*safe(t/20),tail=1-safe((t-75)/25);
        if(t<24){
            double waveA=fade*(calm?.35:1);
            for(int i=0;i<16;i++){
                double a=-Math.PI/4+i*Math.PI/32,b=a+Math.PI/32;
                double vx=dx*Math.cos(a)-dz*Math.sin(a),vz=dz*Math.cos(a)+dx*Math.sin(a);
                double wx=dx*Math.cos(b)-dz*Math.sin(b),wz=dz*Math.cos(b)+dx*Math.sin(b);
                double h=(1.5+2.1*rnd(i,8))*smooth(t/4);
                double[] A=p(x+vx*front,y+.04,z+vz*front),B=p(x+wx*front,y+.04,z+wz*front),
                    C=p(x+wx*front*.93,y+h,z+wz*front*.93),D=p(x+vx*front*.93,y+h,z+vz*front*.93);
                int c=color(0x98D8FD,waveA),d=color(0xF4FCFF,waveA);
                if(!calm)quad(GlowMesh.SOLID,FULL,A,B,C,D,0,1,c,c,d,d);
                beam(LINE,D,C,.18,0xFFFFFF,waveA,waveA);
            }
        }
        for(int i=0;i<many(36);i++){
            double g=(rnd(i,22)-.5)*Math.PI/2,dist=radius*Math.sqrt(rnd(i,42));
            if(dist>front)continue;
            double vx=dx*Math.cos(g)-dz*Math.sin(g),vz=dz*Math.cos(g)+dx*Math.sin(g);
            frostSpire(x+vx*dist,y-.03,z+vz*dist,.22+.46*rnd(i,85),(.7+2.3*rnd(i,33))*smooth((front-dist)/2),tail*.94,i);
        }
    }
    private void ordinary(Page page,int phase,double q,double fade,double ax,double ay,double az,double dx,double dz,double x,double y,double z,double radius){
        if(page==Page.MAGIC_MINE||page==Page.FREEZE_ZONE||page==Page.CROSS_BLIZZARD){iceMine(page,phase,q,fade,ax,ay,az,dx,dz,x,y,z,radius);return;}
        int rgb=hue(page),dark=deep(page),bright=core(page);
        double hx=ax+dx*.82-dz*.49,hy=ay+1.36,hz=az+dz*.82+dx*.49,s=smooth(q);
        if(phase==0){
            // Spell-specific hand anticipation, all driven by the same cue clock as the pose.
            double full=smooth(t/Math.max(1,page.chargeTicks));
            double a=fade*.88;
            switch(page){
                case ABSOLUTE_ZERO -> {
                    for(int i=0;i<5;i++){double g=i*6.283/5+clock*.025,r=.55+full*.6;
                        beam(STREAK,p(hx+Math.cos(g)*r,hy-.44,hz+Math.sin(g)*r),p(hx+Math.cos(g)*r*.6,hy+.8+full*.55,hz+Math.sin(g)*r*.6),.12,rgb,a*.8,a*.35);}
                    pulse(ax,ay+.05,az,.7+full*1.6,.065,a*.40,rgb,bright);
                }
                case FLARE_BURST -> {
                    plume(hx,hy-.65,hz,.6+full*.48,.75+full*1.05,17,a,rgb,dark,bright);
                    ribbons(hx,hy-.55,hz,.7+full,1.6,4,.85,a,rgb,bright);
                }
                case SHINING_LANCE -> {
                    double[] F=p(dx,0,dz),H=p(hx,hy,hz),A=add(H,F,-.5-.3*full),B=add(H,F,.6+1.3*full);
                    dust(A,B,a*(1-.6*full),0xFFC93C);
                    shiningLance(A,B,.04+.10*full,a*(.3+.7*full));
                    if(staffHeld){
                        double[] S0=p(ax+dx*.3-dz*.42,ay+.15,az+dz*.3+dx*.42),S1=p(ax+dx*.3-dz*.42,ay+2.05,az+dz*.3+dx*.42);
                        cylinder(S0,S1,.09,0xFFE9A0,a*.4*full,10);
                        beam(STREAK,S0,S1,.3,0xFF9A1E,a*.35*full,a*.35*full);
                        thread(v->{double g=v*18-clock*.4;return p(S0[0]+Math.cos(g)*.14,S0[1]+1.9*v,S0[2]+Math.sin(g)*.14);},v->a*full*.8,36,.03,0xFFC93C);
                    }
                }
                case DARKNESS_LANCE -> {
                    double[] F=p(dx,0,dz),H=p(ax+dx*.82+dz*.49,hy,az+dz*.82-dx*.49),A=add(H,F,-.5-.3*full),B=add(H,F,.6+1.3*full);
                    dust(A,B,a*(1-.6*full),0xC04BFF);
                    darknessLance(A,B,.04+.10*full,a*(.3+.7*full));
                }
                case DARK_PRESS -> {
                    darkPressArray(hx,hy,hz,1.2,.38+full*.17,clock*.045,a,t>=CrossReverieAttackProfiles.DARK_PRESS_GREATER_HOLD);
                }
                case NARAKU -> dimensionVoid(hx,hy+.35,hz,.24+.38*full,a);
                default -> {}
            }
            return;
        }
        if(phase==2){
            switch(page){
                case SHINING_LANCE -> lanceFlight(p(hx,hy,hz),p(x,y,z),q,fade,true);
                case DARKNESS_LANCE -> lanceFlight(p(ax+dx*.82+dz*.49,hy,az+dz*.82-dx*.49),p(x,y,z),q,fade,false);
                case ABSOLUTE_ZERO -> {
                    if(radius>=16){
                        snowfall(x,y,z,radius,fade);
                        for(int i=0;i<many(28);i++){
                            double g=i*2.399963,d=radius*Math.sqrt(rnd(i,77)),drop=(q*1.65+rnd(i,79))%1;
                            double sx=x+Math.cos(g)*d,sz=z+Math.sin(g)*d,sy=y+8*(1-drop);
                            frostSpire(sx,sy-.4,sz,.08,.55,fade*.55,i);
                        }
                    }
                }
                case DARK_PRESS -> {
                    double h=5.8*(1-s)+.45,r=(radius>=3?1.45:.65)-.14*s;
                    darkPressArray(x,y,z,h,r,clock*.055,fade,radius>=3);
                    for(int i=0;i<(radius>=3?4:1);i++){
                        double g=i*Math.PI/2+clock*.055,d=r*1.7;
                        beam(STREAK,p(x+Math.cos(g)*d,y+h,z+Math.sin(g)*d),p(x+Math.cos(g)*d*.70,y+.07,z+Math.sin(g)*d*.70),.06,0xE2CFB0,fade*.45,fade*.12);
                    }
                }
                case NARAKU -> {
                    double r=.20+2.75*smooth(q*2),a=Math.min(1,smooth(t/6));
                    dimensionVoid(x,y+1.55,z,r,a);
                    narakuSpace(x,y,z,Math.max(4,12*(1-.24*s)),a);
                }
                default -> {}
            }
            return;
        }
        if(phase!=3)return;
        double b=out3(t/8),a=fade;
        switch(page){
            case ABSOLUTE_ZERO -> {
                boolean wide=radius>=16;
                double max=wide?16:Math.max(3,radius),rr=max*safe(t/(wide?32:12));
                double frozen=fade*ease(t/7),spikeGrowth=out3(t/10);
                for(int j=0;j<many(wide?42:12);j++){
                    double angle=j*2.3999632,dist=max*(.22+.72*rnd(j,81));
                    if(dist>rr)continue;
                    double h=(wide?.9:1.1)+(wide?3.8:1.4)*rnd(j,82);
                    frostSpire(x+Math.cos(angle)*dist,y-.05,z+Math.sin(angle)*dist,.22+.47*rnd(j,83),h*spikeGrowth,frozen*.89,j);
                }
                if(wide)snowfall(x,y,z,max,fade);
                if(wide&&t<42)for(int i=0;i<many(24);i++){
                    double g=i*2.399963,d=max*Math.sqrt(rnd(i,77)),drop=(t*.07+rnd(i,79))%1;
                    frostSpire(x+Math.cos(g)*d,y+7.2*(1-drop),z+Math.sin(g)*d,.07,.42,a*.70,i);
                }
                if(t<22)flat(GlowMesh.LIGHT,DOT,x,y+.025,z,rr,0x99DFFF,a*.20);
            }
            case FLARE_BURST -> {
                double rr=7*safe(t/8);plume(x,y,z,rr,2.7+rr*.35,42,a,rgb,dark,bright);
                ball(x,y+.45,z,rr*.7,rgb,a*.66,a*.45,a*.016,clock*.021);
                pulse(x,y+.08,z,rr,.22,a*.85,rgb,bright);embers(x,y,z,7,5,a,rgb,bright);
            }
            case SHINING_LANCE -> {
                // Beam endpoint is the actual server contact, never a guessed extended range.
                double envelope=1-smooth((t-6)/20);
                double[] T=p(x,y,z),D=unit(sub(T,p(hx,hy,hz)));
                shiningLance(add(T,D,-2.6),add(T,D,.4),.16,a*envelope);
                ring(x,y+.1,z,2.6*b,.14,0xFFC93C,a*.7);
                dot(x,y,z,1.6*b,1.2*b,0xFFF2B0,a*.7*envelope);
            }
            case DARKNESS_LANCE -> {
                double envelope=1-smooth((t-4)/11);
                double[] T=p(x,y,z),D=unit(sub(T,p(ax+dx*.82+dz*.49,hy,az+dz*.82-dx*.49)));
                darknessLance(add(T,D,-2.6),add(T,D,.4),.16,a*envelope);
                plume(x,y-.15,z,1.5*b,2.3*b,19,a*.68,0xC02BD8,0x5A0F8A,0xFFFFFF);
            }
            case DARK_PRESS -> {
                double r=Math.max(.10,(radius>=3?1.2:.65)*(1-s));
                darkPressArray(x,y,z,.19,r,clock*.045,a,radius>=3);
                ring(x,y+.035,z,3.0*b,.08,0xF2E0AE,a*.40);
            }
            case NARAKU -> {dimensionVoid(x,y+1.55,z,Math.max(.08,2.95*(1-s)),a);narakuSpace(x,y,z,Math.max(.4,8*(1-s)),a);}
            default -> {}
        }
    }
    /** Opaque twinkling white star with no trail. */
    private void novaPoint(double x,double y,double z,double age,double a){
        if(a<.01)return;
        double dist=Math.sqrt((x-camX)*(x-camX)+(y-camY)*(y-camY)+(z-camZ)*(z-camZ)),k=Math.max(1,Math.min(3,dist/6));
        double tw=.7+.3*Math.sin(age*.5),r=.16*k*(.92+.08*tw);
        double[] C=p(x,y,z),U=p(rx,ry,rz),W=p(ux,uy,uz);
        int w=color(0xFFFFFF,a);
        double spin=age*.03;
        for(int i=0;i<8;i++){
            double g=spin+i*Math.PI/4,len=(i%2==0?.62:.34)*tw*k,wid=(i%2==0?.07:.045)*k;
            double[] tip=planePoint(C,U,W,g,len),l=planePoint(C,U,W,g+Math.PI/2,wid),rr=planePoint(C,U,W,g-Math.PI/2,wid);
            quad(GlowMesh.SOLID,FULL,C,l,tip,rr,0,1,w,w,w,w);
        }
        disc(C,U,W,r,0xFFFFFF,a,14);
        dot(x,y,z,r*4,r*4,0xE8F4FF,a*tw*.55);
        double s=.95*tw*k;
        beam(LINE,add(C,U,-s),add(C,U,s),.03*k,0xFFFFFF,a*tw*.8,a*tw*.8);
        beam(LINE,add(C,W,-s),add(C,W,s),.03*k,0xFFFFFF,a*tw*.8,a*tw*.8);
    }
    /** A filled upper hemisphere. Fully opaque during the main explosion, a smooth 5-tick
     * entrance and 24-tick fade. The solid mesh is rendered with alpha blending separately
     * from all additive effects. Reduced-flash mode does not draw this opaque mass at all. */
    private void solidNovaDome(double x,double y,double z,double r,double h,double a){
        if(r<=.05||a<=.004)return;
        int n=Math.max(32,many(76)),rows=Math.max(12,n/3);
        for(int j=0;j<rows;j++){
            double f=(Math.PI*.5)*j/rows,g=(Math.PI*.5)*(j+1)/rows;
            double low=r*Math.cos(f),high=r*Math.cos(g),y0=y+h*Math.sin(f),y1=y+h*Math.sin(g);
            int c0=color(0xFFFFFF,a),c1=color(0xFFFFFF,a);
            for(int i=0;i<n;i++){
                double q=i*6.283185307/n,t=(i+1)*6.283185307/n;
                quad(GlowMesh.SOLID,FULL,p(x+Math.cos(q)*high,y1,z+Math.sin(q)*high),
                    p(x+Math.cos(q)*low,y0,z+Math.sin(q)*low),
                    p(x+Math.cos(t)*low,y0,z+Math.sin(t)*low),
                    p(x+Math.cos(t)*high,y1,z+Math.sin(t)*high),0,1,c1,c0,c0,c1);
            }
        }
    }
    /** Subtle diffraction around the outside of the opaque mass using the same
     * full-bright emissive pipeline. Sparse, pastel bands, not a rainbow ball. */
    private void novaCorona(double x,double y,double z,double r,double h,double w,double a){
        if(a<.01)return;
        int n=Math.max(24,many(70));
        for(int row=0;row<3;row++){
            double lat=.08+row*.36,rr=r*Math.cos(lat),yy=y+h*Math.sin(lat);
            int tint=row==0?0xD5ECFF:row==1?0xF4CEF3:0xFFF2D5;
            int c=color(tint,a*(1-row*.12)),edge=color(tint,0);
            for(int i=0;i<n;i++){
                double q=i*6.2831853/n,g=(i+1)*6.2831853/n;
                quad(GlowMesh.SOLID,FULL,p(x+Math.cos(q)*(rr+w),yy+w,z+Math.sin(q)*(rr+w)),
                    p(x+Math.cos(q)*rr,yy,z+Math.sin(q)*rr),p(x+Math.cos(g)*rr,yy,z+Math.sin(g)*rr),
                    p(x+Math.cos(g)*(rr+w),yy+w,z+Math.sin(g)*(rr+w)),0,1,edge,c,c,edge);
            }
        }
    }
    /** Abyssal Throne visual toggles and nearby enemies, filled by the live renderer. */
    boolean throneSpace=false,throneSky=true,throneChasm=true,throneMeteors=true,throneShadow=true,throneChains=true,throneShatter=true;
    double[][] throneVictims=new double[0][];
    public static double throneSkyHeight(double r){return r*.6;}
    private static final double[] FLAT={60,188,8};
    private void solid(double[] a,double[] b,double[] c,double[] d,int rgb,double al){int k=color(rgb,al);quad(GlowMesh.SOLID,FULL,a,b,c,d,0,1,k,k,k,k);}
    private double[] domeAt(double x,double y,double z,double r,double lat,double lon){return p(x+Math.cos(lon)*Math.cos(lat)*r,y+Math.sin(lat)*r,z+Math.sin(lon)*Math.cos(lat)*r);}
    private void throneScene(int phase,double age,int ticks,double radius,double ax,double ay,double az,double fx,double fz,double x,double y,double z){
        double[] H=unit(p(fx,0,fz)),R=p(-H[2],0,H[0]),U=p(0,1,0);
        double k=calm?.5:1;
        if(phase==0){
            double q=smooth(age/72),a=k*smooth((age+1)/6);
            double[] g=p(ax+H[0]*.5-H[2]*.4,ay+2.6,az+H[2]*.5+H[0]*.4);
            dot(g[0],g[1],g[2],.4+.8*q,.4+.8*q,0xFF1030,a*.8);
            ring(ax,ay+.08,az,1+5*q,.12,0xE0102A,a*.8);
            for(int i=0;i<many(24);i++){double s=(age*.04+rnd(i,3))%1,an=i*2.4+age*.05,d=(1+4*q)*(1-s*.6);dot(ax+Math.cos(an)*d,ay+s*3,az+Math.sin(an)*d,.06,.06,0xFF3040,a);}
            return;
        }
        double r=Math.max(8,Math.min(64,radius>0?radius:48));
        if(phase==3){
            if(!throneShatter)return;
            double s=safe(age/Math.max(1,life)),al=1-smooth((s-.35)/.65);
            int n=28,rows=9;
            for(int j=0;j<rows;j++)for(int i=0;i<n;i++){
                int id=j*n+i;
                double l0=Math.PI*.5*j/rows,l1=Math.PI*.5*(j+1)/rows,o0=Math.PI*2*i/n,o1=Math.PI*2*(i+1)/n;
                double[] A=domeAt(x,y,z,r,l0,o0),B=domeAt(x,y,z,r,l1,o0),C=domeAt(x,y,z,r,l1,o1),D=domeAt(x,y,z,r,l0,o1);
                double[] M=lerp(A,C,.5);
                double fall=s*s*(18+20*rnd(id,7)),out=s*(4+8*rnd(id,8)),sh=1-.6*s;
                double[] dir=unit(sub(M,p(x,y,z))),off=p(dir[0]*out,-fall,dir[2]*out);
                double tw=s*(2+4*rnd(id,9));
                double[] a2=add(add(M,sub(A,M),sh),off,1),b2=add(add(M,sub(B,M),sh*Math.cos(tw)),off,1),c2=add(add(M,sub(C,M),sh),off,1);
                solid(a2,b2,c2,c2,mix(0x5A0010,0xFF6070,rnd(id,5)*.5),al*.85);
                beam(LINE,a2,b2,.08,0xFFD0D8,k*al*.7,k*al*.7);
                if((i+j)%2==0){double[] d2=add(add(M,sub(D,M),sh*.8),off,1.3);solid(a2,c2,d2,d2,0x2A0008,al*.7);}
            }
            double fl=(1-smooth(age/8))*k;
            ring(x,y+.2,z,r*(.9+.2*s),.6,0xFF8090,fl);
            return;
        }
        double T=age*CrossReverieAttackProfiles.THRONE_DURATION/Math.max(1,ticks);
        if(throneSpace&&T>=CrossReverieAttackProfiles.THRONE_SPACE&&T<CrossReverieAttackProfiles.THRONE_VERDICT){
            spaceClimax(safe((T-CrossReverieAttackProfiles.THRONE_SPACE)/(CrossReverieAttackProfiles.THRONE_VERDICT-CrossReverieAttackProfiles.THRONE_SPACE)),k);
            return;
        }
        double close=smooth(T/CrossReverieAttackProfiles.THRONE_CLOSED);
        if(throneSky){
            int n=32,rows=10;
            double reach=Math.PI*.5*close;
            for(int j=0;j<rows&&!pngSeals;j++){
                double l0=Math.PI*.5*j/rows;if(l0>=reach)break;
                double l1=Math.min(reach,Math.PI*.5*(j+1)/rows);
                int c0=color(mix(0x70000F,0x140004,Math.sqrt(l0/1.57)),1),c1=color(mix(0x70000F,0x140004,Math.sqrt(l1/1.57)),1);
                for(int i=0;i<n;i++){
                    double o0=Math.PI*2*i/n,o1=Math.PI*2*(i+1)/n;
                    quad(GlowMesh.SOLID,FLAT,domeAt(x,y-1,z,r,l0,o0),domeAt(x,y-1,z,r,l1,o0),domeAt(x,y-1,z,r,l1,o1),domeAt(x,y-1,z,r,l0,o1),0,1,c0,c1,c1,c0);
                }
            }
            if(close<1){double[] e=domeAt(x,y-1,z,r,reach,0);ring(x,e[1],z,Math.cos(reach)*r,.8,0xFF2040,k);}
            // Black sun and eclipse.
            double sun=smooth((T-20)/20);
            if(sun>0){
                double[] S=add(p(x,y+r*.42,z),H,r*.72),N=unit(sub(p(x,y,z),S)),SU=planeSide(N),SV=unit(cross3(N,SU));
                double sr=r*.11*sun;
                int m=32;
                for(int i=0;i<m;i++){
                    double g=i*Math.PI*2/m,h=(i+1)*Math.PI*2/m;
                    double f0=1.5+.35*Math.sin(g*7+clock*.1),f1=1.5+.35*Math.sin(h*7+clock*.1);
                    int in=color(0xFFB080,k*sun),o=color(0xFF1020,0);
                    quad(GlowMesh.LIGHT,FULL,planePoint(S,SU,SV,g,sr*.98),planePoint(S,SU,SV,g,sr*f0),planePoint(S,SU,SV,h,sr*f1),planePoint(S,SU,SV,h,sr*.98),0,1,in,o,o,in);
                    beam(LINE,planePoint(S,SU,SV,g,sr*1.02),planePoint(S,SU,SV,h,sr*1.02),sr*.05,0xFFE0C0,k*sun,k*sun);
                }
                disc(add(S,N,.2),SU,SV,sr,0x000000,1,32);
            }
        }
        if(throneChasm){
            double grow=smooth((T-10)/50);
            if(grow>0){
                for(int i=0;i<10;i++){
                    double an=i*Math.PI/5+.3,len=r*.92*grow;
                    double[] last=p(x+Math.cos(an)*2,y+.06,z+Math.sin(an)*2);
                    for(int j=1;j<=8;j++){
                        double d=2+len*j/8,wob=an+(rnd(i,j+40)-.5)*.25;
                        double[] nx=p(x+Math.cos(wob)*d,y+.06,z+Math.sin(wob)*d);
                        double[] dd=unit(sub(nx,last)),sd=p(-dd[2],0,dd[0]);
                        double w0=(1.6-1.3*(j-1)/8)*grow,w1=(1.6-1.3*j/8)*grow;
                        solid(add(last,sd,-w0),add(last,sd,w0),add(nx,sd,w1),add(nx,sd,-w1),0x050002,.95);
                        double[] up=p(0,.03,0);
                        beam(LINE,add(add(last,sd,-w0),up,1),add(add(nx,sd,-w1),up,1),.12,0xFF1A30,k*.8,k*.8);
                        beam(LINE,add(add(last,sd,w0),up,1),add(add(nx,sd,w1),up,1),.12,0xFF1A30,k*.8,k*.8);
                        beam(LINE,add(last,up,1),add(nx,up,1),w0*.35,0xC00020,k*.5,k*.5);
                        last=nx;
                    }
                }
                flat(GlowMesh.SOLID,SHADE,x,y+.04,z,r*.95*grow,0x100004,.45);
            }
        }
        if(throneShadow){
            double rise=smooth((T-CrossReverieAttackProfiles.THRONE_SHADOW)/25);
            if(rise>0)demonShadow(add(p(x,y,z),H,-r*.5),R,U,r*.33,rise);
        }
        if(throneMeteors&&T>40){
            double a=k*smooth((T-40)/15);
            for(int i=0;i<many(28);i++){
                double s=(age*.025+rnd(i,60))%1,an=rnd(i,61)*6.283,d=r*(.15+.7*rnd(i,62));
                double[] top=p(x+Math.cos(an)*d,y+r*.7,z+Math.sin(an)*d),bot=add(p(top[0],y,top[2]),R,r*.25);
                double[] hd=lerp(top,bot,s),tl=lerp(top,bot,Math.max(0,s-.18));
                boolean star=i%3==0;
                beam(STREAK,tl,hd,star?.25:.7,star?0xFFE0E0:0xFF5020,0,a);
                dot(hd[0],hd[1],hd[2],star?.5:1.3,star?.5:1.3,star?0xFFFFFF:0xFFB060,a);
            }
        }
        if(throneChains&&T>=CrossReverieAttackProfiles.THRONE_LOCK&&T<CrossReverieAttackProfiles.THRONE_VERDICT){
            double come=smooth((T-CrossReverieAttackProfiles.THRONE_LOCK)/12),fade=1;
            for(double[] v:throneVictims){
                double h=v[4],w=Math.max(.8,v[3]);
                for(int c=0;c<4;c++){
                    double an=c*Math.PI/2+.4;
                    double[] base=p(v[0]+Math.cos(an)*w*2.5,Math.max(v[1]+h+6,y+r*.5),v[2]+Math.sin(an)*w*2.5),top=p(v[0],v[1]+h*(.5+.1*c),v[2]);
                    double[] end=lerp(base,top,come);
                    for(int s=0;s<6;s++){
                        double[] p0=lerp(base,end,s/6.0),p1=lerp(base,end,(s+.8)/6.0);
                        double[] sd=p(-Math.sin(an)*.07,0,Math.cos(an)*.07);
                        solid(add(p0,sd,-1),add(p0,sd,1),add(p1,sd,1),add(p1,sd,-1),0x000000,fade);
                    }
                    beam(LINE,base,end,.16,0xFF1030,k*fade*.7,k*fade*.9);
                }
            }
        }
        double verdict=smooth((T-CrossReverieAttackProfiles.THRONE_VERDICT+2)/2)*(1-smooth((T-CrossReverieAttackProfiles.THRONE_VERDICT)/14));
        if(verdict>0)ring(x,y+.3,z,r*safe((T-CrossReverieAttackProfiles.THRONE_VERDICT+2)/14),1.2,0xFF2040,k*verdict);
    }
    /** kind 0 home world, 1 banded gas giant, 2 ringed giant, 3 rocky, 4 ice. */
    private void planet(double[] C,double r,int rgb,double dark,int n,int rows,int kind){
        double[] Rr=p(rx,ry,rz),Uu=p(ux,uy,uz),Fw=unit(cross3(Uu,Rr));
        double[] L=unit(add(add(add(p(0,0,0),Rr,-.6),Uu,.5),Fw,-.6));
        double tilt=kind==2?.35:.18,ct=Math.cos(tilt),st=Math.sin(tilt);
        double[] A=unit(add(add(p(0,0,0),Uu,ct),Rr,st)),B=unit(cross3(A,Fw)),D=unit(cross3(A,B));
        double spin=clock*.01+kind;
        for(int j=0;j<rows;j++)for(int i=0;i<n;i++){
            double f=Math.PI*(j/(double)rows-.5),g=Math.PI*((j+1)/(double)rows-.5),u=i*Math.PI*2/n,v=(i+1)*Math.PI*2/n;
            double[] la={f,g,g,f},lo={u,u,v,v};
            int[] c=new int[4];double[][] P=new double[4][];
            for(int q=0;q<4;q++){
                double cl=Math.cos(la[q]),sl=Math.sin(la[q]),co=Math.cos(lo[q]),so=Math.sin(lo[q]);
                double[] d=add(add(add(p(0,0,0),B,cl*co),A,sl),D,cl*so);P[q]=add(C,d,r);
                double lit=.12+.88*Math.max(0,d[0]*L[0]+d[1]*L[1]+d[2]*L[2]);
                double ang=lo[q]+spin;
                double nz=.5+.25*Math.sin(ang*3+sl*5)+.25*Math.sin(ang*7-sl*9+1.3);
                int base;
                if(kind==0){
                    base=mix(0x0E2E78,0x2A78D8,nz);
                    if(nz>.56&&Math.abs(sl)<.75)base=mix(0x2E7A3A,0xA08A50,(nz-.56)*2);
                    if(Math.abs(sl)>.82)base=0xF0F6FF;
                    double cloud=Math.sin(ang*4+sl*11)*.5+.5;
                    if(cloud>.8)base=mix(base,0xFFFFFF,(cloud-.8)*3);
                }else if(kind==1||kind==2){
                    double band=.5+.5*Math.sin(sl*14+.6*Math.sin(ang*2));
                    base=mix(mix(rgb,0x301808,.45),mix(rgb,0xFFF0D0,.55),band);
                    if(kind==1&&Math.abs(sl+.3)<.12&&Math.cos(ang)>.85)base=0xB0402A;
                }else if(kind==3)base=mix(mix(rgb,0x000000,.35),mix(rgb,0xFFFFFF,.25),nz);
                else base=mix(rgb,0xFFFFFF,nz*.6);
                double facing=-(d[0]*Fw[0]+d[1]*Fw[1]+d[2]*Fw[2]);
                int shaded=mix(0x000000,base,lit);
                double rim=safe(1-facing/.45);
                shaded=mix(shaded,mix(rgb,0xC0E0FF,.6),rim*.45*lit);
                double edge=dark*2.4-1.2+sl*.3+.15*Math.sin(ang*9+sl*7);
                double cover=safe((edge+facing*.5)*4);
                c[q]=color(mix(shaded,mix(0x120004,0xC00020,Math.sin(Math.PI*cover)),cover),1);
            }
            quad(GlowMesh.SOLID,FLAT,P[0],P[1],P[2],P[3],0,1,c[0],c[1],c[2],c[3]);
        }
        // Atmosphere rim.
        double glow=1-dark;
        int halo=mix(rgb,0xB8DCFF,.55),segs=Math.max(16,n);
        for(int i=0;i<segs;i++){
            double g0=i*Math.PI*2/segs,g1=(i+1)*Math.PI*2/segs;
            int in=color(mix(0x900018,halo,glow),.28),o=color(halo,0);
            double[] H0=add(C,Fw,-r*.3);
            double[] I0=planePoint(H0,Rr,Uu,g0,r*.95),I1=planePoint(H0,Rr,Uu,g1,r*.95),O0=planePoint(H0,Rr,Uu,g0,r*1.12),O1=planePoint(H0,Rr,Uu,g1,r*1.12);
            quad(GlowMesh.LIGHT,FULL,I0,O0,O1,I1,0,1,in,o,o,in);
        }
        if(kind==2){
            double[] RA=unit(add(add(p(0,0,0),Uu,.9),Fw,-.35)),RB=unit(cross3(RA,Fw)),RD=unit(cross3(RA,RB));
            double[] rad={1.35,1.6,1.68,2.05};
            for(int b=0;b<3;b+=2)for(int i=0;i<32;i++){
                double g0=i*Math.PI/16,g1=(i+1)*Math.PI/16;
                int col=color(mix(mix(b==0?0xE8D0A0:0xB89868,0x000000,.2),0x120004,dark),.8);
                quad(GlowMesh.SOLID,FLAT,planePoint(C,RB,RD,g0,r*rad[b]),planePoint(C,RB,RD,g0,r*rad[b+1]),planePoint(C,RB,RD,g1,r*rad[b+1]),planePoint(C,RB,RD,g1,r*rad[b]),0,1,col,col,col,col);
            }
        }
    }
    /** Cutscene-only space: darkness swallows the planet, then the others, then space itself. */
    private void spaceClimax(double s,double k){
        double[] E=p(camX,camY,camZ),Rr=p(rx,ry,rz),Uu=p(ux,uy,uz),Fw=unit(cross3(Uu,Rr));
        double fill=smooth((s-.6)/.3);
        int sky=mix(0x03040C,0x1C0006,fill);
        for(int j=0;j<8;j++)for(int i=0;i<16;i++){
            double f=Math.PI*(j/8.0-.5),g=Math.PI*((j+1)/8.0-.5),u=i*Math.PI/8,v=(i+1)*Math.PI/8;
            solid(domeAt(E[0],E[1],E[2],60,f,u),domeAt(E[0],E[1],E[2],60,g,u),domeAt(E[0],E[1],E[2],60,g,v),domeAt(E[0],E[1],E[2],60,f,v),sky,1);
        }
        for(int i=0;i<many(160);i++){
            double[] st=add(add(add(E,Fw,50),Rr,(rnd(i,1)-.5)*90),Uu,(rnd(i,2)-.5)*60);
            double z=.12+.15*rnd(i,3);
            dot(st[0],st[1],st[2],z,z,mix(0xFFFFFF,0xFF2030,fill),k*.9);
        }
        double back=smooth(s/.8),dist=14+26*back;
        double[] home=add(E,Fw,dist);
        planet(home,6,0x2A6AC8,smooth(s/.35),32,18,0);
        int[] cols={0xC87A40,0xD8C080,0x80C0A0,0xA080C0};
        double[][] at={{-15,5,8},{16,-4,10},{-11,-9,14},{12,9,16}};
        for(int i=0;i<4;i++){
            double[] P=add(add(add(home,Rr,at[i][0]),Uu,at[i][1]),Fw,at[i][2]);
            double d=smooth((s-.3-i*.07)/.2);
            planet(P,i==1?3.0:2.5+i*.3,cols[i],d,i<2?20:14,i<2?12:8,i+1);
            if(d>0&&d<1)for(int m=0;m<10;m++){double[] Q=lerp(home,P,(m/10.0+s*6)%1*Math.min(1,d*2));Q=add(add(Q,Uu,(rnd(m,i+90)-.5)*2.5),Fw,(rnd(m,i+95)-.5)*2.5);dot(Q[0],Q[1],Q[2],.9,.9,0x900018,k*.6);}
        }
        double white=smooth((s-.85)/.15);
        if(white>0){double[] W=add(E,Fw,4);dot(W[0],W[1],W[2],8*white,8*white,0xFFFFFF,k*white);}
    }
    /** Giant horned, winged demon lord silhouette. */
    private void demonShadow(double[] O,double[] R,double[] U,double s,double rise){
        double[] B=add(O,U,-s*(1-rise)*.8);
        java.util.function.BiFunction<Double,Double,double[]> P=(u,v)->add(add(B,R,u*s),U,v*s);
        int c=0x060003;double al=.92*rise;
        java.util.function.Consumer<double[]> Q=q->solid(P.apply(q[0],q[1]),P.apply(q[2],q[3]),P.apply(q[4],q[5]),P.apply(q[6],q[7]),c,al);
        Q.accept(new double[]{-.16,0,.16,0,.09,.45,-.09,.45});
        Q.accept(new double[]{-.09,.45,.09,.45,.15,.7,-.15,.7});
        Q.accept(new double[]{-.05,.7,.05,.7,.045,.82,-.045,.82});
        double flap=.03*Math.sin(clock*.08);
        for(int sg=-1;sg<=1;sg+=2){
            Q.accept(new double[]{sg*.03,.8,sg*.05,.79,sg*.11,.9,sg*.09,.91});
            Q.accept(new double[]{sg*.09,.91,sg*.11,.9,sg*.1,1.0,sg*.1,1.0});
            Q.accept(new double[]{sg*.13,.7,sg*.17,.68,sg*.24,.42,sg*.2,.42});
            double[] root=P.apply(sg*.1,.66),tip=P.apply(sg*.55,.95+flap);
            double[] prev=tip;
            solid(root,tip,P.apply(sg*.5,.7+flap),P.apply(sg*.12,.5),c,al);
            for(int i=0;i<4;i++){
                double[] e=P.apply(sg*(.55-.1*i),.62-.12*i+flap);
                solid(P.apply(sg*.2,.75),prev,e,e,c,al);
                beam(LINE,P.apply(sg*.12,.68),e,s*.004,0xC00020,rise*.35,rise*.2);
                prev=e;
            }
            beam(LINE,root,tip,s*.008,0xFF1030,rise*.6,rise*.6);
            double[] eye=P.apply(sg*.02,.765);
            dot(eye[0],eye[1],eye[2],s*.018,s*.01,0xFF2040,rise);
        }
    }
    public void draw(Page page,int phase,int nonce,double age,int ticks,double radius,
                     double ax,double ay,double az,double fx0,double fz0,double x,double y,double z){
        if(page==null||page==Page.FLIGHT||phase==1||!Double.isFinite(age)||age<0||ticks<=0)return;
        int duration=visualLife(page,phase,ticks);
        if(age>=duration)return;
        t=age;clock=age;life=duration;seed=nonce;drawing=page;
        int rgb=hue(page),dark=deep(page),bright=core(page);
        double q=safe(age/ticks),fade=alpha(age,duration,phase==3?1.5:4,phase==3?20:5);
        double held=phase==0?CrossReverieAttackProfiles.cappedHold(page,age,radius):age;
        double cap=radius;
        if(phase==0&&(page==Page.SHINING_LANCE||page==Page.DARK_ARC_SEEK))radius=0;
        if(phase==0&&pngSeals)holdTier(page,held,ax,ay,az,fx0,fz0);
        if(phase==0&&page==Page.SHINING_LANCE){
            Page form=CrossReverieAttackProfiles.lanceForm(page,(long)held);
            if(form==Page.ANNIHILATION_SPHERE){annihilationScene(0,age-CrossReverieAttackProfiles.LANCE_ANNIHILATION_HOLD+20,ticks,radius,ax,ay,az,fx0,fz0,x,y,z);return;}
            if(form==Page.DARKNESS_LANCE){
                double[] F0=unit(p(fx0,0,fz0)),H=p(ax+F0[0]*.82+F0[2]*.49,ay+1.36,az+F0[2]*.82-F0[0]*.49);
                double full=smooth((age-CrossReverieAttackProfiles.LANCE_DARK_HOLD)/15),a=calm?.5:1;
                double[] A=add(H,F0,-.5-.3*full),B=add(H,F0,.6+1.3*full);
                dust(A,B,a*(1-.6*full),0xC04BFF);darknessLance(A,B,.06+.08*full,a);return;
            }
        }
        if(CrossReverieAttackProfiles.darkFamily(page)){darkFamilyScene(page,phase,age,ticks,cap,ax,ay,az,fx0,fz0,x,y,z);return;}
        if(phase==0&&pngSeals&&(page==Page.ABSOLUTE_ZERO||page==Page.FREEZE_ZONE&&closeIce)){
            iceAura(ax,ay,az,age);
            double[] F0=unit(p(fx0,0,fz0)),S=add(palm(ax,ay,az,F0[0],F0[2]),F0,.6);
            double k=smooth((age-6)/6)*(calm?.5:1);
            dot(S[0],S[1],S[2],1.0,1.0,0x30D0FF,k*.45);
            return;
        }
        if(page==Page.ABSOLUTE_ZERO&&phase!=0&&radius<16&&pngSeals){encaseScene(phase,age,ax,ay,az,fx0,fz0,x,y,z);return;}
        if(page==Page.ABYSSAL_THRONE){throneScene(phase,age,ticks,radius,ax,ay,az,fx0,fz0,x,y,z);return;}
        if(page==Page.FLARE_BURST){flareScene(phase,age,ticks,radius,ax,ay,az,fx0,fz0,x,y,z);return;}
        if(page==Page.CROSS_BLIZZARD){blizzardScene(phase,age,ticks,radius,ax,ay,az,fx0,fz0,x,y,z);return;}
        if(page==Page.ANNIHILATION_SPHERE){annihilationScene(phase,age,ticks,radius,ax,ay,az,fx0,fz0,x,y,z);return;}
        if(page==Page.APOCALYPSE_ABYSS){apocalypseScene(phase,age,ticks,radius,ax,ay,az,fx0,fz0,x,y,z);return;}
        if(page==Page.LIGHTNING_BULLET){
            double scale=calm?.45:1,sx=ax+fx0*.82-fz0*.48,sy=ay+1.42,sz=az+fz0*.82+fx0*.48;
            if(phase==0){
                if(age>=CrossReverieAttackProfiles.MATOI_HOLD_TICKS){draw(Page.MATOI_IZUNA,phase,nonce,age-CrossReverieAttackProfiles.MATOI_HOLD_TICKS,ticks,radius,ax,ay,az,fx0,fz0,x,y,z);return;}
                double a=scale*Math.min(1,(age+1)/3),r=.24+.18*smooth(age/10);
                dot(sx,sy,sz,r*2,r*2,0xF083D8,a*.45);dot(sx,sy,sz,r*.55,r*.55,0xFFF8FF,a);
            }else if(phase==2){
                double u=safe((age+.45)/ticks),px=sx+(x-sx)*u,py=sy+(y-sy)*u,pz=sz+(z-sz)*u;
                double dx=x-sx,dy=y-sy,dz=z-sz,len=Math.max(.01,Math.sqrt(dx*dx+dy*dy+dz*dz));
                double trail=Math.min(3.8,len*u),a=scale*(.9-.20*u);
                double[] A=p(px-dx/len*trail,py-dy/len*trail,pz-dz/len*trail),B=p(px,py,pz);
                beam(STREAK,A,B,.78,0xF260D2,a*.72,a*.18);beam(STREAK,A,B,.34,0xFFD2F4,a,a*.80);beam(STREAK,A,B,.14,0xFFFFFF,a,a);
                double[] tip=p(px+dx/len*.42,py+dy/len*.42,pz+dz/len*.42);
                beam(STREAK,B,tip,.22,0xFFF8FF,a,a*.4);
                dot(px,py,pz,.28,.28,0xFFFFFF,a*.88);
            }else if(phase==3){
                double a=scale*(1-smooth(age/11)),r=.25+1.3*out3(age/6);
                dot(x,y,z,r,r,0xFFD1F3,a*.58);dot(x,y,z,r*.4,r*.4,0xFFFFFF,a);
                for(int i=0;i<many(7);i++){double g=i*2.399963+rnd(i,4),h=(rnd(i,2)-.5)*r;beam(STREAK,p(x,y,z),p(x+Math.cos(g)*r,y+h,z+Math.sin(g)*r),.095,0xFFE5A9,a,a*.12);}
            }
            return;
        }
        if(page==Page.AERO_SHREDDER){
            double a=(calm?.5:1)*Math.min(1,(age+1)/5);
            if(phase==0){
                double r=.5+3.1*smooth(age/21),cx=ax+fx0*.8,cy=ay+2.65,cz=az+fz0*.8;
                ring(cx,cy,cz,r,.12,0xD7FBA7,a);ring(cx,cy+.035,cz,r*.85,.045,0xF5FFF0,a);ring(cx,cy+.065,cz,r*.70,.085,0x8CCB58,a*.75);
                for(int i=0;i<5;i++){double g=i*6.2831853/5+age*.025,h=g+Math.PI*.8;beam(LINE,p(cx+Math.cos(g)*r*.69,cy+.08,cz+Math.sin(g)*r*.69),p(cx+Math.cos(h)*r*.69,cy+.08,cz+Math.sin(h)*r*.69),.065,0xF5FFE3,a,a);}
                for(int i=0;i<10;i++){double g=i*6.2831853/10-age*.025;beam(LINE,p(cx+Math.cos(g)*r*.87,cy+.04,cz+Math.sin(g)*r*.87),p(cx+Math.cos(g)*r*.96,cy+.04,cz+Math.sin(g)*r*.96),.04,0xF4FFCC,a,a);}
            }else if(phase==2||phase==3){
                double r=Math.min(10,Math.max(2,radius)),fadeWind=phase==2?a*smooth((age+1)/6):a*(1-smooth(age/24));
                for(int i=0;i<many(7);i++){
                    final double g=i*2.399963+age*.23,d=r*(.50+.46*rnd(i,4)),h=1.0+3.6*rnd(i,15),lift=phase==3?age*.07:0;
                    thread(q0->{double angle=g+q0*4.7,rr=d*(.90+.10*Math.sin(q0*8+g));return p(x+Math.cos(angle)*rr,y+.25+h*Math.sin(Math.PI*q0)+lift,z+Math.sin(angle)*rr);},q0->fadeWind*Math.sin(Math.PI*q0),28,.36+d*.036,0xBDD654);
                    thread(q0->{double angle=g+q0*4.7,rr=d*(.90+.10*Math.sin(q0*8+g));return p(x+Math.cos(angle)*rr,y+.32+h*Math.sin(Math.PI*q0)+lift,z+Math.sin(angle)*rr);},q0->fadeWind*.84*Math.sin(Math.PI*q0),28,.10+d*.012,0xF7FFCC);
                }
                if(phase==2)ring(x,y+.11,z,r,.11,0xC1DA69,fadeWind*.48);
            }
            return;
        }
        if(fade<=.003&&!page.rapid())return;
        if(page==Page.MATOI_IZUNA){
            double scale=calm?.38:1,opacity=scale*Math.min(1,(age+1)/4);
            if(phase==0){
                double r=.55+5.0*smooth(age/19),sx=ax+fx0*.78-fz0*.38,sy=ay+2.72,sz=az+fz0*.78+fx0*.38;
                lightningSigil(sx,sy,sz,r,opacity);
                lightningSigil(sx,sy+.23,sz,r*.86,opacity*.78);
                ring(sx,sy+.48,sz,r*.62,.12,0xFFA4FF,opacity*.88);
                dot(sx,sy-.08,sz,r*.52,.32,0xE9A4FF,opacity*.50);
                for(int i=0;i<Math.max(3,many(10));i++){
                    double g=i*2.399963+age*.09;
                    lightning(p(sx,sy-.75,sz),p(sx+Math.cos(g)*r*.91,sy+.09,sz+Math.sin(g)*r*.91),20+i*19,.09,opacity*.90);
                }
            }else if(phase==2){
                double u=smooth(age/CrossReverieAttackProfiles.MATOI_WRAP_TICKS),sx=ax+fx0*.9-fz0*.38,sy=ay+1.95,sz=az+fz0*.9+fx0*.38;
                if(age<CrossReverieAttackProfiles.MATOI_WRAP_TICKS){
                    for(int i=0;i<Math.max(3,many(8));i++){
                        double g=i*2.399963+clock*.18,d=.40+i*.12;
                        lightning(p(sx,sy,sz),p(sx+(x-sx)*u+Math.cos(g)*d,sy+(y+1.15-sy)*u+Math.sin(g)*d,sz+(z-sz)*u+Math.sin(g)*d),99+i*23,.11,opacity);
                    }
                }else{
                    double r=1.45+Math.min(2.6,radius*.55),high=5.8+Math.min(4,radius*.55);
                    double in=smooth((age-CrossReverieAttackProfiles.MATOI_WRAP_TICKS+1)/4),a=opacity*in;
                    for(int i=0;i<Math.max(4,many(16));i++){
                        double g=i*2.399963+clock*.04,d=r*(.72+.35*rnd(i,84));
                        lightning(p(x+Math.cos(g)*d,y+high,z+Math.sin(g)*d),p(x+Math.cos(g+2.1)*d*.67,y+.1,z+Math.sin(g+2.1)*d*.67),150+i*23,.13,a);
                    }
                    ring(x,y+.16,z,r*1.1,.19,0xC762FF,a*.50);
                    dot(x,y+high*.44,z,r*.9,high*.52,0xD988FF,a*.38);
                }
            }else if(phase==3){
                double swell=smooth((age+1)/6),decay=1-smooth((age-25)/Math.max(10,ticks-25)),a=scale*swell*decay;
                double r=(2.20+Math.min(2.15,radius*.45))*swell,high=34*swell;
                if(!calm)matoiColumn(x,y+.06,z,r,high,swell*decay);
                pillarColor(x,y,z,high,r*.78,a*.94,0xDA8CFF,0x7F25FF,0xFFF9FF);
                for(int i=0;i<Math.max(3,many(12));i++){
                    double g=i*2.399963+clock*.045,d=r*(1.08+.25*rnd(i,84));
                    lightning(p(x+Math.cos(g)*d,y+high*.96,z+Math.sin(g)*d),p(x+Math.cos(g+1.5)*d,y+.12,z+Math.sin(g+1.5)*d),250+i*23,.14,a*.92);
                }
                ring(x,y+.12,z,r*1.23,.23,0xEAB3FF,a*.83);
                dot(x,y+.76,z,r*1.8,r*.8,0xF3B6FF,a*.58);
            }
            return;
        }
        if(page==Page.HEAVENS_FALL){
            if(phase==2){
                double[] F0=unit(p(fx0,0,fz0)),S=stoneSeal(ax,ay,az,F0[0],F0[2]),R=p(-F0[2],0,F0[0]),up=p(0,1,0);
                double rise=safe(age/2),u=safe((age-2)/Math.max(1,ticks-2));
                double[] T=p(x,y,z),D=unit(sub(T,S));
                for(int i=0;i<5;i++){
                    double g=i*1.2566+rnd(i,3),lag=i*.06,v=safe(u*1.25-lag);
                    double[] from=planePoint(S,R,up,g,1.8-1.2*rise);
                    double[] at=lerp(from,planePoint(T,R,up,g,.35),v);
                    blackRock(at[0],at[1],at[2],(i==0?.6:.38)+.1*rnd(i,17),age*.6+i,1,i);
                    if(v>0)beam(STREAK,at,add(at,D,-1.6),.25,0xFF3FA8,(calm?.5:1)*.5,0);
                }
            }else if(phase==3){
                double end=1-safe(age/duration);
                for(int i=0;i<9;i++){
                    double g=i*2.399963+rnd(i,60),d=(1-end)*(.8+rnd(i,30));
                    blackRock(x+Math.cos(g)*d,y+Math.sin(age*.38)*(.4+rnd(i,9)),z+Math.sin(g)*d,.10+.16*rnd(i,20),age*.42+i,end,i);
                }
                dot(x,y,z,.9,.9,0xFF3FA8,(calm?.5:1)*end*.5);
            }
            return;
        }
        if(page==Page.DARK_BULLET){
            // Fast independent pellet, deliberately not a big black hole or a cinematic.
            // The aim target and phase time came from the native server trace.
            if(phase==2){
                double sx=ax+fx0*.82-fz0*.49,sy=ay+1.36,sz=az+fz0*.82+fx0*.49;
                double u=safe(q),px=sx+(x-sx)*u,py=sy+(y-sy)*u,pz=sz+(z-sz)*u;
                double dx=x-sx,dy=y-sy,dz=z-sz,len=Math.max(.01,Math.sqrt(dx*dx+dy*dy+dz*dz));
                double tail=Math.min(.8,len*u);
                if(u<.45){double flash=1-u/.45;dot(sx,sy,sz,.24,.24,0xFF477D,flash*.95);dot(sx,sy,sz,.10,.10,0xFFF2F4,flash);}
                blackSphere(px,py,pz,.13,1,10,5);
                // Dark swirl rings from the approved still. Distinct from Dark Press accretion rings.
                ring(px,py,pz,.22,.028,0x2A1020,0.92);
                ring(px,py+.01,pz,.30,.022,0x6A1838,0.70);
                ring(px,py-.01,pz,.18,.018,0x12080E,0.85);
                dot(px,py,pz,.08,.08,0x050308,.55);
                if(tail>.02)beam(STREAK,p(px-dx/len*tail,py-dy/len*tail,pz-dz/len*tail),p(px,py,pz),.045,0x3A1024,.04,.28);
            }else if(phase==3){
                double end=1-safe(age/duration),r=.12+.30*out3(age/4);
                dot(x,y,z,r,r,0xDB4876,end*.65);
                for(int i=0;i<5;i++){
                    double angle=i*2.399963+rnd(i,54),dist=.14+.42*(1-end);
                    dot(x+Math.cos(angle)*dist,y+(.2-rnd(i,14))*.45,z+Math.sin(angle)*dist,.045,.06,0xFF9AB2,end*.7);
                }
            }
            return;
        }
        if(!page.grand){ordinary(page,phase,q,fade,ax,ay,az,fx0,fz0,x,y,z,radius);return;}
        if(phase==0){
            if(page==Page.WHITE_NOVA){
                double hx=ax+fx0*.82-fz0*.40,hy=ay+1.52,hz=az+fz0*.82+fx0*.40;
                novaPoint(hx,hy,hz,age,fade*smooth((q-.42)/.35));
                return;
            }
            // Actor-first staging: streams curl toward one point above the outstretched hand,
            // no enormous face-level geometry before the approved sigil has been read.
            double s=smooth(q),hx=ax+fx0*1.0,hy=ay+2.25,hz=az+fz0*1.0;
            double r=(page==Page.WHITE_NOVA?4.5:page==Page.ANNIHILATION_SPHERE?3.4:3.0)*s;
            ribbons(hx,ay+.12,hz,Math.max(.2,r),2.6+1.3*s,6,.85,fade*.73,rgb,bright);
            plume(ax,ay+.04,az,1.6+2.2*s,.7+1.8*s,32,fade*.58,rgb,dark,bright);
            double orb=.15+.48*s;
            dot(hx,hy,hz,orb*3,orb*2.5,dark,fade*.6);
            ball(hx,hy,hz,orb,rgb,.8*fade,.66*fade,.035*fade,clock*.015);
            dot(hx,hy,hz,orb*.75,orb*.75,bright,fade*.8);
            if(q>.55) pulse(ax,ay+.08,az,1.5+r*.8,.07,fade*.45,rgb,bright);
            return;
        }
        if(phase==2){
            switch(page){
                case WHITE_NOVA -> {
                    // Exact requested silhouette: one tiny, twinkling white orb.
                    // Radius is fixed to a small fraction of a block. No tail, streak, column,
                    // ribbons or floor rings during the fall; visual weight is reserved for impact.
                    double[] path=CrossReverieAttackProfiles.whiteNovaPath(age,ticks,ax+fx0*.82-fz0*.40,ay+1.52,az+fz0*.82+fx0*.40,x,y,z);
                    novaPoint(path[0],path[1],path[2],age,1);
                }
                case ANNIHILATION_SPHERE -> {
                    double h=.65+12*(1-q),r=focusedOrb(age,ticks);
                    ball(x,y+h,z,r,rgb,fade*.85,fade*.78,fade*.035,clock*.024);
                    ball(x,y+h,z,r*.72,dark,fade*.7,fade*.48,fade*.02,-clock*.032);
                    dot(x,y+h,z,r*.9,r*.9,dark,fade*.55);
                    ribbons(x,y+h-r,z,r*1.35,r*2.5,6,.60,fade*.79,rgb,bright);
                    pulse(x,y+.07,z,r*1.6,.10,fade*.5,rgb,bright);
                }
                case INFINITY_DETONATION -> {
                    double rr=1+7*(1-smooth(q));
                    ribbons(x,y+.15,z,rr,5+3*q,7,.75,fade*.90,rgb,bright);
                    plume(x,y,z,rr,2+4*q,36,fade*.65,rgb,dark,bright);
                    ball(x,y+1.2,z,.5+2.2*smooth(q),rgb,fade*.7,fade*.65,fade*.04,clock*.025);
                    pulse(x,y+.06,z,rr,.10,fade*.55,rgb,bright);
                }
                default -> {}
            }
            return;
        }
        if(phase!=3)return;
        switch(page){
            case WHITE_NOVA -> {
                // One huge solid white mass with a restrained prismatic fringe.
                double max=Math.max(.6,Math.min(64,radius)),front=Math.max(.6,whiteFront(age,max));
                double shrink=1-smooth((age-40)/40),dome=front*shrink;
                double strength=fade*(1-smooth((age-36)/40));
                if(!calm&&dome>.1)solidNovaDome(x,y+.09,z,dome,dome*.79,1);
                if(dome>.3){
                    if(!calm)novaCorona(x,y+.1,z,dome*1.01,dome*.79,Math.max(.06,dome*.02),strength*.3);
                    prismRing(x,y+.24,z,dome*1.01,Math.max(.20,dome*.02),strength*.8);
                    for(int i=0;i<many(14);i++){
                        double g=i*6.283/many(14)+rnd(i,77)*.15,d=dome*1.02,l=dome*(.06+.07*rnd(i,78));
                        int tint=i%3==0?0xF5C7E8:i%3==1?0xB7E5FF:0xFFFFD5;
                        beam(STREAK,p(x+Math.cos(g)*d,y+dome*.05,z+Math.sin(g)*d),
                            p(x+Math.cos(g)*(d+l),y+dome*.07+l*.3,z+Math.sin(g)*(d+l)),Math.max(.10,dome*.008),tint,strength*.4,0);
                    }
                }
                double flash=smooth(age/3)*(1-smooth(age/14))*(calm?.12:.35);
                dot(x,y+2,z,max*.25*out3(age/8),Math.max(.2,max*.06*out3(age/8)),0xFFFFFF,flash);
            }
            case ANNIHILATION_SPHERE -> {
                // Large VISUAL burst with focused damage: dark inward collapse before a
                // transient violet plasma shell. No extra targets or area damage.
                double collapse=1-smooth(age/10),open=out3(age/9),fade2=fade*(1-.7*smooth((age-22)/34));
                ball(x,y+1.9,z,Math.max(.12,3.2*collapse),dark,fade*.95,fade*.80,fade*.06,-clock*.06);
                ball(x,y+1.7,z,Math.max(.15,5.8*open*(1-.35*smooth((age-20)/36))),rgb,fade2*.9,fade2*.65,fade2*.018,age*.014);
                ribbons(x,y+.1,z,Math.max(.3,5.2*open),8.4,6,.72,fade2*.86,rgb,bright);
                pillarColor(x,y,z,22*open,.65*open,fade2*.85,rgb,dark,bright);
                plume(x,y+.05,z,4.8*open,3.4*open,42,fade2*.72,rgb,dark,bright);
                pulse(x,y+.15,z,6.5*out3(age/14),.24,fade2*.68,rgb,bright);
                dot(x,y+1.7,z,4*collapse,2.1*collapse,bright,fade*.62*collapse);
                embers(x,y,z,7.5,6,fade2,rgb,bright);
            }
            case INFINITY_DETONATION -> {
                for(int i=0;i<3;i++){
                    double local=age-i*8;if(local<0||local>42)continue;
                    double a=alpha(local,42,1,17)*fade,rr=16.0*(i+1)/3*out3(local/9);
                    if(rr<.1)continue;
                    plume(x,y,z,rr,2.4+rr*.32,38,a*.75,rgb,dark,bright);
                    pulse(x,y+.14+i*.13,z,rr,.22+rr*.012,a,rgb,bright);
                    if(local<20)ball(x,y+.3,z,rr*.79,rgb,a*.55,a*.52,a*.010,age*.009+i*.1);
                }
                pillarColor(x,y,z,22,1.2,fade*.65,rgb,dark,bright);
                embers(x,y,z,16,12,fade,rgb,bright);
            }
            default -> {}
        }
    }
}


