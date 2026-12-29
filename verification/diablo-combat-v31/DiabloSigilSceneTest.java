package dev.yucktheslime.tensurahearthwright.client.shadow;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import java.util.*;
public final class DiabloSigilSceneTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args){
  GlowMesh mesh=new GlowMesh();
  DiabloSigilScenes scene=new DiabloSigilScenes(mesh);
  scene.camX=8;scene.camY=4;scene.camZ=-6;scene.rx=1;scene.uy=1;scene.quality=.55;
  Set<Long> hashes=new HashSet<>();
  int pages=0;
  for(Page page:Page.values()){
   if(page==Page.FLIGHT)continue;
   mesh.clear();
   int ticks=Math.max(12,page.chargeTicks);
   scene.draw(page,0,17,Math.min(10,ticks-1),ticks,2,0,0,0,0,1,0,1.5,8);
   if(page==Page.MATOI_IZUNA||page==Page.DARK_PRESS){
    check(mesh.quads[1]+mesh.quads[2]==0,"locked look gained a new sigil "+page);
    continue;
   }
   check(mesh.quads[2]>20,"missing readable sigil "+page);
   check(mesh.quads[1]+mesh.quads[2]<1800,"sigil budget "+page);
   long h=17;
   for(int i=0;i<mesh.quads[2]*20;i++){check(Float.isFinite(mesh.at[2][i]),"nonfinite "+page);h=h*31+Float.floatToIntBits(mesh.at[2][i]);}
   check(hashes.add(h),"sigil geometry collided "+page);
   double early=span(mesh);
   mesh.clear();scene.draw(page,0,17,2,ticks,2,0,0,0,0,1,0,1.5,8);
   check(span(mesh)<=early+.05,"reveal did not grow "+page);
   pages++;
  }
  check(DiabloSigilScenes.scale(Page.MULTIPLEX_MAGIC)>DiabloSigilScenes.scale(Page.DARK_BULLET)*3,"boss sigil not larger than quick cast");
  check(DiabloSigilScenes.scale(Page.WHITE_NOVA)>DiabloSigilScenes.scale(Page.MULTIPLEX_MAGIC),"biome sigil not wider than boss");
  check(DiabloSigilScenes.scale(Page.APOCALYPSE_ABYSS)<DiabloSigilScenes.scale(Page.WHITE_NOVA),"apocalypse sigil not boss-sized");
  check(CrossReverieRules.category(Page.MULTIPLEX_MAGIC)==CrossReverieRules.UltimateCategory.BOSS_BUSTER,"tier mismatch");
  System.out.println("PASS "+pages+" distinct animated sigils; locked Matoi/Dark Press untouched");
 }
 static double span(GlowMesh mesh){
  double lo=1e9,hi=-1e9;
  for(int i=0;i<mesh.quads[2]*20;i+=5){lo=Math.min(lo,mesh.at[2][i]);hi=Math.max(hi,mesh.at[2][i]);}
  return hi-lo;
 }
}
