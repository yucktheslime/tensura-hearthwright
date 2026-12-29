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
  for(Page page:dark)for(int age=0;age<100;age++){draw(page,0,age,100,2.8,0,1.87,-3.2);check(m.quads[1]==0,"premature mirror/bow/well during charge");check(q()>10,"missing subtle hand sigil");peak=Math.max(peak,q());count++;}
  for(int age=0;age<100;age++){draw(dark[0],2,age,100,2.8,0,1.87,-3.2);check(span(2)<.013,"mirror not a flat plane");check(Math.abs(min(2)+3.2)<.008,"not behind caster");if(age>10&&age<90){check(black()>250,"mirror not opaque");check(span(0)>5.4&&span(1)>5.4,"mirror not giant");}peak=Math.max(peak,q());count++;}
  draw(dark[0],3,6,14,2.8,0,1.87,-3.2);check(m.quads[1]==0&&q()>30,"crossing ripple not independent");
  draw(dark[0],3,6,14,0,0,0,0);check(q()==0,"native bonus hit creates fake mirror");
  for(int age=0;age<38;age++){draw(dark[1],2,age,38,2,0,1.62,24);if(age<8)check(m.quads[1]==0&&q()>100,"independent arrow seal absent");else check(span(2)>2&&span(2)<4.2,"non-arrow geometry");peak=Math.max(peak,q());count++;}
  for(int age=0;age<72;age++){draw(dark[2],2,age,72,10,0,5,25);if(age<8)check(m.quads[1]==0&&q()>100,"well before cast seal");else{check(span(2)<1e-6&&Math.abs(min(2)-25)<1e-6,"well not planar or wrong target");check(black()>100,"well nonopaque");}peak=Math.max(peak,q());count++;}
  for(int age=0;age<144;age++){draw(dark[3],2,age,144,12,0,1.62,18);if(age<30)check(max(2)<-3.1,"forward solid before mirror stage complete");if(age>=116)check(q()==0,"quiet beat violated");peak=Math.max(peak,q());count++;}
  draw(dark[3],2,34,144,12,0,1.62,18);check(max(2)<-3.1,"arrow seal opaque or premature well");
  draw(dark[3],2,70,144,12,0,1.62,18);var g=DiabloFluidScenes.comboGeometry(0,0,0,1.62,0,1,0,1.62,18);check(g.well()[2]>0&&g.well()[2]<18&&max(2)>g.well()[2]&&max(2)<18,"raised tilted well must remain in front of enemy");
  draw(dark[3],2,86,144,12,0,1.62,18);check(black()>500,"three-stage solid geometry absent");
  draw(dark[3],2,100,144,12,0,1.62,18);check(max(2)>=g.end()[2]-.1&&span(2)>24&&g.beamDir()[1]<0,"descending beam corridor incomplete");
  System.out.println("PASS "+count+" samples: neutral charge, upright opaque rear mirror, independent crossing pulse, standalone arrow/well seals, phased combo 0/30/60/74/100, quiet after116. peak "+peak+" quads.");
 }
}
