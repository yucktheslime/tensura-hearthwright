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
    double[] comboBeamEndpoint;
    double comboEyeHeight=1.62;
    private static double safe(double x){return Double.isFinite(x)?Math.max(0,Math.min(1,x)):0;}
    private static double smooth(double x){x=safe(x);return x*x*(3-2*x);}
    private static double out3(double x){x=1-safe(x);return 1-x*x*x;}
    public static double whiteFront(double seconds,double radius){return Math.max(.6,Math.min(64,radius))*safe(seconds/24.0);}
    public static double focusedOrb(double time,double duration){return 3.7-2.8*smooth(time/Math.max(1,duration));}
    public static int visualLife(Page page,int phase,int ticks){
        return phase==3&&page==Page.GRAVITY_ABYSS?Math.max(ticks,44):phase==3&&page.grand?Math.max(ticks,page==Page.WHITE_NOVA?84:page==Page.ANNIHILATION_SPHERE?56:page==Page.APOCALYPSE_ABYSS?64:64):phase==3&&page==Page.SHINING_LANCE?Math.max(ticks,32):phase==3&&(page==Page.ABSOLUTE_ZERO||page==Page.CROSS_BLIZZARD)?Math.max(ticks,100):ticks;
    }
    private int hue(Page p){return switch(p){case WHITE_NOVA,SHINING_LANCE->0xC6E7FF;case DARK_ARC_SEEK->0xBA74FF;case BLACK_HOLE_ARROW,GRAVITY_ABYSS->0x8550DD;case ABSOLUTE_ZERO->0x8EDFFF;case FLARE_BURST,INFINITY_DETONATION->FIRE;case DARKNESS_LANCE->0xCE57B5;case ANNIHILATION_SPHERE->AMETHYST;case DARK_PRESS->0xAC75FF;case NARAKU->0x649FCB;case APOCALYPSE_ABYSS->0xDD69F4;default->ICE;};}
    private int deep(Page p){return switch(p){case WHITE_NOVA,SHINING_LANCE->0x728EDC;case DARK_ARC_SEEK,BLACK_HOLE_ARROW,GRAVITY_ABYSS,ANNIHILATION_SPHERE,DARK_PRESS->VOID;case ABSOLUTE_ZERO->0x246FAA;case FLARE_BURST,INFINITY_DETONATION->CRIMSON;case DARKNESS_LANCE->0x420C54;case NARAKU->0x163C70;case APOCALYPSE_ABYSS->0x6720A9;default->COLD;};}
    private int core(Page p){return switch(p){case WHITE_NOVA,SHINING_LANCE->0xEDF8FF;case ABSOLUTE_ZERO->0xEDFAFF;case DARK_ARC_SEEK,BLACK_HOLE_ARROW,GRAVITY_ABYSS,ANNIHILATION_SPHERE,DARK_PRESS->VIOLET_LIGHT;case NARAKU->0xBBF1F5;case DARKNESS_LANCE->0xF1AFE6;default->PALE;};}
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
    /** Opaque dark ellipse and concentric three-dimensional rim, viewed from the caster.
     * Original abstract runes and bow geometry (no source show sprites or exact seals). */
    private void multiplexPortal(double x,double y,double z,double fx,double fz,double r,double a){
        if(r<.05||a<.005)return;
        double h=r*1.25,ux=-fz,uz=fx;int n=40,c=color(0x08040F,a);
        for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,k=(i+1)*Math.PI*2/n;
            double[] A=p(x+ux*Math.cos(g)*r,y+Math.sin(g)*h,z+uz*Math.cos(g)*r),B=p(x+ux*Math.cos(k)*r,y+Math.sin(k)*h,z+uz*Math.cos(k)*r);
            quad(GlowMesh.SOLID,FULL,p(x,y,z),A,B,p(x,y,z),0,1,c,c,c,c);
            beam(LINE,A,B,.16,0x7B53D8,a*.9,a*.9);beam(LINE,A,B,.055,0xE8B8FF,a,a);
            double rr=1.22;double[] C=p(x+ux*Math.cos(g)*r*rr,y+Math.sin(g)*h*rr,z+uz*Math.cos(g)*r*rr),D=p(x+ux*Math.cos(k)*r*rr,y+Math.sin(k)*h*rr,z+uz*Math.cos(k)*r*rr);
            beam(LINE,C,D,.055,0xAE50E4,a*.72,a*.72);
            if(i%4==0){double[] E=p(x+ux*Math.cos(g)*r*1.43,y+Math.sin(g)*h*1.43,z+uz*Math.cos(g)*r*1.43);beam(LINE,C,E,.06,0xC75BE2,a*.88,a*.45);}
        }
    }
    private void multiplexBow(double x,double y,double z,double fx,double fz,double r,double a){
        if(a<.005)return;
        int n=24;double[] last=null;
        for(int i=0;i<=n;i++){
            double q=i/(double)n,g=Math.sin(Math.PI*q),d=(.10+.75*g)*r;
            double[] at=p(x+fx*d,y+(q-.5)*2.1*r,z+fz*d);
            if(last!=null){
                double w=.10+.05*g;
                int c=color(0x17091F,a);
                quad(GlowMesh.SOLID,FULL,p(last[0]-fz*w,last[1],last[2]+fx*w),p(last[0]+fz*w,last[1],last[2]-fx*w),p(at[0]+fz*w,at[1],at[2]-fx*w),p(at[0]-fz*w,at[1],at[2]+fx*w),0,1,c,c,c,c);
                beam(LINE,last,at,.09,0xBB3FBD,a*.8,a*.8);
            }
            last=at;
        }
        double[] top=p(x+fx*r*.10,y+1.05*r,z+fz*r*.10),bottom=p(x+fx*r*.10,y-1.05*r,z+fz*r*.10);
        double[] draw=p(x-fx*r*.30,y,z-fz*r*.30);
        beam(LINE,top,draw,.035,0xF1ABFF,a*.72,a*.72);beam(LINE,draw,bottom,.035,0xF1ABFF,a*.72,a*.72);
    }
    private void multiplexArrow(double x,double y,double z,double fx,double fz,double a){
        double[] tail=p(x-fx*1.15,y,z-fz*1.15),tip=p(x+fx*.48,y,z+fz*.48);
        beam(LINE,tail,tip,.19,0x5C165F,a*.86,a*.85);beam(LINE,tail,tip,.065,0xF17DD4,a,a);
        for(int i=0;i<4;i++){double g=i*Math.PI*.5;double ry=Math.sin(g)*.28,side=Math.cos(g)*.28;beam(LINE,tip,p(x-fx*.16-fz*side,y+ry,z-fz*.16+fx*side),.085,0xE45EC5,a,a*.75);}
    }
    private void multiplexScene(int phase,double age,int ticks,double radius,double ax,double ay,double az,double fx,double fz,double x,double y,double z){
        double a=calm?.52:1,px=ax+fx*.9-fz*.38,py=ay+1.72,pz=az+fz*.9+fx*.38;
        if(phase==0){double g=smooth(age/10);multiplexBow(px,py,pz,fx,fz,1.3+g,a*g);apocalypseSeal(px,ay+3.2,pz,1.2+2.6*g,a*g*.74,age*.018);return;}
        if(phase==2){
            double open=smooth(age/12),bowFade=1-smooth((age-18)/10),vortex=smooth((age-4)/10),arrow=safe((age-20)/16),portal=smooth((age-36)/12);
            if(bowFade>.01)multiplexBow(px,py,pz,fx,fz,1.8,a*open*bowFade);
            if(age<40)apocalypseSeal(px,ay+3.1,pz,3.3*open,a*bowFade,age*.022);
            // Hollow spiral opens first, not a solid sphere. Arrow moves on the one authoritative cast cue.
            if(age<50){
                double r=2.2*vortex*(1-.5*portal);
                for(int i=0;i<6;i++){final double g=i*Math.PI/3+age*.11;final double rr=r;
                    thread(u->{double v=g+u*5.1,d=rr*(1-.65*u);return p(x+Math.cos(v)*d,y+1.8+Math.sin(u*Math.PI)*1.4,z+Math.sin(v)*d);},u->a*vortex*Math.sin(Math.PI*u),26,.16,0xB742A6);
                }
                ring(x,y+1.8,z,Math.max(.14,r*.45),.09,0xEC74D6,a*vortex*.75);
                if(age>=18){apocalypseSeal(x,y+.08,z,Math.max(.2,3.1*vortex),a*.75,age*.025);double sx=px+(x-px)*arrow,sy=py+(y+1.8-py)*arrow,sz=pz+(z-pz)*arrow;multiplexArrow(sx,sy,sz,fx,fz,a*(1-smooth((age-36)/5)));}
            }
            if(portal>.01){
                double r=3.4*portal;double h=2.9;
                multiplexPortal(x,y+h,z,fx,fz,r,a*portal);
                apocalypseSeal(x,y+.1,z,Math.max(.2,Math.min(8,radius))*portal,a*.65*portal,-age*.014);
                // Broad black/magenta eroding tendrils emerge from the combined aperture.
                double attack=smooth((age-46)/8),pulse=.75+.25*Math.sin(age*.22);
                for(int i=0;i<many(15);i++){final double g=i*2.399963+age*.046;final double rr=Math.max(1,Math.min(8,radius));final double aa=attack*a*pulse;
                    thread(u->{double turn=g+u*2.8,dist=rr*(1-.87*u);return p(x+Math.cos(turn)*dist,y+.2+3.8*Math.sin(Math.PI*u),z+Math.sin(turn)*dist);},u->aa*Math.sin(Math.PI*u),24,.27,0x891A61);
                    thread(u->{double turn=g+u*2.8,dist=rr*(1-.87*u);return p(x+Math.cos(turn)*dist,y+.24+3.8*Math.sin(Math.PI*u),z+Math.sin(turn)*dist);},u->aa*.50*Math.sin(Math.PI*u),18,.075,0xEA70C7);
                }
            }
            return;
        }
        if(phase==3){
            double close=1-smooth(age/22),f=1-smooth(age/48);if(close>.01)multiplexPortal(x,y+2.9,z,fx,fz,3.4*close,a*f);
            ring(x,y+.10,z,Math.max(.1,8*close),.14,0xB046C1,a*f);
            vortices(x,y+.08,z,Math.max(.25,7*close),3*close,a*f,0xBB4AAE,0x2C092F,0xEBAFFF,true);
            if(!calm)dot(x,y+2,z,.85*close,.85*close,0xEAB7FF,a*f*.35);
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
    /** A purpose-built suspended geometric spell seal. Polygon lattice and etched short
     * marks have independent animation; no borrowed textures or show sprites. */
    private void darkSeal(double[] center,double[] normal,double r,double a,int tint){
        if(r<.05||a<.004)return;
        double[] side=planeSide(normal),up=unit(cross3(normal,side));int n=48;
        double[] rings={1,.86,.64};
        for(double rr:rings)for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,h=(i+1)*Math.PI*2/n;
            double[] A=planePoint(center,side,up,g,r*rr),B=planePoint(center,side,up,h,r*rr);
            beam(LINE,A,B,r*.035,tint,a*.85,a*.85);
        }
        for(int j=0;j<8;j++){
            double theta=j*Math.PI/4+clock*.008;
            double[] A=planePoint(center,side,up,theta,r*.64),B=planePoint(center,side,up,theta+Math.PI*.75,r*.64);
            beam(LINE,A,B,r*.035,tint,a*.60,a*.60);
            double[] C=planePoint(center,side,up,theta,r*.89),D=planePoint(center,side,up,theta+.065,r*.975);
            beam(LINE,C,D,r*.019,0xDBB1FD,a*.90,a*.90);
        }
        for(int j=0;j<24;j++){
            double theta=j*Math.PI/12;
            double[] A=planePoint(center,side,up,theta,r*.71),B=planePoint(center,side,up,theta+.03,r*.80);
            beam(LINE,A,B,r*.018,tint,a*.75,a*.75);
        }
    }
    /** Smooth, upright obsidian seeker mirror: reflective iris with a polished dark
     * perimeter and slow curved currents. Deliberately different from the jagged
     * cracked-space Gravity Well, and no bow geometry at any phase. */
    private void darkMirror(double[] center,double[] normal,double size,double alpha){
        if(size<.045||alpha<.004)return;
        double[] side=planeSide(normal),up=unit(cross3(normal,side));int n=64;
        int core=color(0x010103,alpha);
        for(int i=0;i<n;i++){
            double q=i*Math.PI*2/n,k=(i+1)*Math.PI*2/n;
            double[] A=planePoint(center,side,up,q,size*.82),B=planePoint(center,side,up,k,size*.82);
            double[] C=planePoint(center,side,up,q,size),D=planePoint(center,side,up,k,size);
            // Full black opacity, slightly reflective alternating bevel facets at rim.
            int ca=color(mix(0x050105,0x180B22,.50+.50*Math.sin(q*3+clock*.055)),alpha);
            int cb=color(mix(0x050105,0x180B22,.50+.50*Math.sin(k*3+clock*.055)),alpha);
            int outer=color(i%4==0?0x38203B:0x160D20,alpha);
            quad(GlowMesh.SOLID,FULL,center,A,B,center,0,1,core,ca,cb,core);
            quad(GlowMesh.SOLID,FULL,A,C,D,B,0,1,ca,outer,outer,cb);
            beam(LINE,C,D,size*.026,0x722E83,alpha*.67,alpha*.67);
            if(i%4==0){
                double[] E=planePoint(center,side,up,q,size*1.11),F=planePoint(center,side,up,k,size*1.11);
                int fade=color(0x4E154B,alpha*.20),zero=color(0x3D133F,0);
                quad(GlowMesh.SOLID,FULL,C,E,F,D,0,1,fade,zero,zero,fade);
            }
        }
        // Moving currents inside the surface, like smoky obsidian reflection rather
        // than brilliant rings or a hole through space. Both faces remain polished.
        for(int arm=0;arm<5;arm++){
            double theta=arm*2.399963+clock*.022;
            for(int j=0;j<13;j++){
                double q=j/13.0,k=(j+1)/13.0,ang=theta+q*2.4,ang2=theta+k*2.4;
                double rad=size*(.18+.60*q),rad2=size*(.18+.60*k);
                double width=size*.10*Math.sin(Math.PI*q),width2=size*.10*Math.sin(Math.PI*k);
                double[] a=planePoint(center,side,up,ang,rad-width),b=planePoint(center,side,up,ang,rad+width);
                double[] c=planePoint(center,side,up,ang2,rad2+width2),d=planePoint(center,side,up,ang2,rad2-width2);
                int dark=color(0x0C0214,alpha*.68),shine=color(0x261034,alpha*.78);
                for(int face:new int[]{-1,1}){
                    double delta=face*.006;
                    quad(GlowMesh.SOLID,FULL,add(a,normal,delta),add(b,normal,delta),add(c,normal,delta),add(d,normal,delta),0,1,dark,shine,shine,dark);
                }
            }
        }
    }
    /** Unique, short mirror transduction ripple emitted only after actual projectile
     * crossed the back-facing input plane. No fake spell copies/appearance overrides. */
    private void mirrorRipple(double[] center,double[] normal,double r,double age,int ticks){
        double q=safe(age/Math.max(1,ticks)),a=Math.sin(Math.PI*q);
        if(a<=.004)return;
        double[] side=planeSide(normal),up=unit(cross3(normal,side));int n=40;
        for(int row=0;row<2;row++){
            double radius=r*(.20+.79*smooth(q+row*.15)),depth=(row==0?.035:.08)+q*.22;
            double[] origin=add(center,normal,depth);
            for(int i=0;i<n;i++){
                double g=i*Math.PI*2/n,k=(i+1)*Math.PI*2/n;
                double[] A=planePoint(origin,side,up,g,radius),B=planePoint(origin,side,up,k,radius);
                beam(LINE,A,B,.075+radius*.025,row==0?0xAB1441:0x742D9A,a*.85,a*.85);
            }
        }
        for(int i=0;i<10;i++){
            double g=i*2.399963+clock*.06;double[] A=planePoint(center,side,up,g,r*(.90-.70*q)),B=add(A,normal,.8*q);
            beam(STREAK,A,B,.10,0xB32052,a*.44,a*.76);
        }
    }
    private void abyssArrow(double[] center,double[] direction,double scale,double alpha){
        if(alpha<.004||scale<.02)return;
        double[] axis=unit(direction),side=unit(cross3(axis,Math.abs(axis[1])>.94?p(1,0,0):p(0,1,0))),up=unit(cross3(axis,side));
        double[] tail=add(center,axis,-1.35*scale),head=add(center,axis,.76*scale),tip=add(center,axis,1.32*scale);
        darkTube(tail,head,.073*scale,.090*scale,8,0x010102,0x21111A,alpha);
        darkTube(head,tip,.24*scale,0,6,0x010101,0x250C20,alpha);
        darkTube(add(head,axis,-.22*scale),head,.09*scale,.24*scale,6,0x010102,0x120609,alpha);
        for(int i=0;i<3;i++){
            double g=i*Math.PI*2/3;double[] rim=add(add(p(0,0,0),side,Math.cos(g)),up,Math.sin(g));
            double[] b=add(tail,rim,.32*scale),c=add(add(tail,axis,.42*scale),rim,.22*scale),d=add(tail,axis,.78*scale);
            int black=color(0x020103,alpha),facet=color(0x260B19,alpha);
            quad(GlowMesh.SOLID,FULL,tail,b,c,d,0,1,black,facet,facet,black);
            quad(GlowMesh.SOLID,FULL,d,c,b,tail,0,1,black,facet,facet,black);
        }
        beam(STREAK,tail,tip,.28*scale,0xD80C37,alpha*.98,alpha*.98);
        beam(STREAK,tail,tip,.52*scale,0x511582,alpha*.28,alpha*.32);
        for(int i=0;i<5;i++){
            double g=i*2.399963+clock*.14;double[] offset=add(add(p(0,0,0),side,Math.cos(g)),up,Math.sin(g));
            beam(STREAK,add(tail,offset,.12*scale),add(tip,offset,.16*scale),.12*scale,0xB50A24,alpha*.75,alpha*.67);
        }
    }
    private double wellContour(int i,int n){return 1+.11*Math.sin(i*2.399963)+.045*Math.cos(i*4.143);}
    private void abyssWell(double[] center,double[] normal,double size,double age,double opacity){
        if(size<.03||opacity<.004)return;
        double[] side=planeSide(normal),up=unit(cross3(normal,side));int n=44;
        int black=color(0x000000,opacity);
        // Exactly planar black interior with a serrated cracked-space perimeter,
        // not a sphere or billboard. Offset crack shards are naturally transparent.
        for(int i=0;i<n;i++){
            double a=i*Math.PI*2/n,b=(i+1)*Math.PI*2/n;
            double ra=wellContour(i,n),rb=wellContour((i+1)%n,n);
            double[] A=planePoint(center,side,up,a,ra*size),B=planePoint(center,side,up,b,rb*size);
            double[] C=planePoint(center,side,up,a,ra*size*(1.34+.20*rnd(i,31))),D=planePoint(center,side,up,b,rb*size*(1.34+.20*rnd((i+1)%n,31)));
            quad(GlowMesh.SOLID,FULL,center,A,B,center,0,1,black,black,black,black);
            int lip=color(0x5E245B,opacity*.76),outer=color(0x534763,opacity*.10);
            quad(GlowMesh.SOLID,FULL,A,C,D,B,0,1,lip,outer,outer,lip);
            beam(LINE,A,B,Math.max(.04,size*.035),0xAE266C,opacity*.83,opacity*.83);
            if(i%2==0){
                double[] E=planePoint(center,side,up,a+.055,ra*size*1.90),F=planePoint(center,side,up,a-.12,ra*size*1.62);
                beam(LINE,C,E,.065*size,0xA192BA,opacity*.64,0);
                beam(LINE,C,F,.032*size,0x865EA2,opacity*.58,0);
            }
        }
        int count=Math.max(16,many(54));
        for(int i=0;i<count;i++){
            double u=(age*.014+rnd(i,44))%1,g=i*2.399963+u*2.14,dist=(2.7-2.45*u)*size;
            double[] tip=planePoint(center,side,up,g,dist),tail=planePoint(center,side,up,g-.15,dist+size*.56);
            // Draw trajectories from the actual region in front of well into its center,
            // moving away from the caster to the aperture behind the mob.
            tip=add(tip,normal,-(1-u)*size*.85);tail=add(tail,normal,-(1-u)*size*1.35);
            double a=opacity*Math.sin(Math.PI*u);
            beam(STREAK,tail,tip,size*.045,0x73446F,a*.22,a*.76);
            dot(tip[0],tip[1],tip[2],.065*size,.10*size,0xA07B9E,a*.68);
        }
    }
    private void abyssBeam(double[] start,double[] end,double radius,double alpha){
        if(alpha<.005||radius<.01)return;
        darkTube(start,end,radius,radius*.63,18,0x000000,0x13030D,alpha);
        double[] axis=unit(sub(end,start)),side=unit(cross3(axis,Math.abs(axis[1])>.94?p(1,0,0):p(0,1,0))),up=unit(cross3(axis,side));
        for(int i=0;i<10;i++){
            double g=i*2.399963+clock*.12;
            double[] U=add(add(p(0,0,0),side,Math.cos(g)),up,Math.sin(g)),V=add(add(p(0,0,0),side,Math.cos(g+.42)),up,Math.sin(g+.42));
            beam(STREAK,add(start,U,radius*1.03),add(end,V,radius*.70),radius*.095,0x68429F,alpha*.40,alpha*.30);
        }
        beam(STREAK,start,end,radius*1.36,0x39104D,alpha*.16,alpha*.10);
    }
    /** Pure shared client geometry: native server uses the same elevation/gap
     * constants. The arrow proceeds between raised seals; the far aperture's
     * normal points diagonally down to the actual target, not toward the sky. */
    record ComboGeometry(double[] rear,double[] heading,double[] arrowSeal,double[] arrowDir,double[] well,double[] beamDir,double[] end){}
    static ComboGeometry comboGeometry(double ax,double ay,double az,double eyeHeight,double fx,double fz,double x,double y,double z){
        double[] target=p(x,y,z),origin=p(ax,ay+eyeHeight+CrossReverieAttackProfiles.COMBO_ORIGIN_ELEVATION,az);
        double horizontal=Math.hypot(x-ax,z-az);
        double[] heading=horizontal<1e-5?unit(p(fx,0,fz)):p((x-ax)/horizontal,0,(z-az)/horizontal);
        double gap=CrossReverieAttackProfiles.comboWellGap(horizontal);
        double[] rear=add(p(origin[0],origin[1]+.25,origin[2]),heading,-3.2);
        double[] arrowSeal=add(origin,heading,CrossReverieAttackProfiles.comboArrowOffset(horizontal));
        double[] well=add(p(x,y+CrossReverieAttackProfiles.COMBO_WELL_ELEVATION,z),heading,-gap);
        double[] arrowDir=unit(sub(well,arrowSeal)),beamDir=unit(sub(target,well));
        double[] delta=sub(target,well);
        double beamLength=Math.max(Math.sqrt(delta[0]*delta[0]+delta[1]*delta[1]+delta[2]*delta[2])+1,40-(horizontal-gap));
        return new ComboGeometry(rear,heading,arrowSeal,arrowDir,well,beamDir,add(well,beamDir,beamLength));
    }
    private void darkFamilyScene(Page page,int phase,double age,int ticks,double radius,double ax,double ay,double az,double fx,double fz,double x,double y,double z){
        double[] forward=unit(p(fx,0,fz)),eye=p(ax,ay+1.62,az),target=p(x,y,z);
        // During shared held/released dark family selection, only a restrained hand
        // sigil is visible. Never flash any other stage's large mirror or well early.
        if(phase==0){
            double[] hand=add(add(eye,forward,.72),planeSide(forward),.42);
            double grow=.20+.22*smooth(age/8),a=Math.min(1,(age+1)/4)*.64;
            darkSeal(hand,forward,grow,a,0x9E3EC7);return;
        }
        if(page==Page.DARK_ARC_SEEK){
            if(phase==2){
                double a=1-smooth((age-(ticks-10))/10),grow=.28+.72*smooth(age/10);
                darkMirror(target,forward,2.8*grow,a);
            }else if(phase==3&&radius>=2){
                // Independent nonce: do not replace the persistent mirror entity cue.
                mirrorRipple(target,forward,radius,age,ticks);
            }
            return;
        }
        if(page==Page.BLACK_HOLE_ARROW){
            double[] d=unit(sub(target,eye)),seal=add(eye,d,.8);
            if(phase==2){
                double u=safe((age-8)/Math.max(1,ticks-8));
                if(age<18)darkSeal(seal,d,1.85,1-smooth((age-12)/6),0xA354F0);
                if(age<8)return;
                double[] tip=add(seal,sub(target,seal),u),body=add(tip,d,-1.32*1.18);
                abyssArrow(body,d,1.18,1);
            }else if(phase==3){double a=1-smooth(age/Math.max(1,ticks));abyssArrow(add(target,d,-1.32),d,1.0,a);}
            return;
        }
        if(page==Page.GRAVITY_ABYSS){
            if(phase==2){
                // Separate forward spell seal first; then open the fixed rear well.
                if(age<14)darkSeal(add(eye,forward,1.65),forward,1.95*(.65+.35*smooth(age/3)),1-smooth((age-8)/6),0xA964DA);
                if(age>=8){
                    double r=Math.min(4.6,Math.max(2.4,radius*.46))*(.22+.78*smooth((age-8)/10));abyssWell(target,forward,r,age,1);
                }
            }else if(phase==3){double a=1-smooth(age/Math.max(1,visualLife(page,phase,ticks)));abyssWell(target,forward,Math.min(4.6,Math.max(2.4,radius*.46))*(.28+.72*a),age,a);}
            return;
        }
        if(page==Page.MULTIPLEX_MAGIC){
            ComboGeometry combo=comboGeometry(ax,ay,az,comboEyeHeight,fx,fz,x,y,z);
            double[] rear=combo.rear(),heading=combo.heading(),aperture=combo.well(),arrowSeal=combo.arrowSeal(),
                arrowDir=combo.arrowDir(),beamDir=combo.beamDir(),endpoint=comboBeamEndpoint==null?combo.end():comboBeamEndpoint;
            if(phase==2){
                // Three independent discoveries, with negative space between sounds/cues:
                // rear mirror 0–28, forward arrow seal 30–58, far well 60–88.
                if(age<103){
                    double open=.24+.76*smooth(age/16),close=1-smooth((age-93)/10);
                    darkMirror(rear,heading,2.8*open,close);
                }
                if(age>=30&&age<100){
                    double open=.22+.78*smooth((age-30)/12),close=1-smooth((age-90)/10);
                    darkSeal(arrowSeal,arrowDir,2.25*open,close,0x9C43F3);
                }
                if(age>=60&&age<116){
                    double open=smooth((age-60)/16),close=1-smooth((age-108)/8);
                    darkSeal(aperture,beamDir,4.4*Math.max(.04,open),close,0x8D43F7);
                    abyssWell(aperture,beamDir,Math.max(.04,3.55*open*close),age,close);
                }
                // Arrow departs independent seal at 74, physically passes into far well
                // at 96. Four ticks of anticipation before the actual beam hit at 100.
                if(age>=74&&age<98){
                    double flight=safe((age-74)/22),load=.55+.45*smooth((age-74)/4);
                    double[] loadedTip=add(arrowSeal,arrowDir,-.22),tip=add(loadedTip,sub(aperture,loadedTip),flight);
                    abyssArrow(add(tip,arrowDir,-1.32*1.42),arrowDir,1.42*load,1-smooth((age-96)/2));
                }
                if(age>=100&&age<112){
                    double a=1-smooth((age-106)/6);
                    abyssBeam(add(aperture,beamDir,.06),endpoint,3.5*(.65+.35*smooth((age-100)/2)),a);
                }
                // Quiet beat after 116 while actual victim's target-bound hit cue waits
                // for its new shared delay (server beam100, wound delayed).
            }
        }
    }
    private void apocalypseWall(double x,double y,double z,double r,double height,double a){
        int n=Math.max(18,many(44));
        for(int i=0;i<n;i++){
            double g=i*Math.PI*2/n,px=x+Math.cos(g)*r,pz=z+Math.sin(g)*r;
            pillarColor(px,y,pz,height,.20,a*.88,0xEDD4FF,0x8143DB,0xFFFFFF);
            dot(px,y+.13,pz,.30,.19,0xF0DFFF,a*.45);
        }
    }
    private void apocalypseScene(int phase,double age,int ticks,double radius,double ax,double ay,double az,double fx,double fz,double x,double y,double z){
        double scale=calm?.50:1.0;double r=Math.max(7,Math.min(10,radius)),height=16;
        if(phase==0){
            double a=scale*smooth(age/12),grow=.9+3.4*smooth(age/35);
            double cx=ax+fx*.8,cz=az+fz*.8;
            apocalypseSeal(cx,ay+3.7,cz,grow,a,age*.012);
            apocalypseSeal(cx,ay+.08,cz,grow*.67,a*.65,-age*.009);
            for(int i=0;i<5;i++){double g=i*Math.PI*2/5;pillarColor(cx+Math.cos(g)*grow*.58,ay+.22,cz+Math.sin(g)*grow*.58,2.8,.08,a*.45,0xD682F1,0x7130C0,0xF7D5FF);}
            return;
        }
        if(phase==2){
            double a=scale*smooth(age/6),open=smooth((age-4)/12),rise=smooth((age-8)/10);
            apocalypseSeal(x,y+.09,z,r*open,a,-age*.007);
            apocalypseSeal(x,y+height,z,r*(.65+.35*open),a,age*.010);
            apocalypseSeal(x,y+height+.20,z,r*.78*open,a*.6,-age*.013);
            if(rise>.01)apocalypseWall(x,y+.12,z,r,height*rise,a*rise);
            int[] colors={0xFDD85C,0x86E86F,0x63E3FF,0xFF9050};
            int[] darks={0xC39736,0x369E50,0x258AD4,0xC64B25};
            double convergence=smooth((age-72)/18);
            for(int i=0;i<4;i++){
                double start=CrossReverieAttackProfiles.apocalypsePulseTick(i)-7;
                if(age<start)continue;
                double local=age-start,grow=smooth(local/6),linger=.55+.45*(1-smooth((local-8)/12));
                double ang=i*Math.PI/2+.4+age*.013,d=r*.57*(1-convergence),px=x+Math.cos(ang)*d,pz=z+Math.sin(ang)*d;
                double swirl=(1.6+1.1*grow)*(1-.65*convergence);
                ribbons(px,y+.25,pz,swirl,6.2+grow*2.4,5,.68,a*grow*linger,colors[i],0xFFFBEE);
                plume(px,y+.12,pz,swirl,3.2+grow*2.1,22,a*grow*linger*.85,colors[i],darks[i],0xFFFBEE);
                pillarColor(px,y+.12,pz,8.5*grow,.17,a*grow*.72,colors[i],darks[i],0xFFF9EE);
                ring(px,y+.12,pz,swirl,.12,colors[i],a*grow*.8);
            }
            if(convergence>0){dot(x,y+3,z,.40+1.8*convergence,.40+1.4*convergence,0xFFFFFF,a*convergence*.75);pillarColor(x,y,z,height,.35+convergence*.5,a*convergence,0xE6CEFF,0xB769FC,0xFFFFFF);}
            return;
        }
        if(phase==3){
            double bloom=out3(age/5),sealFade=1-smooth((age-18)/40),opaque=smooth(age/2)*(1-smooth((age-12)/12));
            double a=scale*sealFade,front=r*.96*bloom;
            if(!calm&&front>.08)solidNovaDome(x,y+.06,z,front,front*1.12,opaque);
            apocalypseSeal(x,y+.1,z,r,a,-age*.015);apocalypseSeal(x,y+height,z,r,a,age*.013);
            if(age<25)apocalypseWall(x,y+.1,z,r,height,a*(1-smooth(age/25)));
            if(bloom>.02){pillarColor(x,y,z,height+2,.65*bloom,a*(1-smooth(age/25)),0xECE0FF,0xA455EF,0xFFFFFF);
                prismRing(x,y+.12,z,Math.max(.08,front),.12,a*.8);
                dot(x,y+2,z,front*.8,front*.7,0xFFFFFF,a*(calm?.12:.38)*(1-smooth(age/20)));
            }
        }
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
            iceSeal(hx,hy,hz,dx,dz,page==Page.CROSS_BLIZZARD?1.8:.68,fade);
            if(page==Page.FREEZE_ZONE&&t>=CrossReverieAttackProfiles.FREEZIA_HOLD_TICKS-12)
                for(int i=0;i<6;i++){double g=i*Math.PI/3;ring(ax+Math.cos(g)*4,ay+6,az+Math.sin(g)*4,1.7,.075,0xD4F4FF,fade);}
            return;
        }
        if(page==Page.FREEZE_ZONE){
            if(phase==2){
                double u=safe(q),px=hx+(x-hx)*u,py=hy+(y-hy)*u,pz=hz+(z-hz)*u;
                for(int i=-1;i<=1;i+=2){
                    beam(LINE,p(px-dz*.52,py-.52*i,pz+dx*.52),p(px+dz*.52,py+.52*i,pz-dx*.52),.26,0x8DDCFF,fade,fade);
                    beam(LINE,p(px-dz*.38,py-.38*i,pz+dx*.38),p(px+dz*.38,py+.38*i,pz-dx*.38),.09,0xFFFFFF,fade,fade);
                }
                frostSpire(px,py-.35,pz,.22,.85,fade*.92,3);
                dot(px,py,pz,.28,.28,0xDFFFFF,fade*.45);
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
                case DARK_ARC_SEEK -> {
                    double r=.25+.75*full;
                    thread(v->{double g=(v-.5)*2.5+clock*.06;return p(hx+Math.cos(g)*r,hy+Math.sin(g)*r,hz+dz*.18);},v->a*Math.sin(Math.PI*v),24,.10,rgb);
                }
                case BLACK_HOLE_ARROW -> {
                    vortices(hx,hy-.6,hz,1.0+full,1,a*.75,rgb,dark,bright,true);
                    arc(hx-dx*.65,hy,hz-dz*.65,hx+dx*.8,hy,hz+dz*.8,.08,a,rgb,bright,false);
                }
                case ABSOLUTE_ZERO -> {
                    for(int i=0;i<5;i++){double g=i*6.283/5+clock*.025,r=.55+full*.6;
                        beam(STREAK,p(hx+Math.cos(g)*r,hy-.44,hz+Math.sin(g)*r),p(hx+Math.cos(g)*r*.6,hy+.8+full*.55,hz+Math.sin(g)*r*.6),.12,rgb,a*.8,a*.35);}
                    pulse(ax,ay+.05,az,.7+full*1.6,.065,a*.40,rgb,bright);
                }
                case FLARE_BURST -> {
                    plume(hx,hy-.65,hz,.6+full*.48,.75+full*1.05,17,a,rgb,dark,bright);
                    ribbons(hx,hy-.55,hz,.7+full,1.6,4,.85,a,rgb,bright);
                }
                case GRAVITY_ABYSS -> {
                    vortices(ax,ay+.08,az,1.3+2*full,2.4,a,rgb,dark,bright,true);
                    ball(hx,hy+.45,hz,.15+.55*full,dark,a*.58,a*.52,a*.02,clock*.03);
                }
                case SHINING_LANCE -> {
                    dot(hx,hy,hz,.45+.45*full,.45+.45*full,bright,a*.7);
                    prismRing(hx,hy,hz,.4+.8*full,.06,a);
                    prismBeam(hx-dx*.45,hy,hz-dz*.45,hx+dx*(.65+full),hy,hz+dz*(.65+full),.13+.16*full,a*.77);
                }
                case DARKNESS_LANCE -> {
                    arc(hx-dx*.9,hy,hz-dz*.9,hx+dx*full,hy+.3,hz+dz*full,.13,a,dark,bright,false);
                    ribbons(hx,hy-.4,hz,.65,1.5,4,.7,a,rgb,bright);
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
                case DARK_ARC_SEEK -> {
                    double u=safe(q),px=hx+(x-hx)*u,py=hy+(y-hy)*u,pz=hz+(z-hz)*u;
                    if(t<6)multiplexBow(hx,hy,hz,dx,dz,1.3,fade*(1-smooth(t/6)));
                    double vx=px-hx,vy=py-hy,vz=pz-hz,len=Math.max(.001,Math.sqrt(vx*vx+vy*vy+vz*vz)),tail=Math.min(.9,len);
                    arc(px-vx/len*tail,py-vy/len*tail,pz-vz/len*tail,px,py,pz,.11,fade,rgb,bright,true);
                    dot(px,py,pz,.24,.24,bright,fade*.8);
                }
                case BLACK_HOLE_ARROW -> {
                    double u=safe(q),px=hx+(x-hx)*u,py=hy+(y-hy)*u,pz=hz+(z-hz)*u;
                    multiplexArrow(px,py,pz,dx,dz,fade);
                    vortices(px,py-.4,pz,.45,.55,fade*.38,rgb,dark,bright,true);
                }
                case SHINING_LANCE -> prismBeam(hx,hy,hz,x,y,z,.62,fade);
                case DARKNESS_LANCE -> {
                    arc(hx,hy,hz,x,y,z,.48,fade,rgb,bright,false);
                    arc(hx,hy,hz,x,y,z,.19,fade,dark,bright,true);
                }
                case ABSOLUTE_ZERO -> {
                    if(radius>=16){
                        for(int i=0;i<many(28);i++){
                            double g=i*2.399963,d=radius*Math.sqrt(rnd(i,77)),drop=(q*1.65+rnd(i,79))%1;
                            double sx=x+Math.cos(g)*d,sz=z+Math.sin(g)*d,sy=y+8*(1-drop);
                            frostSpire(sx,sy-.4,sz,.08,.55,fade*.55,i);
                        }
                    }
                }
                case GRAVITY_ABYSS -> {
                    double r=Math.max(.8,10*(1-.72*s));
                    vortices(x,y+.03,z,r,3.8,fade,rgb,dark,bright,true);
                    ball(x,y+1,z,.65+1.3*s,dark,fade*.74,fade*.56,fade*.035,clock*.04);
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
            case DARK_ARC_SEEK -> {
                for(int i=0;i<3;i++){final double g=i*2.094+clock*.04;thread(v->{double theta=g+v*2.4;return p(x+Math.cos(theta)*2*b,y+.3+Math.sin(Math.PI*v)*1.4*b,z+Math.sin(theta)*2*b);},v->a*Math.sin(Math.PI*v),22,.13,rgb);}
                dot(x,y+.5,z,.85*(1-s),.85*(1-s),bright,a*.8);
            }
            case BLACK_HOLE_ARROW -> {
                double rr=4*(1-.72*s);vortices(x,y+.1,z,rr,2.0,a,rgb,dark,bright,true);
                ball(x,y+.65,z,.4+1.15*b*(1-s),dark,a*.88,a*.62,a*.02,-clock*.045);
                pulse(x,y+.08,z,4*b*(1-.45*s),.12,a*.57,rgb,bright);
            }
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
            case GRAVITY_ABYSS -> {
                double rr=10*(1-.83*s);vortices(x,y+.1,z,rr,4.4,a,rgb,dark,bright,true);
                ball(x,y+1.2,z,2.4*(1-.8*s),rgb,a*.81,a*.74,a*.02,-clock*.037);
                plume(x,y,z,rr,2.6,24,a*.38,rgb,dark,bright);
            }
            case SHINING_LANCE -> {
                // Beam endpoint is the actual server contact, never a guessed extended range.
                double envelope=smooth(t/1.0)*(1-smooth((t-9)/22));
                prismBeam(hx,hy,hz,x,y,z,1.55*envelope+.12,a*envelope);
                prismRing(x,y+.1,z,3.2*b,.17,a*.70);
                flat(GlowMesh.LIGHT,DOT,x,y-.2,z,3.8*b,0xCEDFFF,a*.34*envelope);
                dot(x,y,z,1.9*b,1.2*b,bright,a*.65*envelope);
            }
            case DARKNESS_LANCE -> {
                double envelope=smooth(t/1.5)*(1-smooth((t-4)/11));
                arc(hx,hy,hz,x,y,z,.65*envelope,a*envelope,rgb,bright,false);
                arc(hx,hy,hz,x,y,z,.23,a*.46,dark,bright,true);
                plume(x,y-.15,z,1.5*b,2.3*b,19,a*.68,rgb,dark,bright);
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
    /** A filled upper hemisphere. Fully opaque during the main explosion, a smooth 5-tick
     * entrance and 24-tick fade. The solid mesh is rendered with alpha blending separately
     * from all additive effects. Reduced-flash mode does not draw this opaque mass at all. */
    private void solidNovaDome(double x,double y,double z,double r,double h,double a){
        if(r<=.05||a<=.004)return;
        int n=Math.max(32,many(76)),rows=Math.max(12,n/3);
        for(int j=0;j<rows;j++){
            double f=(Math.PI*.5)*j/rows,g=(Math.PI*.5)*(j+1)/rows;
            double low=r*Math.cos(f),high=r*Math.cos(g),y0=y+h*Math.sin(f),y1=y+h*Math.sin(g);
            int c0=color(mix(0xE6F5FF,0xF8FCFF,Math.sin(f)),a),c1=color(mix(0xE6F5FF,0xF8FCFF,Math.sin(g)),a);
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
    public void draw(Page page,int phase,int nonce,double age,int ticks,double radius,
                     double ax,double ay,double az,double fx0,double fz0,double x,double y,double z){
        if(page==null||page==Page.FLIGHT||phase==1||!Double.isFinite(age)||age<0||ticks<=0)return;
        int duration=visualLife(page,phase,ticks);
        if(age>=duration)return;
        t=age;clock=age;life=duration;seed=nonce;
        int rgb=hue(page),dark=deep(page),bright=core(page);
        double q=safe(age/ticks),fade=alpha(age,duration,phase==3?1.5:4,phase==3?20:5);
        if(page==Page.DARK_ARC_SEEK||page==Page.BLACK_HOLE_ARROW||page==Page.GRAVITY_ABYSS||page==Page.MULTIPLEX_MAGIC){darkFamilyScene(page,phase,age,ticks,radius,ax,ay,az,fx0,fz0,x,y,z);return;}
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
                double rise=safe(age/2),u=safe((age-2)/Math.max(1,ticks-2));
                double side=radius>0?((nonce&1)==0?1.15:-1.15):0;
                double sx=ax-fz0*side,sy=ay+1.62,sz=az+fx0*side;
                double px=sx+(x-sx)*u,py=sy+(y-sy)*u-(1-rise)*1.2,pz=sz+(z-sz)*u;
                boulder(px,py,pz,.92+.12*rnd(0,17),age*.53,1);
            }else if(phase==3){
                double end=1-safe(age/duration);
                for(int i=0;i<7;i++){
                    double g=i*2.399963+rnd(i,60),d=(1-end)*(.8+rnd(i,30));
                    boulder(x+Math.cos(g)*d,y+Math.sin(age*.38)*(.4+rnd(i,9)),z+Math.sin(g)*d,.10+.16*rnd(i,20),age*.42+i,end);
                }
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
                double a=fade*smooth((q-.42)/.35),r=.12+.025*Math.sin(age*.38);
                dot(hx,hy,hz,r,r,0xFFFFFF,a);
                dot(hx,hy,hz,r*2,r*2,0xD7ECFF,a*.20);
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
                    // Last eight ticks hold the star over the target before the blast.
                    if(age>ticks-8)path=CrossReverieAttackProfiles.whiteNovaPath(ticks,ticks,ax+fx0*.82-fz0*.40,ay+1.52,az+fz0*.82+fx0*.40,x,y,z);
                    double px=path[0],py=path[1],pz=path[2],r=.125+.012*Math.sin(age*.38);
                    double twinkle=.82+.18*Math.sin(age*.34);
                    dot(px,py,pz,r,r,0xFFFFFF,twinkle);
                    dot(px,py,pz,r*2.1,r*2.1,0xD7ECFF,fade*.25);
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
                // An opaque light mass, not an Atomic-style transparent ball/tube.
                // It expands along the server's 64-block damage front, then recedes/fades.
                double max=Math.max(.6,Math.min(64,radius)),front=Math.max(.6,whiteFront(age,max)),gone=smooth((age-34)/50),open=out3(age/8);
                double strength=fade*(1-.78*gone),dome=front*.95;
                double solidAlpha=smooth(age/5)*smooth((duration-age)/24);
                if(!calm&&dome>.1)solidNovaDome(x,y+.09,z,dome,dome*.79,solidAlpha);
                if(!calm&&dome>.3)novaCorona(x,y+.1,z,dome*1.018,dome*.79,Math.max(.06,dome*.025),strength*.22);
                // The edge is translucent and spectral while the interior is solid white.
                if(dome>.1)ball(x,y+.4,z,dome*1.025,0xC8E8FF,strength*.28,strength*.12,0,age*.008);
                prismRing(x,y+.24,z,front,Math.max(.20,front*.023),strength);
                prismRing(x,y+.9,z,front*.985,Math.max(.10,front*.012),strength*.64);
                plume(x,y+.08,z,front,2+front*.19,28,strength*.38,0xD8EEFF,0x8DC7FF,0xF7FCFF);
                prismBeam(x,y,z,x,y+Math.min(108,18+max*1.28),z,Math.max(.22,front*.055),strength*.55);
                // Smoothly swept, restrained spectral rays at the outward edge; no strobe.
                for(int i=0;i<many(12);i++){
                    double g=i*6.283/many(12)+rnd(i,77)*.15,d=front*1.04,l=front*(.08+.09*rnd(i,78));
                    int tint=i%3==0?0xF5C7E8:i%3==1?0xB7E5FF:0xFFFFD5;
                    beam(STREAK,p(x+Math.cos(g)*d,y+front*.045,z+Math.sin(g)*d),
                        p(x+Math.cos(g)*(d+l),y+front*.06+l*.3,z+Math.sin(g)*(d+l)),Math.max(.10,front*.009),tint,strength*.37,0);
                }
                double flash=smooth(age/4)*(1-smooth(age/16))*(calm?.16:.28);
                dot(x,y+2,z,max*.30*open,Math.max(.2,max*.065*open),0xF2FAFF,flash);
                embers(x,y,z,max,max*.4,fade*.40,rgb,bright);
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


