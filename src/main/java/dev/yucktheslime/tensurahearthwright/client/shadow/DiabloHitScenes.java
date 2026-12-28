package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

/** Native accepted-hit reaction art, independent of the central casting shapes.
 * All paths are world-space around the observed victim; no model/physics mutations. */
public final class DiabloHitScenes extends GlowPieces {
    public DiabloHitScenes(GlowMesh mesh){super(mesh);}
    public static int life(Page page){return switch(page){
        case ABSOLUTE_ZERO,FLARE_BURST,INFINITY_DETONATION->60;
        case BLACK_HOLE_ARROW,GRAVITY_ABYSS,DARKNESS_LANCE,NARAKU->44;
        case DARK_PRESS,APOCALYPSE_ABYSS,SHINING_LANCE,ANNIHILATION_SPHERE->36;
        case WHITE_NOVA,DARK_ARC_SEEK->28;
        default->0;
    };}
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
    public void draw(Page page,int nonce,double age,double x,double y,double z,double width,double height,boolean survived){
        int lifetime=life(page);if(lifetime<=0||!Double.isFinite(age)||age<0||age>=lifetime)return;
        t=clock=age;life=lifetime;seed=nonce;
        double r=bound(width*.85,.42,3),h=bound(height,.55,7),in=ease((age+1)/3),out=1-ease((age-(lifetime-15))/15),a=in*out;
        double pulse=1-ease(age/16),opening=out(0,12);
        double cy=y+h*.52;
        if(!survived)a*=.65;
        switch(page){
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
            case ABSOLUTE_ZERO -> {
                // Actual frozen victim: crystalline icy spears surrounding the body,
                // gradually thinning as the demonstrated freeze continues.
                for(int i=0;i<many(24);i++){
                    double g=i*2.399963,r0=r*(.70+.45*rnd(i,4)),ht=h*(.45+.68*rnd(i,5))*opening;
                    double sx=x+Math.cos(g)*r0,sz=z+Math.sin(g)*r0;
                    beam(STREAK,p(sx,y-.08,sz),p(sx+Math.cos(g)*.12,y+ht,sz+Math.sin(g)*.12),.10+r*.07,0x78DCFF,a*.90,a*.55);
                    beam(LINE,p(sx,y,sz),p(sx,y+ht*.87,sz),.028,0xE6FAFF,a*.74,a*.24);
                }
                ring(x,y+.08,z,r*1.4,.13,0xB4E7FF,a*.72);dot(x,cy,z,r*.85,h*.52,0xA1DFFF,a*.19);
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
                wrap(x,y,z,r*(2.1-1.05*ease(age/35)),h*1.20,a*.98,0xBA82FF,2);
                for(int ax=0;ax<3;ax++){double q=clamp((age-ax*6)/23);if(q>0&&q<1)ring(x,y+.1+ax*.23,z,r*(2.4-1.6*q),.07,0xAE61FF,a*q*(1-q)*3);}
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
                for(int i=0;i<many(12);i++){double g=i*6.283/many(12),rr=r*1.3;beam(LINE,p(x+Math.cos(g)*rr,y,z+Math.sin(g)*rr),p(x+Math.cos(g)*rr,y+h*1.2,z+Math.sin(g)*rr),.05,0x73B2DE,a*.55,a*.55);}
                wrap(x,y,z,r*1.1,h,a*.9,0x8BB8DB,2);
                ring(x,y+.08,z,r*1.35,.075,0x88EEFF,a*.7);
            }
            case ANNIHILATION_SPHERE -> {
                wrap(x,y-.08,z,r*(2.1-1.0*ease(age/22)),h*1.22,a,0xE172FF,2);
                ring(x,y+.1,z,r*(2.5-1.7*ease(age/22)),.14,0xD394FF,a);
                fan(x,cy,z,r*2.2,h,a*.8,0xAC48E0);
            }
            case APOCALYPSE_ABYSS -> {
                for(int i=0;i<4;i++){final double g=i*Math.PI/2;thread(q->{double d=r*(2.4-1.9*q);return p(x+Math.cos(g)*d,y+h*Math.sin(q*Math.PI),z+Math.sin(g)*d);},q->a*Math.sin(Math.PI*q),22,.105,0xFFD27A);}
                ring(x,y+.1,z,r*(2.0-.75*opening),.12,0xFFF4B6,a*.85);
            }
            case WHITE_NOVA -> {
                // Strictly post-hit only, never a trail on the descending star.
                fan(x,cy,z,r*3.0,h*1.45,a*.55,0xF3F8FF);
                dot(x,cy,z,r*1.1,h*.7,0xE2F4FF,pulse*.65);
            }
            default -> {}
        }
    }
}
