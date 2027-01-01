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
  for(int l:new int[]{1,2}){check(m.quads[l]<(l==1?2200:5200),"quad budget "+page+" "+phase+" "+age+" "+l);for(int i=0;i<m.quads[l]*20;i++)check(Float.isFinite(m.at[l][i]),"nonfinite");}
 }
 public static void main(String[] args){
  scene.camX=7;scene.camY=1;scene.camZ=0;scene.rx=1;scene.uy=1;scene.quality=.55;
  int count=0,peak=0;
  Page[] dark={Page.DARK_ARC_SEEK,Page.BLACK_HOLE_ARROW,Page.BLACK_WELL,Page.GRAVITY_ABYSS,Page.MULTIPLEX_MAGIC};
  for(Page page:dark)for(int age=0;age<100;age++){draw(page,0,age,100,2.8,0,1.87,-3.2);check(m.quads[1]==0,"premature solid during charge");check(q()>5,"missing chant glow");peak=Math.max(peak,q());count++;}
  for(int age=0;age<100;age++){draw(dark[0],2,age,100,2.8,0,1.62,4);if(age>26&&age<90){check(black()>20,"forward gate not opaque");check(min(2)>1.5&&span(2)<4&&span(0)>5&&span(1)>5,"gate not upright in front");}peak=Math.max(peak,q());count++;}
  draw(dark[0],3,6,14,2.8,0,1.87,-3.2);check(m.quads[1]==0&&q()>10,"crossing ripple not independent");
  draw(dark[0],3,6,14,0,0,0,0);check(q()==0,"native bonus hit creates fake vortex");
  for(int age=0;age<60;age++){draw(dark[1],2,age,60,0,0,1.62,24);if(age>=30&&age<55)check(black()>20,"arrow core absent");peak=Math.max(peak,q());count++;}
  for(int age=0;age<72;age++){draw(dark[2],2,age,72,9,0,0,20);if(age>=10){check(black()>20,"Black Well absent");check(span(2)<.1&&span(0)>4&&span(1)>4,"Black Well is not a flat disc");}peak=Math.max(peak,q());count++;}
  for(int age=0;age<20;age++){draw(dark[2],3,age,20,9,0,0,20);peak=Math.max(peak,q());count++;}
  for(int age=0;age<144;age++){draw(dark[3],2,age,144,8,0,1.62,18);if(age>=8&&age<20)check(black()>20&&min(1)>2.5,"overhead gate absent");if(age>=22&&age<30)check(black()>20&&min(1)<2.5,"arrow up into gate absent");if(age>=62&&age<68)check(black()>20&&min(2)>1&&span(1)>1,"fired orb absent");if(age>=80&&age<100)check(black()>20&&min(2)>9&&max(2)<15&&span(1)>2.5&&min(1)<1.5,"Black Well absent");if(age>=104&&age<108)check(black()>20&&max(2)>25,"forward beam absent");if(age>=117&&age<140)check(q()==0,"fizzle beat violated");peak=Math.max(peak,q());count++;}
  for(int age=0;age<130;age++){draw(dark[3],3,age,130,8,0,1.62,18);if(age>4&&age<46)check(black()>50,"tendrils absent");if(age>80&&age<100)check(black()>50,"abyss vortex absent");peak=Math.max(peak,q());count++;}
  // Stacked sigils: each charge adds geometry, and a ladder release fires all of them together.
  int prev=0;for(int t:new int[]{12,30,55,80}){draw(dark[0],0,t,180,0,0,0,0);check(q()>prev,"sigil "+t+" not stacked");prev=q();count++;}
  draw(dark[0],0,80,180,3,0,0,0);check(q()<prev,"capped ladder shows locked sigil");
  draw(dark[3],2,2,144,8,0,1.62,18);int solo=q();
  scene.ladderRelease=true;draw(dark[3],2,2,144,8,0,1.62,18);check(q()>solo+100,"ladder release did not fire every sigil");scene.ladderRelease=false;
  double raised=dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.forwardGateY(1.62,0);
  for(int age=12;age<90;age++){draw(dark[0],2,age,100,2.8,0,raised,4);check(black()>20,"raised gate missing");}
  check(dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.forwardGateCross(0,1.62,0,0,1.62,8,0,raised,4,0,1),"forward shot misses raised gate");
  for(int age=0;age<26;age++){scene.gateArrows=new double[][]{{0,raised,4},{-6,1,19},{-3,1,17},{0,1,16},{3,1,17},{6,1,19}};draw(dark[0],3,age,26,.25,0,1,16);check(black()>20,"gate arrow copies missing");peak=Math.max(peak,q());count++;}
  scene.gateArrows=null;
  double[][] five=new double[8][];for(int i=0;i<8;i++)five[i]=new double[]{(i-3.5)*3,1,18};
  scene.copies=five;
  for(int age=0;age<120;age++){draw(Page.MULTIPLEX_MAGIC,2,age,120,8.5,0,1,18);if(age>12)check(m.quads[1]>20&&max(2)<6,"portal missing");peak=Math.max(peak,q());count++;}
  draw(Page.MULTIPLEX_MAGIC,2,121,120,8.5,0,1,18);check(q()==0,"expired portal remains");
  for(int s=0;s<46;s++){scene.sinceSplit=s;draw(Page.MULTIPLEX_MAGIC,2,110+s,120,8.5,0,1,18);if(s>12)check(max(2)<8||q()==0,"entity copies drawn twice");peak=Math.max(peak,q());count++;}
  double[][][] live=new double[8][][];for(int i=0;i<8;i++)live[i]=new double[][]{{(i-3.5)*3,2,12},{(i-3.5)*3,2,11},{(i-3.5)*3,2,9},{(i-3.5)*2,2,7}};
  scene.liveCopies=live;
  for(int s=0;s<46;s++){scene.sinceSplit=s;draw(Page.MULTIPLEX_MAGIC,2,110+s,120,8.5,0,1,18);check(black()>100&&max(2)>11&&span(0)>15,"comet trail missing on cloned projectile");peak=Math.max(peak,q());count++;}
  draw(Page.MULTIPLEX_MAGIC,3,2,90,8.5,0,1,18);check(black()>100,"late copy lost its trail");
  scene.liveCopies=new double[0][][];
  scene.virtualCopies=true;
  for(int s=0;s<46;s++){scene.sinceSplit=s;draw(Page.MULTIPLEX_MAGIC,2,28+s,120,8.5,0,1,18);if(s>16&&s<26)check(span(0)>10,"copies missing "+span(0)+" "+s);peak=Math.max(peak,q());count++;}
  scene.sinceSplit=-1;scene.virtualCopies=false;
  for(int age=0;age<20;age++){draw(Page.MULTIPLEX_MAGIC,3,age,20,1,0,1,18);if(age<8)check(m.quads[1]>20&&max(2)<6,"empty close missing");peak=Math.max(peak,q());count++;}
  scene.chainVictims=five;
  for(int age=0;age<74;age++){draw(Page.MULTIPLEX_MAGIC,3,age,74,8.5,0,1,18);check(q()==0,"multiplex aftermath draws a well or vortex");peak=Math.max(peak,q());count++;}
  scene.chainVictims=new double[0][];
  scene.copies=new double[0][];
  System.out.println("PASS "+count+" samples: chant glow, overhead gate, sky-launched arrow, gravity chain gate/arrow/orb/Black Well/beam, fizzle beat, tendrils and abyss vortex. peak "+peak+" quads.");
 }
}
