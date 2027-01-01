package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

/** Original Cross Reverie casting sigils. Each page has its own demonic grammar.
 * Matoi Izuna and Dark Press are intentionally absent: their approved looks stay untouched.
 * No copied show seals, no borrowed rune sheets. Geometry is world-space so a side or
 * cinematic camera still reads the ring, teeth, and inner mark. */
public final class DiabloSigilScenes extends GlowPieces {
    public DiabloSigilScenes(GlowMesh mesh){super(mesh);}

    public void draw(Page page,int phase,int nonce,double age,int ticks,double radius,
                     double ax,double ay,double az,double fx,double fz,double x,double y,double z){
        if(page==null||page==Page.FLIGHT||page==Page.MATOI_IZUNA||page==Page.DARK_PRESS)return;
        if(page==Page.LIGHTNING_BULLET&&phase==0&&age>=CrossReverieAttackProfiles.MATOI_HOLD_TICKS)return;
        if(page==Page.WHITE_NOVA&&phase==2)return; // quiet descent keeps the tiny star alone
        if(CrossReverieAttackProfiles.abyssChain(page)&&phase==2&&age>=116)return; // silence beat
        if(!Double.isFinite(age)||age<0||ticks<=0)return;
        int life=DiabloFluidScenes.visualLife(page,phase,ticks);
        if(age>=life)return;
        t=clock=age;this.life=life;seed=nonce;
        double reveal=ease(age/Math.max(6,Math.min(14,life*.28)));
        double dissolve=1-ease((age-(life-Math.max(6,life*.22)))/Math.max(6,life*.22));
        double a=(calm?.55:1)*reveal*dissolve;
        if(a<.02)return;
        double scale=scale(page);
        double[] at=anchor(page,phase,ax,ay,az,fx,fz,x,y,z);
        double spin=age*(page==Page.WHITE_NOVA?.018:page==Page.APOCALYPSE_ABYSS?.012:.028);
        motif(page,at[0],at[1],at[2],fx,fz,scale*(.55+.45*reveal),a,spin,reveal,dissolve);
    }

    static double scale(Page page){
        return switch(CrossReverieRules.category(page)){
            case BOSS_BUSTER -> CrossReverieAttackProfiles.abyssChain(page)?3.15:2.55;
            case BIOME_BUSTER -> 4.4;
            case WORLD_BUSTER -> 6.2;
            default -> page.rapid()?.62:page==Page.LIGHTNING_BULLET?.78:1.15;
        };
    }

    private double[] anchor(Page page,int phase,double ax,double ay,double az,double fx,double fz,double x,double y,double z){
        if(phase==0)return p(ax+fx*1.15,ay+1.55,az+fz*1.15);
        if(CrossReverieAttackProfiles.abyssChain(page)&&phase==2)return p(ax+fx*.2,ay+1.62+CrossReverieAttackProfiles.COMBO_ORIGIN_ELEVATION,az+fz*.2);
        if(phase==3||page==Page.WHITE_NOVA||page==Page.APOCALYPSE_ABYSS||page==Page.ANNIHILATION_SPHERE)
            return p(x,y+.08,z);
        return p(x,y+.12,z);
    }

    private void motif(Page page,double x,double y,double z,double fx,double fz,double r,double a,double spin,double reveal,double dissolve){
        int ink=ink(page),glow=glow(page),blood=blood(page);
        int teeth=teeth(page),rings=rings(page);
        // Flat floor ring plus a standing hoop: readable from above, side, and a cinematic three-quarter.
        ring(x,y,z,r,Math.max(.035,r*.045),glow,a*.92);
        ring(x,y+.04,z,r*.78,Math.max(.025,r*.03),ink,a*.8);
        hoop(x,y+r*.08,z,fx,fz,r*.92,Math.max(.03,r*.035),glow,a*.7);
        hoop(x,y+r*.08,z,-fz,fx,r*.72,Math.max(.022,r*.028),blood,a*.55);
        for(int i=0;i<rings;i++){
            double rr=r*(.38+.16*i),turn=spin*(i%2==0?1:-1.35)+i*.4;
            ring(x,y+.02*i,z,rr,Math.max(.018,r*.02),i%2==0?glow:blood,a*(.55+.1*i)*reveal);
            markRing(x,y+.03,z,rr*.92,teeth+i,turn,a*dissolve,ink,glow);
        }
        horns(x,y,z,fx,fz,r,teeth,spin,a*reveal,blood,glow);
        glyph(page,x,y+.06,z,fx,fz,r*.42*reveal,spin,a,ink,glow,blood);
        if(!calm)dot(x,y+r*.12,z,r*.18,r*.12,glow,a*.35);
        if(dissolve<.98)fracture(x,y,z,r,1-dissolve,a,blood);
    }

    private void markRing(double x,double y,double z,double r,int n,double turn,double a,int ink,int glow){
        n=Math.max(5,Math.min(18,n));
        for(int i=0;i<n;i++){
            double g=turn+i*Math.PI*2/n;
            double cx=x+Math.cos(g)*r,cz=z+Math.sin(g)*r;
            double tx=-Math.sin(g),tz=Math.cos(g);
            beam(LINE,p(cx-tx*r*.08,y,cz-tz*r*.08),p(cx+Math.cos(g)*r*.10,y,cz+Math.sin(g)*r*.10),.028,glow,a,a*.4);
            beam(LINE,p(cx,y,cz),p(cx+tx*r*.07,y+.05,cz+tz*r*.07),.02,ink,a*.85,a*.2);
        }
    }

    private void horns(double x,double y,double z,double fx,double fz,double r,int n,double spin,double a,int blood,int glow){
        n=Math.max(4,Math.min(12,n));
        for(int i=0;i<n;i++){
            double g=spin*.4+i*Math.PI*2/n;
            double ox=Math.cos(g),oz=Math.sin(g);
            double[] base=p(x+ox*r*.96,y+.02,z+oz*r*.96);
            double[] tip=p(x+ox*r*1.22,y+r*(.16+.05*(i%3)),z+oz*r*1.22);
            double[] hook=p(tip[0]-oz*r*.10,tip[1]+r*.08,tip[2]+ox*r*.10);
            beam(STREAK,base,tip,Math.max(.03,r*.035),blood,a*.9,a*.35);
            beam(LINE,tip,hook,Math.max(.02,r*.022),glow,a*.8,0);
        }
    }

    private void hoop(double x,double y,double z,double fx,double fz,double r,double w,int rgb,double a){
        int n=Math.max(20,many(36));
        double[] last=null;
        for(int i=0;i<=n;i++){
            double g=i*Math.PI*2/n;
            double[] at=p(x+fx*Math.cos(g)*r,y+Math.sin(g)*r,z+fz*Math.cos(g)*r);
            if(last!=null)beam(LINE,last,at,w,rgb,a,a);
            last=at;
        }
    }

    private void glyph(Page page,double x,double y,double z,double fx,double fz,double r,double spin,double a,int ink,int glow,int blood){
        switch(page){
            case DARK_BULLET -> claw(x,y,z,r,spin,a,ink,blood);
            case LIGHTNING_BULLET -> jagged(x,y,z,r,spin,a,glow,blood);
            case HEAVENS_FALL -> cracked(x,y,z,r,spin,a,ink,glow);
            case DARK_ARC_SEEK -> eye(x,y,z,fx,fz,r,spin,a,ink,glow);
            case BLACK_HOLE_ARROW -> arrowMark(x,y,z,fx,fz,r,a,ink,blood);
            case BLACK_WELL -> maw(x,y,z,r,spin,a,ink,blood);
            case MULTIPLEX_MAGIC,GRAVITY_ABYSS -> abyssCrown(x,y,z,r,spin,a,ink,glow,blood);
            case WHITE_NOVA -> hexBrand(x,y,z,r,spin,a,glow,0xFFFFFF);
            case ANNIHILATION_SPHERE -> blackSun(x,y,z,r,spin,a,ink,glow);
            case APOCALYPSE_ABYSS -> domainCross(x,y,z,r,spin,a,glow,blood);
            case NARAKU -> prison(x,y,z,r,spin,a,ink,blood);
            case ABSOLUTE_ZERO -> iceCage(x,y,z,r,spin,a,glow,0xE8FBFF);
            case FREEZE_ZONE -> {iceCage(x,y,z,r*.82,spin,a,glow,0xE8FBFF);claw(x,y,z,r*.5,spin,a*.7,ink,glow);}
            case CROSS_BLIZZARD -> {iceCage(x,y,z,r,spin,a,glow,0xE8FBFF);hexBrand(x,y,z,r*.55,spin,a*.8,glow,0xFFFFFF);}
            case MAGIC_MINE -> mineBrand(x,y,z,r,a,glow);
            case SHINING_LANCE -> lanceMark(x,y,z,fx,fz,r,a,glow,0xFFF6D0);
            case DARKNESS_LANCE -> {
                lanceMark(x,y,z,fx,fz,r,a,ink,blood);
                beam(LINE,p(x-fz*r*.55,y,z+fx*r*.55),p(x+fz*r*.55,y,z-fx*r*.55),.03,blood,a,a*.4);
            }
            case FLARE_BURST -> flameMark(x,y,z,r,spin,a,blood,glow);
            case INFINITY_DETONATION -> {
                flameMark(x,y,z,r,spin,a,blood,glow);
                ring(x,y,z,r*.22,.03,glow,a);
                ring(x,y,z,r*.48,.025,blood,a*.8);
            }
            case AERO_SHREDDER -> spiral(x,y,z,r,spin,a,glow);
            default -> claw(x,y,z,r,spin,a,ink,blood);
        }
    }

    private void claw(double x,double y,double z,double r,double spin,double a,int ink,int blood){
        for(int i=0;i<3;i++){
            double g=spin+i*2.094;
            beam(STREAK,p(x+Math.cos(g)*r*.15,y,z+Math.sin(g)*r*.15),p(x+Math.cos(g)*r,y+.04,z+Math.sin(g)*r),.04,blood,a,a*.3);
            beam(LINE,p(x+Math.cos(g)*r,y+.04,z+Math.sin(g)*r),p(x+Math.cos(g+.35)*r*.72,y,z+Math.sin(g+.35)*r*.72),.025,ink,a*.8,0);
        }
    }
    private void jagged(double x,double y,double z,double r,double spin,double a,int glow,int blood){
        double[] last=null;
        for(int i=0;i<=8;i++){
            double g=spin+i*Math.PI/4,d=r*(i%2==0?.95:.42);
            double[] at=p(x+Math.cos(g)*d,y,z+Math.sin(g)*d);
            if(last!=null)beam(LINE,last,at,.03,i%2==0?glow:blood,a,a);
            last=at;
        }
    }
    private void cracked(double x,double y,double z,double r,double spin,double a,int ink,int glow){
        for(int i=0;i<6;i++){
            double g=spin+i*Math.PI/3;
            beam(LINE,p(x,y,z),p(x+Math.cos(g)*r,y,z+Math.sin(g)*r),.03,ink,a,a*.4);
            beam(LINE,p(x+Math.cos(g)*r*.45,y,z+Math.sin(g)*r*.45),p(x+Math.cos(g+.4)*r*.8,y,z+Math.sin(g+.4)*r*.8),.02,glow,a*.7,0);
        }
    }
    private void eye(double x,double y,double z,double fx,double fz,double r,double spin,double a,int ink,int glow){
        hoop(x,y,z,fx,fz,r*.7,.03,glow,a);
        beam(LINE,p(x-fz*r*.55,y,z+fx*r*.55),p(x+fz*r*.55,y,z-fx*r*.55),.035,ink,a,a);
        dot(x,y,z,r*.16,r*.16,glow,a);
        ring(x,y,z,r*(.28+.06*Math.sin(spin*3)),.02,ink,a*.8);
    }
    private void arrowMark(double x,double y,double z,double fx,double fz,double r,double a,int ink,int blood){
        beam(STREAK,p(x-fx*r,y,z-fz*r),p(x+fx*r,y,z+fz*r),.045,blood,a,a);
        beam(LINE,p(x+fx*r,y,z+fz*r),p(x+fx*r*.45-fz*r*.35,y,z+fz*r*.45+fx*r*.35),.03,ink,a,a*.4);
        beam(LINE,p(x+fx*r,y,z+fz*r),p(x+fx*r*.45+fz*r*.35,y,z+fz*r*.45-fx*r*.35),.03,ink,a,a*.4);
    }
    private void maw(double x,double y,double z,double r,double spin,double a,int ink,int blood){
        ring(x,y,z,r*.55,.04,blood,a);
        for(int i=0;i<8;i++){
            double g=spin+i*Math.PI/4;
            beam(LINE,p(x+Math.cos(g)*r*.55,y,z+Math.sin(g)*r*.55),p(x+Math.cos(g)*r*.18,y,z+Math.sin(g)*r*.18),.028,ink,a,a*.3);
        }
    }
    private void abyssCrown(double x,double y,double z,double r,double spin,double a,int ink,int glow,int blood){
        maw(x,y,z,r,spin,a,ink,blood);
        for(int i=0;i<5;i++){
            double g=spin+i*Math.PI*2/5;
            beam(STREAK,p(x+Math.cos(g)*r*.7,y,z+Math.sin(g)*r*.7),p(x+Math.cos(g)*r*1.05,y+r*.28,z+Math.sin(g)*r*1.05),.04,glow,a,a*.2);
        }
    }
    private void hexBrand(double x,double y,double z,double r,double spin,double a,int glow,int core){
        double[] last=null,first=null;
        for(int i=0;i<=6;i++){
            double g=spin+i*Math.PI/3;
            double[] at=p(x+Math.cos(g)*r,y,z+Math.sin(g)*r);
            if(i==0)first=at;
            if(last!=null)beam(LINE,last,at,.04,glow,a,a);
            last=at;
        }
        if(first!=null)dot(x,y,z,r*.2,r*.2,core,a*.8);
    }
    private void blackSun(double x,double y,double z,double r,double spin,double a,int ink,int glow){
        ring(x,y,z,r*.35,.05,ink,a);
        for(int i=0;i<12;i++){
            double g=spin+i*Math.PI/6;
            beam(STREAK,p(x+Math.cos(g)*r*.4,y,z+Math.sin(g)*r*.4),p(x+Math.cos(g)*r,y,z+Math.sin(g)*r),.03,glow,a*.8,0);
        }
    }
    private void domainCross(double x,double y,double z,double r,double spin,double a,int glow,int blood){
        beam(LINE,p(x-r,y,z),p(x+r,y,z),.045,glow,a,a);
        beam(LINE,p(x,y,z-r),p(x,y,z+r),.045,glow,a,a);
        ring(x,y,z,r*.62,.035,blood,a*.85);
        for(int i=0;i<4;i++){
            double g=spin+i*Math.PI/2;
            ring(x+Math.cos(g)*r*.62,y,z+Math.sin(g)*r*.62,r*.18,.02,glow,a*.7);
        }
    }
    private void prison(double x,double y,double z,double r,double spin,double a,int ink,int blood){
        ring(x,y,z,r*.7,.03,ink,a);
        hoop(x,y,z,1,0,r*.7,.025,blood,a*.8);
        hoop(x,y,z,0,1,r*.7,.025,blood,a*.8);
        ring(x,y,z,r*(.25+.08*Math.sin(spin*2)),.02,ink,a);
    }
    private void iceCage(double x,double y,double z,double r,double spin,double a,int glow,int core){
        for(int i=0;i<6;i++){
            double g=spin+i*Math.PI/3,h=g+Math.PI/3;
            beam(LINE,p(x+Math.cos(g)*r,y,z+Math.sin(g)*r),p(x+Math.cos(h)*r,y,z+Math.sin(h)*r),.03,glow,a,a);
            beam(LINE,p(x,y,z),p(x+Math.cos(g)*r,y+r*.2,z+Math.sin(g)*r),.02,core,a*.7,a*.2);
        }
    }
    private void mineBrand(double x,double y,double z,double r,double a,int glow){
        hexBrand(x,y,z,r*.8,0,a,glow,0xFFFFFF);
        ring(x,y,z,r*.28,.03,0xFFFFFF,a);
    }
    private void lanceMark(double x,double y,double z,double fx,double fz,double r,double a,int glow,int core){
        beam(STREAK,p(x-fx*r,y,z-fz*r),p(x+fx*r*1.15,y,z+fz*r*1.15),.04,glow,a,a);
        ring(x,y,z,r*.4,.025,core,a*.8);
    }
    private void flameMark(double x,double y,double z,double r,double spin,double a,int blood,int glow){
        for(int i=0;i<5;i++){
            double g=spin+i*Math.PI*2/5;
            beam(STREAK,p(x,y,z),p(x+Math.cos(g)*r,y+r*.25,z+Math.sin(g)*r),.035,i%2==0?blood:glow,a,0);
        }
    }
    private void spiral(double x,double y,double z,double r,double spin,double a,int glow){
        double[] last=null;
        for(int i=0;i<=18;i++){
            double q=i/18.0,g=spin+q*8;
            double[] at=p(x+Math.cos(g)*r*q,y,z+Math.sin(g)*r*q);
            if(last!=null)beam(LINE,last,at,.025,glow,a,a*.4);
            last=at;
        }
    }
    private void fracture(double x,double y,double z,double r,double crack,double a,int blood){
        for(int i=0;i<6;i++){
            double g=i*1.7,d=r*(.3+.7*crack);
            beam(LINE,p(x+Math.cos(g)*r*.2,y,z+Math.sin(g)*r*.2),p(x+Math.cos(g)*d,y,z+Math.sin(g)*d),.02,blood,a*crack,0);
        }
    }

    private static int teeth(Page page){
        return switch(page){
            case WHITE_NOVA -> 6;
            case APOCALYPSE_ABYSS -> 8;
            case MULTIPLEX_MAGIC,GRAVITY_ABYSS,ANNIHILATION_SPHERE -> 10;
            case DARK_BULLET,LIGHTNING_BULLET -> 5;
            default -> 7;
        };
    }
    private static int rings(Page page){
        return switch(CrossReverieRules.category(page)){
            case WORLD_BUSTER -> 4;
            case BIOME_BUSTER,BOSS_BUSTER -> 3;
            default -> 2;
        };
    }
    private static int ink(Page page){
        return switch(page){
            case WHITE_NOVA,SHINING_LANCE,MAGIC_MINE -> 0xD7ECFF;
            case ABSOLUTE_ZERO,FREEZE_ZONE,CROSS_BLIZZARD -> 0x8ED4F0;
            case LIGHTNING_BULLET -> 0xF0A0E8;
            case FLARE_BURST,INFINITY_DETONATION -> 0xFF7A32;
            case HEAVENS_FALL -> 0x8A7A62;
            case AERO_SHREDDER -> 0xC6E27A;
            default -> 0x2A0818;
        };
    }
    private static int glow(Page page){
        return switch(page){
            case WHITE_NOVA,SHINING_LANCE,MAGIC_MINE -> 0xF4FBFF;
            case ABSOLUTE_ZERO,FREEZE_ZONE,CROSS_BLIZZARD -> 0xD8F6FF;
            case LIGHTNING_BULLET -> 0xFFE6FB;
            case FLARE_BURST,INFINITY_DETONATION -> 0xFFD27A;
            case APOCALYPSE_ABYSS -> 0xF0C4FF;
            case HEAVENS_FALL -> 0xE6D3B0;
            case AERO_SHREDDER -> 0xF4FFD0;
            default -> 0xC43A6A;
        };
    }
    private static int blood(Page page){
        return switch(page){
            case WHITE_NOVA,SHINING_LANCE -> 0xB9D8FF;
            case LIGHTNING_BULLET -> 0xFF6AD5;
            case FLARE_BURST,INFINITY_DETONATION -> 0xFF4A1A;
            default -> 0x8B1028;
        };
    }
}
