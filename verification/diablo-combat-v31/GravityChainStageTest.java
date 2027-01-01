package dev.yucktheslime.tensurahearthwright.modules.crossreverie;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.*;
public final class GravityChainStageTest{
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args){
  ChainStage[] order={ChainStage.GATE,ChainStage.ARROW,ChainStage.BLACK_WELL,ChainStage.DIVE,ChainStage.BEAM,ChainStage.PAUSE,ChainStage.EFFECT};
  int[] at={0,20,42,64,100,117,140};
  check(java.util.Arrays.equals(order,ChainStage.values()),"chain order");
  for(int i=0;i<order.length;i++){
   check(chainStart(order[i])==at[i],order[i]+" timing");
   check(chainStage(at[i])==order[i],order[i]+" start");
   if(i>0)check(chainStage(at[i]-.01)==order[i-1],order[i]+" early");
  }
  check(chainStart(ChainStage.BLACK_WELL)<ABYSS_FILM&&ABYSS_FILM<ABYSS_DIVE&&ABYSS_DIVE<ABYSS_SWALLOW&&ABYSS_SWALLOW<MULTIPLEX_BEAM,"the well is open before the arrow dives into it, and the beam comes after");
  check(chainStart(ChainStage.BEAM)==MULTIPLEX_BEAM&&chainStart(ChainStage.EFFECT)==MULTIPLEX_BEAM+MULTIPLEX_WOUND_DELAY,"damage clocks");
  check(CHAIN_EFFECT-CHAIN_PAUSE>=20,"pause too short");
  for(int t=0;t<MULTIPLEX_END;t++)check((multiplexPulse(t)>=0)==(t==chainStart(ChainStage.BEAM)),"damage outside beam at "+t);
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
  var pose=dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReveriePoseTimeline.release("gravity_abyss",ABYSS_ARROW,null);
  check(MULTIPLEX_WOUND_DELAY==40,"tendrils about two seconds after the blast");
  check(abyssChain(CrossReverieRules.Page.GRAVITY_ABYSS)&&of(CrossReverieRules.Page.GRAVITY_ABYSS).motion()==Motion.MULTIPLEX&&CrossReverieRules.Page.GRAVITY_ABYSS.damageFactor==4.2,"Gravity Abyss runs the chain at its own damage");
  check(pose.pose().dominant().pitch()<-165&&pose.weight()>.9,"hand raised for the upward shot");
  check(BLACK_WELL_NAME.equals("Black Well")&&CHAIN_WELL_LIFT<1&&ABYSS_VORTEX_SCALE==1.7,"Black Well naming and scale");
  System.out.println("PASS gravity chain: arc 0, arrow 20, Black Well 42, dive 64, beam 100, pause 117, effect 140");
 }
}
