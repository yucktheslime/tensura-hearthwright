import dev.yucktheslime.tensurahearthwright.client.body.VoxelSkinUv;
import dev.yucktheslime.tensurahearthwright.client.body.HearthwrightVoxelMesh;
import dev.yucktheslime.tensurahearthwright.client.body.HearthwrightMotionBridge;
import dev.yucktheslime.tensurahearthwright.client.body.physics.*;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyProfile;
import com.mojang.blaze3d.vertex.*;
import java.util.*;
import static dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedPhysicsRules.*;
public final class PhysicsPolishTest {
  static int checks;
  static void check(boolean cond,String msg){checks++;if(!cond)throw new AssertionError(msg);}
  record V(float x,float y,float z,float u,float v){}
  static final class Capture implements VertexConsumer{
    List<V> pts=new ArrayList<>();float x,y,z,u,v;
    public VertexConsumer addVertex(PoseStack.Pose p,float x,float y,float z){this.x=x;this.y=y;this.z=z;return this;}
    public VertexConsumer setColor(int r,int g,int b,int a){return this;}
    public VertexConsumer setUv(float u,float v){this.u=u;this.v=v;return this;}
    public VertexConsumer setOverlay(int a){return this;}
    public VertexConsumer setLight(int a){return this;}
    public VertexConsumer setNormal(PoseStack.Pose p,float a,float b,float c){pts.add(new V(x,y,z,u,v));return this;}
  }
  static Capture render(HearthwrightVoxelMesh.Part part,HearthwrightBodyProfile.Ring[] rings,HearthwrightMotionBridge motion,boolean outer){
    Capture c=new Capture();HearthwrightVoxelMesh.draw(new PoseStack(),c,0,0,-1,rings,part,outer?.18f:0f,0f,motion,outer);return c;
  }
  public static void main(String[] args){
    var settings=UnifiedPhysicsRules.Settings.DEFAULTS;
    String[] modes={"og_mca","toi","hearthwright"};
    for(String mode:modes)check(isModeCovered(settings,false,mode),"mode");
    check(!eligibleAdult(false,false,true)&&!eligibleAdult(true,true,true)&&!eligibleAdult(true,false,false),"age gate");
    var def=new Settings(true,true,true,true,52,5,1.8f,.45f,2,1.8f,true);
    check(!isModeCovered(def,true,"toi"),"external ownership");
    for(int fps:new int[]{30,60,144}){
      var un=new UnifiedPhysicsStateCache.State();var arm=new UnifiedPhysicsStateCache.State();
      float max=0, min=0, hipMax=0, hipMin=0;
      for(int i=0;i<fps*4;i++){
        float t=i/(float)fps;float impulse=i==fps?1.0f:0;
        var a=UnifiedPhysicsSolver.stepRegions(un,new UnifiedPhysicsSolver.RegionInput(1f/fps,0,.30f,false,impulse,90f,t,1,1,1,1),settings);
        var b=UnifiedPhysicsSolver.stepRegions(arm,new UnifiedPhysicsSolver.RegionInput(1f/fps,0,.30f,false,impulse,90f,t,.45f,.45f,1,1),settings);
        check(Float.isFinite(a.vertical())&&Math.abs(a.vertical())<=1.8001f,"bounded");
        check(Math.abs(b.vertical()-a.vertical()*.45f)<1e-5,"armor chest");
        check(Math.abs(b.lowerVertical()-a.lowerVertical()*.45f)<1e-5,"armor hip");
        max=Math.max(max,a.vertical());min=Math.min(min,a.vertical());
        hipMax=Math.max(hipMax,a.lowerVertical());hipMin=Math.min(hipMin,a.lowerVertical());
        for(var region:NativeSurfaceMotion.Region.values()){
           var q=NativeSurfaceMotion.deform(1,region==NativeSurfaceMotion.Region.TORSO?12:0,2,a,region,1.8f);
           check(Float.isFinite(q[0])&&Float.isFinite(q[1])&&Float.isFinite(q[2]),"finite native");
        }
      }
      check(max-min>1f,"visible rebound range");check(hipMax-hipMin>.8f,"visible lower rebound range");
      System.out.printf("%dfps chest peak-to-peak %.3f px; hip %.3f px%n",fps,max-min,hipMax-hipMin);
    }
    var out=new UnifiedPhysicsSolver.Output(1.8f,-1.8f,1.8f,1.8f);
    for(var region:NativeSurfaceMotion.Region.values()){
      var q=NativeSurfaceMotion.deform(0,12,2,out,region,.2f);
      check(Math.abs(q[0])<=.20001f&&Math.abs(q[1]-12)<=.20001f&&Math.abs(q[2]-2)<=.20001f,"config cap");
    }
    var back=NativeSurfaceMotion.deform(0,12,2,out,NativeSurfaceMotion.Region.TORSO,1.8f);
    var leg=NativeSurfaceMotion.deform(0,0,2,out,NativeSurfaceMotion.Region.LOWER_LEG_TOP,1.8f);
    check(back[0]==leg[0]&&back[2]==leg[2],"matching seam");
    var g=HearthwrightBodyProfile.DEFAULT.geometry();
    var motion=new HearthwrightMotionBridge(new HearthwrightMotionBridge.Offset(1.2f,1.8f,12,8),new HearthwrightMotionBridge.Offset(-1.1f,-1.8f,9,7),1.8f);
    for(var part:HearthwrightVoxelMesh.Part.values())for(boolean outer:new boolean[]{false,true}){
      var rings=switch(part){case TORSO->g.torso();case LEFT_ARM,RIGHT_ARM->g.arm();case LEFT_LEG,RIGHT_LEG->g.leg();};
      Capture still=render(part,rings,HearthwrightMotionBridge.STILL,outer),moving=render(part,rings,motion,outer);
      check(still.pts.size()==moving.pts.size(),"same topology");
      boolean changed=false;
      for(int i=0;i<still.pts.size();i++){
        V a=still.pts.get(i),b=moving.pts.get(i);
        check(a.u==b.u&&a.v==b.v,"stable UV");
        check(a.u>0&&a.u<1&&a.v>0&&a.v<1,"atlas bounds");
        check(Math.abs(a.x-b.x)<=1.8001f/16&&Math.abs(a.y-b.y)<=1.8001f/16&&Math.abs(a.z-b.z)<=1.8001f/16,"render cap");
        if(a.x!=b.x||a.y!=b.y||a.z!=b.z)changed=true;
      }
      check(changed==(part==HearthwrightVoxelMesh.Part.TORSO),"limbs fixed, torso moves");
    }
    for(int i=0;i<=100;i++){
      float v=VoxelSkinUv.inside(44,4,i/100f);check(v>=44.5&&v<=47.5,"inside face");
    }
    System.out.println("PhysicsPolishTest PASS "+checks+" assertions; actual emitted HW mesh sampled via stub buffer.");
  }
}
