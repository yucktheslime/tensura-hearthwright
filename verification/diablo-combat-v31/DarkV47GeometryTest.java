package dev.yucktheslime.tensurahearthwright.client.shadow;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
public final class DarkV47GeometryTest{
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static final GlowMesh m=new GlowMesh();
 static final DiabloFluidScenes scene=new DiabloFluidScenes(m);
 static int black(){int n=0;for(int i=0;i<m.quads[1]*4;i++){int c=m.argb[1][i];if(c>>>24>=245&&(c&0xffffff)<0x1e0000)n++;}return n;}
 static int quads(){return m.quads[1]+m.quads[2];}
 static void finite(){for(int list:new int[]{1,2}){check(m.quads[list]<(list==1?2200:5200),"renderer cap");for(int i=0;i<m.quads[list]*20;i++)check(Float.isFinite(m.at[list][i]),"nonfinite");}}
 static double min(int dim){double x=Double.POSITIVE_INFINITY;for(int i=dim;i<m.quads[1]*20;i+=5)x=Math.min(x,m.at[1][i]);return x;}
 static double max(int dim){double x=Double.NEGATIVE_INFINITY;for(int i=dim;i<m.quads[1]*20;i+=5)x=Math.max(x,m.at[1][i]);return x;}
 static double span(int dim){return max(dim)-min(dim);}
 static void draw(Page page,int phase,int age,int ticks,double x,double y,double z){m.clear();scene.draw(page,phase,1,age,ticks,10,0,0,0,0,1,x,y,z);finite();}
 public static void main(String[] args){
 scene.camX=scene.camY=scene.camZ=0;scene.rx=1;scene.uy=1;scene.quality=.55;
 int mx=0;
 for(int age=0;age<100;age++){draw(Page.DARK_ARC_SEEK,2,age,100,0,5.02,1.8);check(quads()>100,"gate failed");if(age<90)check(black()>100,"bow transparent");mx=Math.max(mx,quads());}
 draw(Page.DARK_ARC_SEEK,2,50,100,0,5.02,1.8);check(min(1)>2.0,"bow below or at caster torso");check(span(0)>4.0&&span(2)>2.0,"bow not visibly sideways");check(m.quads[2]>80,"missing above-player seal");
 for(int age=0;age<38;age++){draw(Page.BLACK_HOLE_ARROW,2,age,38,0,1.5,24);if(age<8)check(m.quads[1]==0&&m.quads[2]>80,"standalone seal-only intro not staged");else{check(black()>80,"arrow not solid");check(span(2)>2&&span(2)<4.2,"bow accidentally rendered in arrow");}mx=Math.max(mx,quads());}
 for(int age=0;age<72;age++){draw(Page.GRAVITY_ABYSS,2,age,72,0,5,25);check(black()>100,"missing opaque well");check(span(2)<1e-6,"well not planar");check(Math.abs(min(2)-25)<1e-6,"wrong well center");mx=Math.max(mx,quads());}
 check(DiabloFluidScenes.visualLife(Page.GRAVITY_ABYSS,3,8)>=44,"well aftermath too short");
 for(int age=0;age<96;age++){draw(Page.MULTIPLEX_MAGIC,2,age,96,0,2,18);if(age>=67)check(quads()==0,"quiet stage disrupted");mx=Math.max(mx,quads());}
 draw(Page.MULTIPLEX_MAGIC,2,56,96,0,2,18);check(black()>100,"beam not opaque");check(max(2)>39&&span(2)>24,"beam corridor wrong");
 DiabloHitScenes h=new DiabloHitScenes(m);h.camX=0;h.camY=0;h.camZ=0;h.rx=1;h.uy=1;h.quality=.55;
 for(int age=0;age<72;age++){m.clear();h.draw(Page.MULTIPLEX_MAGIC,1,age,0,0,0,3,5,true);finite();check(quads()<=320,"hit cap "+quads());if(age<20)check(quads()==0,"wound too early");if(age>=28&&age<58){check(black()>500,"solid black leak missing");check(span(0)>6&&span(2)>6,"black leak too small");check(m.quads[2]>90,"crimson aura too weak");}mx=Math.max(mx,quads());}
 m.clear();h.draw(Page.MULTIPLEX_MAGIC,1,35,0,0,0,3,5,false);check(quads()==0,"wound on dead mob");
 System.out.println("PASS 378 native geometry samples: above tilted bow+seal, staged standalone seal/arrow, planar raised well, 40-block beam, quiet, thick black actual survivor jets; peak "+mx+" quads, per-hit <=320");
 }
}
