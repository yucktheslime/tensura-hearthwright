package dev.yucktheslime.tensurahearthwright.client.shadow;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

/** Exercises the exact native renderer geometry before any OpenGL calls. */
public final class DiabloFluidSceneTest {
 public static void main(String[] args){
    GlowMesh m=new GlowMesh();DiabloFluidScenes s=new DiabloFluidScenes(m);
    s.camX=9;s.camY=6;s.camZ=-12;s.rx=1;s.ux=0;s.uy=1;
    int samples=0,max=0;
    for(Page page:Page.values()){if(page==Page.FLIGHT)continue;
     for(double quality:new double[]{.28,.42,.55}){
      s.quality=quality;
      for(int phase:new int[]{0,2,3}){
       int ticks=phase==0?page.chargeTicks:phase==2?switch(page){case WHITE_NOVA->64;case ANNIHILATION_SPHERE->80;case CROSS_BLIZZARD->14;case FLARE_BURST->12;case INFINITY_DETONATION->18;case APOCALYPSE_ABYSS->160;case MATOI_IZUNA->58;case DARK_ARC_SEEK->100;case BLACK_WELL->72;case GRAVITY_ABYSS,MULTIPLEX_MAGIC->144;case ABYSSAL_THRONE->200;case BLACK_HOLE_ARROW->60;default->44;}:page==Page.MATOI_IZUNA?46:36;
       int life=DiabloFluidScenes.visualLife(page,phase,ticks);
       for(double t=0;t<=life;t+=.75){
        m.clear();s.draw(page,phase,12345,t,ticks,page==Page.WHITE_NOVA?64:page==Page.CROSS_BLIZZARD?16:page==Page.INFINITY_DETONATION?16:page==Page.APOCALYPSE_ABYSS?10:page==Page.ABYSSAL_THRONE?48:page==Page.MATOI_IZUNA?5:page==Page.MAGIC_MINE?3.5:0,0,0,0,0,1,0,0,13);
        int n=m.quads[GlowMesh.LIGHT];max=Math.max(max,n);
        int solid=m.quads[GlowMesh.SOLID];if(solid>2200)throw new AssertionError("Solid budget");
        for(int i=0;i<solid*20;i++)if(!Float.isFinite(m.at[GlowMesh.SOLID][i]))throw new AssertionError("Nonfinite solid vertex");
        if(page==Page.WHITE_NOVA&&phase==3&&t>=6&&t<30){
          if(solid==0)throw new AssertionError("Opaque Nova missing");
          boolean opaque=false;for(int i=0;i<solid*4;i++)if((m.argb[GlowMesh.SOLID][i]>>>24)==255)opaque=true;
          if(!opaque)throw new AssertionError("White Nova must obscure its interior");
        }else if(page==Page.APOCALYPSE_ABYSS&&phase==3&&t>=4&&t<=12){
          boolean opaque=false;for(int i=0;i<solid*4;i++)if((m.argb[GlowMesh.SOLID][i]>>>24)==255)opaque=true;
          if(!opaque)throw new AssertionError("Apocalypse Abyss must have opaque white core");
        }else if(page==Page.MATOI_IZUNA&&phase==3&&t>=7&&t<25){
          if(solid==0)throw new AssertionError("Matoi opaque column missing");
          boolean opaque=false;for(int i=0;i<solid*4;i++)if((m.argb[GlowMesh.SOLID][i]>>>24)==255)opaque=true;
          if(!opaque)throw new AssertionError("Matoi column is transparent");
        }else if(!(page==Page.MATOI_IZUNA&&phase==3)&&page!=Page.WHITE_NOVA&&page!=Page.APOCALYPSE_ABYSS&&page!=Page.ANNIHILATION_SPHERE&&page!=Page.DARK_PRESS&&!(page==Page.FLARE_BURST&&phase==3)&&page!=Page.NARAKU&&!((page==Page.ABSOLUTE_ZERO||page==Page.CROSS_BLIZZARD||page==Page.MAGIC_MINE||page==Page.FREEZE_ZONE)&& (phase==2||phase==3))&&!(page==Page.DARK_BULLET&&phase==2)&&!(page==Page.HEAVENS_FALL&&(phase==2||phase==3))&&page!=Page.MULTIPLEX_MAGIC&&page!=Page.ABYSSAL_THRONE&&page!=Page.DARK_ARC_SEEK&&page!=Page.BLACK_HOLE_ARROW&&page!=Page.GRAVITY_ABYSS&&page!=Page.BLACK_WELL&&solid!=0)throw new AssertionError("Unrelated opaque mesh "+page+" phase="+phase);
        if(n>5200)throw new AssertionError("Over budget: "+page+" "+phase+" "+t+" "+n);
        for(int i=0;i<n*20;i++)if(!Float.isFinite(m.at[GlowMesh.LIGHT][i]))throw new AssertionError("Nonfinite vertex");
        if(t>=life&&n!=0)throw new AssertionError("Expired spell not empty");
        samples++;
       }
      }
     }
    }
    // Exact wide-zone and tier-three geometry samples, separate from ordinary pages.
    for(double q:new double[]{.28,.42,.55}){s.quality=q;for(int i=1;i<75;i++){
       m.clear();s.draw(Page.NARAKU,2,314,i,72,12,0,0,0,0,1,0,0,13);
       if(i<72&&m.quads[GlowMesh.SOLID]>2200)throw new AssertionError("Naraku mesh bound");
       m.clear();s.draw(Page.ABSOLUTE_ZERO,3,516,i,44,16,0,0,0,0,1,0,0,0);
       if(m.quads[GlowMesh.SOLID]>2200)throw new AssertionError("Freezia mesh bound");
    }}
    s.calm=true;m.clear();s.draw(Page.WHITE_NOVA,3,99,12,36,64,0,0,0,0,1,0,0,13);if(m.quads[GlowMesh.SOLID]!=0)throw new AssertionError("Reduced flash mode draws opaque blast");
    m.clear();s.draw(Page.APOCALYPSE_ABYSS,3,99,8,64,10,0,0,0,0,1,0,0,13);if(m.quads[GlowMesh.SOLID]!=0)throw new AssertionError("Reduced flash mode draws domain core");
    m.clear();s.draw(Page.MATOI_IZUNA,3,99,14,46,5,0,0,0,0,1,0,0,13);if(m.quads[GlowMesh.SOLID]!=0)throw new AssertionError("Reduced flash draws opaque lightning column");
    if(DiabloFluidScenes.whiteFront(24,64)!=64||DiabloFluidScenes.whiteFront(48,64)!=64)throw new AssertionError("White Nova native radius");
    if(DiabloFluidScenes.focusedOrb(0,24)<3||DiabloFluidScenes.focusedOrb(24,24)>1)throw new AssertionError("Boss orb compression");
    System.out.println("DIABLO FLUID PASS frames="+samples+" maxQuads="+max);
 }
}
