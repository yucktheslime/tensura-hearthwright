package dev.yucktheslime.tensurahearthwright.client.shadow;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
public final class DarkVfxGeometryTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static int black(GlowMesh m){int n=0;for(int i=0;i<m.quads[GlowMesh.SOLID]*4;i++){int c=m.argb[GlowMesh.SOLID][i];if((c>>>24)>=248&&(c&0xffffff)<0x300000)n++;}return n;}
 static int vertices(GlowMesh m){return 4*(m.quads[GlowMesh.SOLID]+m.quads[GlowMesh.LIGHT]);}
 static void finite(GlowMesh m){for(int list:new int[]{GlowMesh.SOLID,GlowMesh.LIGHT}){
  check(m.quads[list]<(list==GlowMesh.SOLID?2200:5200),"renderer cap exceeded");
  for(int i=0;i<m.quads[list]*4*5;i++)check(Float.isFinite(m.at[list][i]),"nonfinite");}}
 static double span(GlowMesh m,int dim){double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;for(int i=dim;i<m.quads[GlowMesh.SOLID]*20;i+=5){min=Math.min(min,m.at[GlowMesh.SOLID][i]);max=Math.max(max,m.at[GlowMesh.SOLID][i]);}return max-min;}
 static void setup(GlowPieces s){s.camX=7;s.camY=3;s.camZ=-9;s.rx=1;s.uy=1;s.quality=.55;}
 static void draw(DiabloFluidScenes s,GlowMesh m,Page page,int age,int ticks,int phase){m.clear();s.draw(page,phase,5,age,ticks,10,0,0,0,0,1,0,1.4,20);finite(m);}
 public static void main(String[] args){
  GlowMesh m=new GlowMesh();DiabloFluidScenes s=new DiabloFluidScenes(m);setup(s);int max=0;
  for(int age=0;age<100;age++){draw(s,m,Page.DARK_ARC_SEEK,age,100,2);check(vertices(m)>100,"bow disappeared before expiry");if(age<90)check(black(m)>50,"bow nonopaque");max=Math.max(max,vertices(m));}
  draw(s,m,Page.DARK_ARC_SEEK,50,100,2);check(span(m,1)>5,"bow too short");check(span(m,0)>1,"bow too thin from rear");
  for(int age=0;age<12;age++){draw(s,m,Page.BLACK_HOLE_ARROW,age,12,2);check(black(m)>50,"arrow no solid");check(span(m,2)>2,"arrow too short");max=Math.max(max,vertices(m));}
  for(int age=0;age<72;age++){draw(s,m,Page.GRAVITY_ABYSS,age,72,2);check(black(m)>100,"well no opaque tear");check(span(m,2)<.0001,"well not planar");max=Math.max(max,vertices(m));}
  check(DiabloFluidScenes.visualLife(Page.GRAVITY_ABYSS,3,8)==44,"well linger too short");
  for(int age=0;age<96;age++){draw(s,m,Page.MULTIPLEX_MAGIC,age,96,2);max=Math.max(max,vertices(m));if(age>=66)check(vertices(m)==0,"quiet beat unexpectedly renders");}
  draw(s,m,Page.MULTIPLEX_MAGIC,56,96,2);check(black(m)>100,"beam no opaque void geometry");check(span(m,2)>10,"beam never reached target");
  DiabloHitScenes h=new DiabloHitScenes(m);setup(h);
  for(int age=0;age<72;age++){m.clear();h.draw(Page.MULTIPLEX_MAGIC,5,age,2,1,3,2.5,4,true);finite(m);
   if(age<20)check(vertices(m)==0,"hit quiet beat broken");if(age>=28&&age<55)check(black(m)>8,"no body tear"); max=Math.max(max,vertices(m));}
  m.clear();h.draw(Page.MULTIPLEX_MAGIC,5,35,2,1,3,2.5,4,false);check(vertices(m)==0,"wound on dead target");
  System.out.println("PASS 252+ pure geometry frames; bow persists 100t and >5 blocks; true solid arrow; planar opacity; 44t lingering well; 56t beam to target; quiet beat; surviving hit tear. Max vertices "+max);
 }
}
