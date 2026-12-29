package dev.yucktheslime.tensurahearthwright.client.crossreverie;
import static dev.yucktheslime.tensurahearthwright.client.crossreverie.GravityAbyssCameraTimeline.*;
public final class GravityAbyssCameraTimelineTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void finite(Point p){check(Double.isFinite(p.x())&&Double.isFinite(p.y())&&Double.isFinite(p.z()),"nonfinite camera");}
 static void cancel(String expected,double age,boolean world,boolean alive,boolean owned,boolean allowed,boolean screen,boolean move,boolean f5,boolean shifted){
   check(expected.equals(exitReason(age,world,alive,owned,allowed,screen,move,f5,shifted)),expected);
 }
 public static void main(String[] args){
  for(int mask=0;mask<16;mask++)check(starts((mask&1)!=0,(mask&2)!=0,(mask&4)!=0,(mask&8)!=0)==(mask==15),"nonlocal/noncombo/charge/disabled camera started");
  for(int mask=0;mask<8;mask++)check(restoreOriginal((mask&1)!=0,(mask&2)!=0,(mask&4)!=0)==(mask==7),"camera overwrote manual perspective");
  check(exitReason(20,true,true,true,true,false,false,false,false)==null,"valid cast canceled");
  cancel("world_lost",20,false,true,true,true,false,false,false,false);
  cancel("death",20,true,false,true,true,false,false,false,false);
  cancel("camera_entity",20,true,true,false,true,false,false,false,false);
  cancel("disabled",20,true,true,true,false,false,false,false,false);
  cancel("screen",20,true,true,true,true,true,false,false,false);
  cancel("movement",20,true,true,true,true,false,true,false,false);
  cancel("perspective",20,true,true,true,true,false,false,true,false);
  cancel("displaced",20,true,true,true,true,false,false,false,true);
  cancel("returned",192,true,true,true,true,false,false,false,false);
  check(share(-1)==0&&share(0)==0&&share(192)==0&&share(200)==0,"camera outside release envelope");
  check(share(10)>.999&&share(176)>.999,"camera not established during cast");
  check(share(180)>share(191)&&share(191)>share(192),"return not eased");
  check(stage(0)==Stage.MIRROR&&stage(30)==Stage.ARROW_SEAL&&stage(60)==Stage.GRAVITY_WELL&&stage(74)==Stage.ARROW_FLIGHT&&stage(96)==Stage.PAUSE&&stage(100)==Stage.BEAM&&stage(112)==Stage.SILENCE&&stage(142)==Stage.WOUND&&stage(176)==Stage.RETURN,"incorrect native phase");
  check(WOUND_START==142,"wound clock drifted from server beam+delay");
  int n=0;double greatestFrameStep=0;
  for(double dist:new double[]{1,4,12,20,32,40})for(double theta:new double[]{0,1,2,3,4,5})for(double targetY:new double[]{-2,1.62,6}){
   Point actor=new Point(17,23,51),heading=new Point(Math.cos(theta),0,Math.sin(theta)),target=actor.plus(heading.scale(dist)).plus(0,targetY,0),vanilla=actor.plus(0,1.62,0);
   Point previous=null;
   for(int i=0;i<=1920;i++){
    double age=i*.1;Frame frame=frame(age,actor,1.62,heading,target);
    finite(frame.camera());finite(frame.focus());check(frame.share()>=0&&frame.share()<=1.000001,"bad share");
    Point selected=vanilla.mix(frame.camera(),frame.share());
    if(previous!=null){double step=previous.minus(selected).length();greatestFrameStep=Math.max(greatestFrameStep,step);check(step<.65,"camera cut jumped");}
    if(age==0||age==192)check(selected.minus(vanilla).length()<1e-8,"did not restore native eye");
    check(frame.camera().minus(actor).length()<50,"camera exceeds reasonable view distance");
    previous=selected;n++;
   }
   Frame hold=frame(16,actor,1.62,heading,target),later=frame(26,actor,1.62,heading,target);
   check(hold.camera().minus(later.camera()).length()<.08,"caster shot did not hold");
   Frame beam=frame(104,actor,1.62,heading,target);check(beam.focus().y()>target.y()&&beam.focus().y()<target.y()+4.6,"beam not focused between raised well/target");
   Frame mirror=frame(15,actor,1.62,heading,target);check(mirror.focus().minus(actor).length()>4,"rear raised mirror not framed");
   Frame wound=frame(150,actor,1.62,heading,target);check(wound.focus().minus(target).length()<3.2,"wound shot lost the target body");
  }
  System.out.println("PASS "+n+" camera samples, local/release gate, all nine cancel paths, camera restoration truth table, held storyboard stages through wound, eased first-person return. max movement/0.1t="+greatestFrameStep);
 }
}
