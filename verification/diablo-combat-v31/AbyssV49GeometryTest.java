package dev.yucktheslime.tensurahearthwright.client.shadow;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles;
public final class AbyssV49GeometryTest {
 static final GlowMesh mesh=new GlowMesh();
 static final DiabloHitScenes hit=new DiabloHitScenes(mesh);
 static final DiabloFluidScenes scene=new DiabloFluidScenes(mesh);
 static void assertThat(boolean c,String m){if(!c)throw new AssertionError(m);}
 static int q(){return mesh.quads[1]+mesh.quads[2];}
 static int opaque(){int n=0;for(int i=0;i<mesh.quads[1]*4;i++){int c=mesh.argb[1][i];if((c>>>24)>=245&&(c&0xffffff)==0)n++;}return n;}
 static double span(int dim){double lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;for(int i=dim;i<mesh.quads[1]*20;i+=5){lo=Math.min(lo,mesh.at[1][i]);hi=Math.max(hi,mesh.at[1][i]);}return hi-lo;}
 static void finite(){for(int list:new int[]{1,2})for(int i=0;i<mesh.quads[list]*20;i++)assertThat(Float.isFinite(mesh.at[list][i]),"nonfinite");}
 static long geometryHash(){long h=17;for(int list:new int[]{1,2})for(int i=0;i<mesh.quads[list]*20;i++)h=h*31+Float.floatToIntBits(mesh.at[list][i]);return h;}
 static void draw(int seed,double age,double width,double height,boolean alive){mesh.clear();hit.draw(Page.MULTIPLEX_MAGIC,seed,age,0,0,0,width,height,alive);finite();}
 static double verticalExtent(double r,double[] n){return r*Math.sqrt(Math.max(0,1-n[1]*n[1]));}
 public static void main(String[] args){
   hit.camX=9;hit.camY=4;hit.camZ=-9;hit.rx=1;hit.uy=1;hit.quality=.55;
   scene.camX=9;scene.camY=4;scene.camZ=-9;scene.rx=1;scene.uy=1;scene.quality=.55;
   int delay=CrossReverieAttackProfiles.MULTIPLEX_WOUND_DELAY,duration=DiabloHitScenes.life(Page.MULTIPLEX_MAGIC);
   assertThat(delay==42&&duration==170,"shared quiet/linger duration wrong");
   int count=0,peak=0;
   for(int seed=0;seed<8;seed++)for(double[] size:new double[][]{{.25,.35},{.65,1.8},{3,5},{8,12}})for(int age=0;age<duration;age+=2){
      draw(seed,age,size[0],size[1],true);assertThat(q()<=320,"per-victim draw limit");peak=Math.max(peak,q());
      if(age<delay)assertThat(q()==0,"wound started during quiet beat");
      if(age>=delay+28&&age<=delay+100)assertThat(opaque()>160,"sustained black streams absent");
      count++;
   }
   draw(42,delay+5,2,4,true);double early=span(0)+span(2);
   draw(42,delay+38,2,4,true);double later=span(0)+span(2);assertThat(later>early*1.5,"wound not growing gradually");
   long same=geometryHash();draw(42,delay+38,2,4,true);assertThat(geometryHash()==same,"same victim seed flickers");
   draw(97,delay+38,2,4,true);assertThat(geometryHash()!=same,"victims have identical shape");
   draw(42,delay+38,.25,.35,true);double small=span(0)+span(2);
   draw(42,delay+38,8,12,true);double giant=span(0)+span(2);assertThat(giant>small*6,"wounds not entity-scaled");
   draw(42,delay+38,8,12,false);assertThat(q()==0,"defeated target wound");draw(42,duration,2,4,true);assertThat(q()==0,"wound never closes");
   for(double d:new double[]{1,4,12,20,32,40})for(double targetY:new double[]{.2,1.62,3.5}){
      var g=DiabloFluidScenes.comboGeometry(0,0,0,1.62,0,1,0,targetY,d);
      assertThat(g.rear()[1]-2.8>2.0,"rear mirror clips floor");
      assertThat(g.arrowSeal()[1]-verticalExtent(2.25,g.arrowDir())>2.5,"arrow seal clips floor");
      assertThat(g.well()[1]-verticalExtent(4.4,g.beamDir())>targetY+.1,"well projects into terrain");
      assertThat(g.well()[2]>=0&&g.well()[2]<=d,"well not between caster/target");
      assertThat(g.beamDir()[1]<0,"beam must aim down");
      double dx=0-g.well()[0],dy=targetY-g.well()[1],dz=d-g.well()[2],len=Math.sqrt(dx*dx+dy*dy+dz*dz);
      assertThat(Math.abs(dx/len-g.beamDir()[0])+Math.abs(dy/len-g.beamDir()[1])+Math.abs(dz/len-g.beamDir()[2])<1e-8,"beam misses target");
   }
   for(int age=0;age<144;age++){mesh.clear();scene.draw(Page.MULTIPLEX_MAGIC,2,41,age,144,8,0,0,0,0,1,0,1.4,20);finite();
     if(age>=116)assertThat(q()==0,"quiet beat after sequence");count++;}
   System.out.println("PASS "+count+" samples; longest per-victim "+peak+" quads; delayed onset42, lifetime170, deterministic variation/scaling, all raised seals and exact descending beam.");
 }
}
