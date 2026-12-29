package dev.yucktheslime.tensurahearthwright.client.shadow;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
public final class DarkV48GeometryTest{
 static final GlowMesh m=new GlowMesh();
 static final DiabloFluidScenes scene=new DiabloFluidScenes(m);
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static int black(){int n=0;for(int i=0;i<m.quads[1]*4;i++){int c=m.argb[1][i];if(c>>>24>=245&&(c&0xffffff)<0x300000)n++;}return n;}
 static int q(){return m.quads[1]+m.quads[2];}
 static double min(int dim){double x=Double.POSITIVE_INFINITY;for(int i=dim;i<m.quads[1]*20;i+=5)x=Math.min(x,m.at[1][i]);return x;}
 static double max(int dim){double x=Double.NEGATIVE_INFINITY;for(int i=dim;i<m.quads[1]*20;i+=5)x=Math.max(x,m.at[1][i]);return x;}
 static double span(int dim){return max(dim)-min(dim);}
 static void draw(Page page,int phase,int age,int ticks,double r,double x,double y,double z){
  m.clear();scene.draw(page,phase,1,age,ticks,r,0,0,0,0,1,x,y,z);
  for(int l:new int[]{1,2}){check(m.quads[l]<(l==1?2200:5200),"quad budget");for(int i=0;i<m.quads[l]*20;i++)check(Float.isFinite(m.at[l][i]),"nonfinite");}
 }
 public static void main(String[] args){
  scene.camX=7;scene.camY=1;scene.camZ=0;scene.rx=1;scene.uy=1;scene.quality=.55;
  int count=0,peak=0;
  Page[] dark={Page.DARK_ARC_SEEK,Page.BLACK_HOLE_ARROW,Page.GRAVITY_ABYSS,Page.MULTIPLEX_MAGIC};
  for(Page page:dark)for(int age=0;age<100;age++){draw(page,0,age,100,2.8,0,1.87,-3.2);check(m.quads[1]==0,"premature solid during charge");check(q()>5,"missing chant glow");peak=Math.max(peak,q());count++;}
  for(int age=0;age<100;age++){draw(dark[0],2,age,100,2.8,0,5.62,0);if(age>26&&age<90){check(black()>20,"overhead gate not opaque");check(min(1)>2.5&&span(0)>5&&span(2)>5,"gate not overhead");}peak=Math.max(peak,q());count++;}
  draw(dark[0],3,6,14,2.8,0,1.87,-3.2);check(m.quads[1]==0&&q()>10,"crossing ripple not independent");
  draw(dark[0],3,6,14,0,0,0,0);check(q()==0,"native bonus hit creates fake vortex");
  for(int age=0;age<60;age++){draw(dark[1],2,age,60,0,0,1.62,24);if(age>=30&&age<55)check(black()>20,"arrow core absent");peak=Math.max(peak,q());count++;}
  for(int age=0;age<72;age++){draw(dark[2],2,age,72,10,0,3.5,25);if(age>1&&age<6)check(m.quads[1]==0&&q()>5,"rear seal glow missing");if(age>=6&&age<18)check(black()>20,"individual comet absent");if(age>=28&&age<42)check(q()==0,"individual fizzle violated");if(age>60)check(black()>20,"individual tendrils absent");peak=Math.max(peak,q());count++;}
  for(int age=0;age<44;age++){draw(dark[2],3,age,44,10,0,3.5,25);if(age>12&&age<28)check(black()>20,"individual vortex absent");peak=Math.max(peak,q());count++;}
  for(int age=0;age<144;age++){draw(dark[3],2,age,144,8,0,1.62,18);if(age>=8&&age<20)check(black()>20&&min(1)>2.5,"overhead gate absent");if(age>=22&&age<30)check(black()>20&&min(1)<2.5,"arrow up into gate absent");if(age>=62&&age<68)check(black()>20&&min(2)>1&&span(1)>1,"fired orb absent");if(age>=80&&age<100)check(black()>20&&min(2)>9&&max(2)<15&&span(1)>2.5&&min(1)<1.5,"Black Well absent");if(age>=104&&age<108)check(black()>20&&max(2)>25,"forward beam absent");if(age>=117&&age<142)check(q()==0,"fizzle beat violated");peak=Math.max(peak,q());count++;}
  for(int age=0;age<130;age++){draw(dark[3],3,age,130,8,0,1.62,18);if(age>30&&age<46)check(black()>50,"tendrils absent");if(age>80&&age<100)check(black()>50,"abyss vortex absent");peak=Math.max(peak,q());count++;}
  System.out.println("PASS "+count+" samples: chant glow, overhead gate, sky-launched arrow, gravity chain gate/arrow/orb/Black Well/beam, fizzle beat, tendrils and abyss vortex. peak "+peak+" quads.");
 }
}
