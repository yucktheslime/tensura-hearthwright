package dev.yucktheslime.tensurahearthwright.client.shadow;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

public final class DiabloHitSceneTest {
  public static void main(String[] args){
    GlowMesh mesh=new GlowMesh();DiabloHitScenes scenes=new DiabloHitScenes(mesh);
    scenes.camX=5;scenes.camY=4;scenes.camZ=-8;scenes.rx=1;scenes.uy=1;
    int samples=0,max=0;
    for(Page p:Page.values()){
      if(p==Page.FLIGHT)continue;
      int visible=0;
      for(double quality:new double[]{.18,.32,.46})for(double age=0;age<=DiabloHitScenes.life(p);age+=.5){
        mesh.clear();scenes.quality=quality;scenes.draw(p,1234,age,0,0,0,1.2,2.4,true);
        int n=mesh.quads[GlowMesh.LIGHT]+mesh.quads[GlowMesh.SOLID];max=Math.max(n,max);samples++;
        if(n>320)throw new AssertionError("hit mesh budget "+p+" "+n);
        if(n>0)visible++;
        if(mesh.quads[GlowMesh.SOLID]!=0&&p!=Page.ABSOLUTE_ZERO&&p!=Page.FREEZE_ZONE&&p!=Page.CROSS_BLIZZARD&&p!=Page.GRAVITY_ABYSS&&p!=Page.BLACK_WELL&&p!=Page.MULTIPLEX_MAGIC)throw new AssertionError("unexpected solid art "+p);
        if(age>10&&age<20&&(p==Page.ABSOLUTE_ZERO||p==Page.BLACK_WELL)&&mesh.quads[GlowMesh.SOLID]==0)throw new AssertionError("missing solid ice or pressure fractures");
        for(int list:new int[]{GlowMesh.LIGHT,GlowMesh.SOLID})for(int i=0;i<mesh.quads[list]*20;i++)if(!Float.isFinite(mesh.at[list][i]))throw new AssertionError("non-finite hit geometry "+p);
      }
      if(visible<5)throw new AssertionError("missing hit art "+p);
    }
    if(DiabloHitScenes.life(Page.ABSOLUTE_ZERO,-80)!=80||DiabloHitScenes.life(Page.ABSOLUTE_ZERO,-1)!=24||
       DiabloHitScenes.life(Page.FREEZE_ZONE,12)!=12)throw new AssertionError("Status-specific hit lifetime");
    for(int age:new int[]{8,36,65,75}){
        mesh.clear();scenes.draw(Page.ABSOLUTE_ZERO,56,age,0,0,0,1.2,2.4,true,-80);
        if(mesh.quads[GlowMesh.LIGHT]==0||mesh.quads[GlowMesh.SOLID]==0||mesh.quads[GlowMesh.LIGHT]+mesh.quads[GlowMesh.SOLID]>320)throw new AssertionError("Freezia frost persists through slow duration "+age);
    }
    mesh.clear();scenes.draw(Page.ABSOLUTE_ZERO,56,80,0,0,0,1.2,2.4,true,-80);
    if(mesh.quads[GlowMesh.LIGHT]+mesh.quads[GlowMesh.SOLID]!=0)throw new AssertionError("Freezia ends with actual status");
    DiabloFluidScenes nova=new DiabloFluidScenes(mesh);nova.camX=5;nova.camY=5;nova.camZ=-10;nova.rx=1;nova.uy=1;nova.quality=.46;
    mesh.clear();nova.draw(Page.WHITE_NOVA,2,99,32,64,64,0,0,0,0,1,0,0,8);
    double expected=dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.whiteNovaPath(32,64,-.40,1.52,.82,0,0,8)[1]-nova.camY;
    for(int i=0;i<mesh.quads[GlowMesh.LIGHT]*20;i+=5){
      float height=mesh.at[GlowMesh.LIGHT][i+1];
      if(Math.abs(height-expected)>3.0)throw new AssertionError("White Nova has a trail or floor art "+height);
    }
    System.out.println("DIABLO HIT VFX PASS frames="+samples+" maxQuads="+max+" no-trail Nova");
  }
}
