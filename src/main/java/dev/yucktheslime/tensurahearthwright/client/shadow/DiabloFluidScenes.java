package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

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
        return phase==3&&page.grand?Math.max(ticks,page==Page.WHITE_NOVA?84:page==Page.ANNIHILATION_SPHERE?56:page==Page.APOCALYPSE_ABYSS?64:64):ticks;
    }
    private int hue(Page p){return switch(p){case WHITE_NOVA->ICE;case ANNIHILATION_SPHERE->AMETHYST;case INFINITY_DETONATION->FIRE;case APOCALYPSE_ABYSS->GOLD;default->ICE;};}
    private int deep(Page p){return switch(p){case WHITE_NOVA->COLD;case ANNIHILATION_SPHERE->VOID;case INFINITY_DETONATION->CRIMSON;case APOCALYPSE_ABYSS->0xBB640E;default->COLD;};}
    private int core(Page p){return switch(p){case WHITE_NOVA->STAR;case ANNIHILATION_SPHERE->VIOLET_LIGHT;default->PALE;};}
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
    public void draw(Page page,int phase,int nonce,double age,int ticks,double radius,
                     double ax,double ay,double az,double fx0,double fz0,double x,double y,double z){
        if(page==null||!page.grand||phase==1||!Double.isFinite(age)||age<0||ticks<=0)return;
        int duration=visualLife(page,phase,ticks);
        if(age>=duration)return;
        t=age;clock=age;life=duration;seed=nonce;
        int rgb=hue(page),dark=deep(page),bright=core(page);
        double q=safe(age/ticks),fade=alpha(age,duration,phase==3?1.5:4,phase==3?20:5);
        if(fade<=.003)return;
        if(phase==0){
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
                    // The star remains a small compressed point; its long, sweeping comet
                    // tail provides scale and the real cue determines impact.
                    double h=.55+18*(1-q),r=.34+.12*Math.sin(q*Math.PI);
                    ball(x,y+h,z,r,rgb,fade*.8,fade*.75,fade*.05,clock*.02);
                    dot(x,y+h,z,r*.7,r*.7,bright,fade*.9);
                    ribbons(x,y+h,z,1.2,Math.min(10,3+8*q),4,.80,fade*.75,rgb,bright);
                    pillarColor(x,y+h,z,Math.min(12,4+8*q),.12+q*.18,fade*.75,rgb,dark,bright);
                    pulse(x,y+.1,z,1+9*smooth(q),.13,fade*.4,rgb,bright);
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
                // Full native 64-block wave; visually keep expanding to the true boundary,
                // then let the enormous plasma dome and glowing mist decay without new damage.
                double max=Math.max(.6,Math.min(64,radius)),front=Math.max(.6,whiteFront(age,max)),gone=smooth((age-28)/54),open=out3(age/8);
                double strength=fade*(1-.78*gone),dome=front*.85;
                if(dome>.1)ball(x,y+1,z,dome,rgb,strength*.85,strength*.62,strength*.018,age*.008);
                tube(x,y-.3,z,Math.max(.15,front*.91),Math.max(12,front*1.6),rgb,PLASMA,strength*.65,strength*.52,strength*.012,age*.09,age*.004);
                pillarColor(x,y,z,Math.min(104,18+max*1.25),Math.max(.35,front*.11),strength*.83,rgb,dark,bright);
                plume(x,y+.08,z,front,2+front*.19,62,strength*.72,rgb,dark,bright);
                pulse(x,y+.24,z,front,Math.max(.18,front*.018),strength,rgb,bright);
                pulse(x,y+.9,z,front*.70,Math.max(.1,front*.013),strength*.78,rgb,bright);
                double flash=smooth(age/1.8)*(1-smooth(age/12))*(calm?.25:.6);
                dot(x,y+2,z,max*.36*open,Math.max(.2,max*.075*open),bright,flash);
                embers(x,y,z,max,max*.4,fade*.88,rgb,bright);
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
