package dev.yucktheslime.tensurahearthwright.client.crossreverie;
import static dev.yucktheslime.tensurahearthwright.client.crossreverie.GravityAbyssCameraTimeline.*;
public final class GravityAbyssCameraTimelineTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void finite(Point p){check(Double.isFinite(p.x())&&Double.isFinite(p.y())&&Double.isFinite(p.z()),"nonfinite camera");}
 public static void main(String[] args){
  for(int mask=0;mask<8;mask++)check(restoreOriginal((mask&1)!=0,(mask&2)!=0,(mask&4)!=0)==(mask==7),"camera overwrote manual perspective");
  check(WOUND_START==142,"wound clock drifted from server beam+delay");
  check(END>WOUND_START+100,"cutscene must hold through the crush");
  check(bars(0)==0&&bars(20)>.09&&bars(END)<1e-9,"letterbox envelope");
  int n=0;double greatest=0;
  for(double dist:new double[]{1,4,12,20,32,40})for(double theta:new double[]{0,1,2,3,4,5})for(double targetY:new double[]{-2,1.62,6}){
   Point actor=new Point(17,23,51),target=actor.plus(Math.cos(theta)*dist,targetY,Math.sin(theta)*dist);
   Frame previous=null;int seen=0;
   for(int i=0;i<END*10;i++){
    double age=i*.1;Frame f=frame(age,actor,target);
    finite(f.camera());finite(f.focus());
    check(f.camera().minus(f.focus()).length()>.5,"camera inside its subject");
    if(previous==null||previous.stage()!=f.stage()){check(f.stage().ordinal()==seen,"shots out of order");seen++;}
    else{double step=previous.camera().minus(f.camera()).length();greatest=Math.max(greatest,step);check(step<1.2,"camera jumped inside a shot");}
    check(f.camera().minus(actor).length()<80,"camera exceeds reasonable view distance");
    previous=f;n++;
   }
   check(seen==Stage.values().length,"missing shot");
   Point fwd=new Point(Math.cos(theta),0,Math.sin(theta));
   Frame gate=frame(15,actor,target);
   check(gate.stage()==Stage.GATE&&gate.focus().minus(actor).x()*fwd.x()+gate.focus().minus(actor).z()*fwd.z()<-3,"rear gate shot");
   check(frame(ARROW+3,actor,target).stage()==Stage.ARROW&&frame(FIRE+3,actor,target).stage()==Stage.CUBE,"arrow and cube shots");
   check(frame(COMET+3,actor,target).stage()==Stage.WELL&&frame(STAMP+1,actor,target).stage()==Stage.BLAST,"well and blast shots");
   Frame crack=frame(WOUND_START+4,actor,target);check(crack.camera().minus(crack.focus()).length()<3,"crack close-up missing");
  }
  System.out.println("PASS "+n+" camera samples through "+Stage.values().length+" ordered shots. max movement/0.1t="+greatest);
 }
}
