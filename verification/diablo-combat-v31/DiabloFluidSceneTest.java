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
       int ticks=phase==0?page.chargeTicks:phase==2?switch(page){case WHITE_NOVA->36;case ANNIHILATION_SPHERE->24;case INFINITY_DETONATION->18;default->44;}:36;
       int life=DiabloFluidScenes.visualLife(page,phase,ticks);
       for(double t=0;t<=life;t+=.75){
        m.clear();s.draw(page,phase,12345,t,ticks,page==Page.WHITE_NOVA?64:page==Page.INFINITY_DETONATION?16:0,0,0,0,0,1,0,0,13);
        int n=m.quads[GlowMesh.LIGHT];max=Math.max(max,n);
        int solid=m.quads[GlowMesh.SOLID];if(solid>2200)throw new AssertionError("Solid budget");
        for(int i=0;i<solid*20;i++)if(!Float.isFinite(m.at[GlowMesh.SOLID][i]))throw new AssertionError("Nonfinite solid vertex");
        if(page==Page.WHITE_NOVA&&phase==3&&t>=6&&t<30){
          if(solid==0)throw new AssertionError("Opaque Nova missing");
          boolean opaque=false;for(int i=0;i<solid*4;i++)if((m.argb[GlowMesh.SOLID][i]>>>24)==255)opaque=true;
          if(!opaque)throw new AssertionError("White Nova must obscure its interior");
        }else if(page!=Page.WHITE_NOVA&&solid!=0)throw new AssertionError("Unrelated opaque mesh");
        if(n>5200)throw new AssertionError("Over budget: "+page+" "+phase+" "+t+" "+n);
        for(int i=0;i<n*20;i++)if(!Float.isFinite(m.at[GlowMesh.LIGHT][i]))throw new AssertionError("Nonfinite vertex");
        if(t>=life&&n!=0)throw new AssertionError("Expired spell not empty");
        samples++;
       }
      }
     }
    }
    s.calm=true;m.clear();s.draw(Page.WHITE_NOVA,3,99,12,36,64,0,0,0,0,1,0,0,13);if(m.quads[GlowMesh.SOLID]!=0)throw new AssertionError("Reduced flash mode draws opaque blast");
    if(DiabloFluidScenes.whiteFront(24,64)!=64||DiabloFluidScenes.whiteFront(48,64)!=64)throw new AssertionError("White Nova native radius");
    if(DiabloFluidScenes.focusedOrb(0,24)<3||DiabloFluidScenes.focusedOrb(24,24)>1)throw new AssertionError("Boss orb compression");
    System.out.println("DIABLO FLUID PASS frames="+samples+" maxQuads="+max);
 }
}
