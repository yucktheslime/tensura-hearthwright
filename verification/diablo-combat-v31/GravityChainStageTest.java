package dev.yucktheslime.tensurahearthwright.modules.crossreverie;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.*;
import dev.yucktheslime.tensurahearthwright.client.crossreverie.GravityAbyssCameraTimeline;
public final class GravityChainStageTest{
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args){
  ChainStage[] order={ChainStage.GATE,ChainStage.ARROW,ChainStage.CUBE,ChainStage.WELL,ChainStage.BLAST,ChainStage.PAUSE,ChainStage.EFFECT};
  int[] at={0,20,34,68,100,117,142};
  check(java.util.Arrays.equals(order,ChainStage.values()),"chain order");
  for(int i=0;i<order.length;i++){
   check(chainStart(order[i])==at[i],order[i]+" timing");
   check(chainStage(at[i])==order[i],order[i]+" start");
   if(i>0)check(chainStage(at[i]-.01)==order[i-1],order[i]+" early");
  }
  check(chainStart(ChainStage.CUBE)<COMBO_ARROW_START&&COMBO_ARROW_START<COMBO_ARROW_ARRIVE&&COMBO_ARROW_ARRIVE==chainStart(ChainStage.WELL),"cube flight opens the well");
  check(chainStart(ChainStage.BLAST)==MULTIPLEX_BEAM&&chainStart(ChainStage.EFFECT)==MULTIPLEX_BEAM+MULTIPLEX_WOUND_DELAY,"damage clocks");
  check(CHAIN_EFFECT-CHAIN_PAUSE>=20,"pause too short");
  for(int t=0;t<MULTIPLEX_END;t++)check((multiplexPulse(t)>=0)==(t==chainStart(ChainStage.BLAST)),"damage outside blast at "+t);
  check(woundPulse(-1)<0&&woundPulse(0)==0,"effect onset");
  double[] g=chainGate(0,0,0,0,20);check(g[0]==0&&g[2]==0&&g[1]>=CHAIN_EYE+3&&g[1]<=CHAIN_EYE+6,"gate above caster");
  check(BOW_NORMAL_UP==-1&&BOW_NORMAL_FORWARD==0,"gate faces down");
  double[] w=chainWell(0,0,0,0,1,20);check(Math.abs(w[2]-(20-comboWellGap(20)))<1e-9&&w[1]==1,"level well before target");
  check(chainFeed(0,1.62,0,0,1,0,g[0],g[1],g[2],0,-1,0),"arrow up into gate");
  check(!chainFeed(0,1.62,0,0,0,1,g[0],g[1],g[2],0,-1,0),"arrow away from gate");
  check(!chainFeed(5,1.62,0,0,1,0,g[0],g[1],g[2],0,-1,0),"arrow beside gate");
  check(overheadCross(0,g[1]-1,0,0,g[1]+1,0,g[0],g[1],g[2]),"upward shot crosses gate");
  check(!overheadCross(0,g[1]+1,0,0,g[1]-1,0,g[0],g[1],g[2]),"downward shot ignored");
  check(!overheadCross(4,g[1]-1,0,4,g[1]+1,0,g[0],g[1],g[2]),"shot outside gate ignored");
  var pose=dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReveriePoseTimeline.release("multiplex_magic",ABYSS_ARROW,null);
  check(pose.pose().dominant().pitch()<-165&&pose.weight()>.9,"hand raised for the upward shot");
  var cam=new GravityAbyssCameraTimeline.Stage[]{GravityAbyssCameraTimeline.Stage.GATE,GravityAbyssCameraTimeline.Stage.ARROW,GravityAbyssCameraTimeline.Stage.CUBE,GravityAbyssCameraTimeline.Stage.WELL,GravityAbyssCameraTimeline.Stage.BLAST,GravityAbyssCameraTimeline.Stage.FIZZLE,GravityAbyssCameraTimeline.Stage.CRACK};
  for(int i=0;i<at.length;i++)check(GravityAbyssCameraTimeline.stage(at[i])==cam[i],"camera "+order[i]);
  System.out.println("PASS gravity chain: gate 0, arrow 20, cube 34, well 68, blast 100, pause 117, effect 142");
 }
}
