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
    private static double safe(double x){return Double.isFinite(x)?Math.max(0,Math.min(1,x)):0;}
    private static double smooth(double x){x=safe(x);return x*x*(3-2*x);}
    private static double out3(double x){x=1-safe(x);return 1-x*x*x;}
    public static double whiteFront(double seconds,double radius){return Math.max(.6,Math.min(64,radius))*safe(seconds/24.0);}
    public static double focusedOrb(double time,double duration){return 3.7-2.8*smooth(time/Math.max(1,duration));}
    public static int visualLife(Page page,int phase,int ticks){
        return phase==3&&page.grand?Math.max(ticks,page==Page.WHITE_NOVA?84:page==Page.ANNIHILATION_SPHERE?56:page==Page.APOCALYPSE_ABYSS?64:64):phase==3&&page==Page.SHINING_LANCE?Math.max(ticks,32):ticks;
    }
    private int hue(Page p){return switch(p){case WHITE_NOVA,SHINING_LANCE->0xC6E7FF;case DARK_ARC_SEEK->0xBA74FF;case BLACK_HOLE_ARROW,GRAVITY_ABYSS->0x8550DD;case ABSOLUTE_ZERO->0x8EDFFF;case FLARE_BURST,INFINITY_DETONATION->FIRE;case DARKNESS_LANCE->0xCE57B5;case ANNIHILATION_SPHERE->AMETHYST;case DARK_PRESS->0xAC75FF;case NARAKU->0x649FCB;case APOCALYPSE_ABYSS->GOLD;default->ICE;};}
    private int deep(Page p){return switch(p){case WHITE_NOVA,SHINING_LANCE->0x728EDC;case DARK_ARC_SEEK,BLACK_HOLE_ARROW,GRAVITY_ABYSS,ANNIHILATION_SPHERE,DARK_PRESS->VOID;case ABSOLUTE_ZERO->0x246FAA;case FLARE_BURST,INFINITY_DETONATION->CRIMSON;case DARKNESS_LANCE->0x420C54;case NARAKU->0x163C70;case APOCALYPSE_ABYSS->0xBB640E;default->COLD;};}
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
    private void ordinary(Page page,int phase,double q,double fade,double ax,double ay,double az,double dx,double dz,double x,double y,double z,double radius){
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
                    ball(hx,hy+.6,hz,.25+full*.65,rgb,a*.6,a*.52,a*.015,-clock*.04);
                    vortices(ax,ay+.08,az,.8+1.2*full,1.5,a*.65,rgb,dark,bright,true);
                }
                case NARAKU -> {
                    tube(ax,ay,az,.8+.65*full,2.8,dark,PLASMA,a*.55,a*.60,a*.025,clock*.04,-clock*.02);
                    ribbons(ax,ay+.04,az,1.1,2.8,4,.25,a*.83,rgb,bright);
                }
                default -> {}
            }
            return;
        }
        if(phase==2){
            switch(page){
                case DARK_ARC_SEEK -> {
                    double u=safe(q),px=hx+(x-hx)*u,py=hy+(y-hy)*u,pz=hz+(z-hz)*u;
                    arc(hx,hy,hz,px,py,pz,.15,fade,rgb,bright,true);
                    dot(px,py,pz,.34,.34,bright,fade*.8);
                }
                case BLACK_HOLE_ARROW -> {
                    double u=safe(q),px=hx+(x-hx)*u,py=hy+(y-hy)*u,pz=hz+(z-hz)*u;
                    arc(hx,hy,hz,px,py,pz,.14,fade,rgb,bright,false);
                    vortices(px,py-.4,pz,.75,.7,fade*.68,rgb,dark,bright,true);
                }
                case SHINING_LANCE -> prismBeam(hx,hy,hz,x,y,z,.62,fade);
                case DARKNESS_LANCE -> {
                    arc(hx,hy,hz,x,y,z,.48,fade,rgb,bright,false);
                    arc(hx,hy,hz,x,y,z,.19,fade,dark,bright,true);
                }
                case GRAVITY_ABYSS -> {
                    double r=Math.max(.8,10*(1-.72*s));
                    vortices(x,y+.03,z,r,3.8,fade,rgb,dark,bright,true);
                    ball(x,y+1,z,.65+1.3*s,dark,fade*.74,fade*.56,fade*.035,clock*.04);
                }
                case DARK_PRESS -> {
                    double h=5.8*(1-s)+.45;
                    ball(x,y+h,z,2.2-1.35*s,rgb,fade*.78,fade*.65,fade*.018,-clock*.035);
                    vortices(x,y,z,3.4*(1-.7*s),h*.85,fade*.85,rgb,dark,bright,true);
                }
                case NARAKU -> {
                    tube(x,y,z,4.0,3.8+1.7*s,dark,PLASMA,fade*.63,fade*.72,fade*.025,clock*.035,clock*.02);
                    ribbons(x,y+.1,z,4.0,4.9,5,.10,fade*.8,rgb,bright);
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
                double rr=7*safe(t/12);
                for(int j=0;j<many(28);j++){double angle=j*2.3999632,dist=rr*(.4+.6*rnd(j,81)),h=(1.5+3*rnd(j,82))*b;
                    double bx=x+Math.cos(angle)*dist,bz=z+Math.sin(angle)*dist;
                    beam(STREAK,p(bx,y-.1,bz),p(bx+Math.cos(angle)*.26,y+h,bz+Math.sin(angle)*.26),.38,rgb,a*.65,a*.35);
                    beam(LINE,p(bx,y,bz),p(bx,y+h,bz),.12,bright,a*.8,a*.25);}
                pulse(x,y+.1,z,rr,.14,a*.8,rgb,bright);embers(x,y,z,7,4,a*.6,rgb,bright);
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
                double rr=3*(1-.67*s);ball(x,y+.65,z,rr,rgb,a*.85,a*.67,a*.012,-clock*.05);
                vortices(x,y+.05,z,3.4*(1-.81*s),1.8,a,rgb,dark,bright,true);
                pulse(x,y+.05,z,3.8*b,.16,a*.52,rgb,bright);
            }
            case NARAKU -> {
                double r=4*(1-.7*s);
                tube(x,y,z,r,4*(1-.65*s),rgb,PLASMA,a*.72,a*.53,a*.018,clock*.05,-clock*.025);
                ribbons(x,y+.04,z,r,3.8*(1-s),5,.84,a,rgb,bright);
                dot(x,y+.8,z,.65*(1-s),.8*(1-s),bright,a*.74);
            }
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
        if(fade<=.003)return;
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
                case APOCALYPSE_ABYSS -> {
                    double rr=7-6.6*smooth((44*q-32)/12);
                    for(int i=0;i<4;i++){
                        double a=smooth((44*q-8*(i+1))/4)*fade;
                        if(a<=.003)continue;
                        final double g=i*Math.PI/2,r=rr;
                        thread(u->{double bend=Math.sin(Math.PI*u)*1.4,dist=r*(1-u);return p(x+Math.cos(g)*dist-Math.sin(g)*bend,y+.18+Math.sin(Math.PI*u)*3.2,z+Math.sin(g)*dist+Math.cos(g)*bend);},u->a*(.5+.5*Math.sin(Math.PI*u)),30,.13,GOLD);
                        pillarColor(x+Math.cos(g)*rr,y,z+Math.sin(g)*rr,3.2+3*q,.24,a*.7,rgb,dark,bright);
                    }
                    ball(x,y+.9,z,.25+1.25*smooth((q-.5)*2),rgb,fade*.7,fade*.7,fade*.02,clock*.027);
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
                if(dome>.1)ball(x,y+.4,z,dome*1.025,0xC8E8FF,strength*.35,strength*.15,0,age*.008);
                prismRing(x,y+.24,z,front,Math.max(.20,front*.023),strength);
                prismRing(x,y+.9,z,front*.985,Math.max(.10,front*.012),strength*.64);
                plume(x,y+.08,z,front,2+front*.19,62,strength*.50,0xD8EEFF,0x8DC7FF,0xF7FCFF);
                prismBeam(x,y,z,x,y+Math.min(108,18+max*1.28),z,Math.max(.22,front*.055),strength*.55);
                // Smoothly swept, restrained spectral rays at the outward edge; no strobe.
                for(int i=0;i<many(20);i++){
                    double g=i*6.283/many(20)+rnd(i,77)*.15,d=front*1.04,l=front*(.08+.09*rnd(i,78));
                    int tint=i%3==0?0xF5C7E8:i%3==1?0xB7E5FF:0xFFFFD5;
                    beam(STREAK,p(x+Math.cos(g)*d,y+front*.045,z+Math.sin(g)*d),
                        p(x+Math.cos(g)*(d+l),y+front*.06+l*.3,z+Math.sin(g)*(d+l)),Math.max(.10,front*.009),tint,strength*.37,0);
                }
                double flash=smooth(age/4)*(1-smooth(age/16))*(calm?.16:.32);
                dot(x,y+2,z,max*.30*open,Math.max(.2,max*.065*open),0xF2FAFF,flash);
                embers(x,y,z,max,max*.4,fade*.65,rgb,bright);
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
            case APOCALYPSE_ABYSS -> {
                double g=out3(age/10),a=fade*(1-.58*smooth((age-22)/40));
                ball(x,y+1.3,z,5.2*g,rgb,a*.76,a*.60,a*.02,age*.018);
                for(int i=0;i<4;i++){
                    final double angle=i*Math.PI/2;
                    thread(u->{double dist=(1-u)*9*g,turn=angle+Math.sin(Math.PI*u)*.6;return p(x+Math.cos(turn)*dist,y+.3+6*Math.sin(Math.PI*u)*g,z+Math.sin(turn)*dist);},u->a*Math.sin(Math.PI*u),30,.18,rgb);
                }
                ribbons(x,y+.2,z,4.6*g,14*g,5,.7,a*.9,rgb,bright);
                pillarColor(x,y,z,32*g,.9,a*.85,rgb,dark,bright);
                plume(x,y,z,6*g,5*g,45,a*.75,rgb,dark,bright);
                pulse(x,y+.12,z,9*g,.24,a*.78,rgb,bright);
                embers(x,y,z,10,9,a,rgb,bright);
            }
            default -> {}
        }
    }
}
