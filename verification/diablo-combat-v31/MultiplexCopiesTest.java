package dev.yucktheslime.tensurahearthwright.modules.crossreverie;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.*;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import java.util.*;
public final class MultiplexCopiesTest{
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static MultiplexCandidate<String> c(String id,double d){return new MultiplexCandidate<>(id,d);}
 public static void main(String[] args){
  check(MULTIPLEX_DEFAULT_COPIES==5,"default cap");
  check(multiplexCap(0)==1&&multiplexCap(-3)==1&&multiplexCap(3)==3&&multiplexCap(99)==MULTIPLEX_MAX_COPIES,"cap bounds");
  check(MULTIPLEX_MAX_COPIES<=of(Page.MULTIPLEX_MAGIC).targetBudget(),"cap within target budget");
  check(multiplexTargets("a",List.of(),5).equals(List.of("a")),"single enemy gets one copy");
  check(multiplexTargets("a",List.of(c("a",0)),5).equals(List.of("a")),"main target not duplicated");
  check(multiplexTargets(null,List.of(c("b",1)),5).isEmpty(),"no main target");
  List<MultiplexCandidate<String>> crowd=new ArrayList<>();
  for(int i=6;i>=1;i--)crowd.add(c("m"+i,i));
  crowd.add(c("a",0));crowd.add(c("m2",2.5));
  check(multiplexTargets("a",crowd,MULTIPLEX_DEFAULT_COPIES).equals(List.of("a","m1","m2","m3","m4")),"nearest four copies after the main target");
  check(multiplexTargets("a",crowd,1).equals(List.of("a")),"cap of one");
  check(multiplexTargets("a",crowd,3).size()==3&&multiplexTargets("a",crowd,8).size()==7,"configured cap");
  check(multiplexTargets("a",List.of(c("far",MULTIPLEX_SEEK+.1),c("edge",MULTIPLEX_SEEK),c("bad",Double.NaN),c(null,1)),5).equals(List.of("a","edge")),"seek range");
  check(multiplexShare(0)==1&&multiplexShare(1)==.5&&multiplexShare(4)==.5,"copy damage share");
  double total=0;for(int i=0;i<MULTIPLEX_DEFAULT_COPIES;i++)total+=multiplexShare(i);
  check(total==3,"five copies total three full spells");
  check(MULTIPLEX_SPLIT<MULTIPLEX_FAN&&MULTIPLEX_FAN<MULTIPLEX_ARRIVE&&MULTIPLEX_ARRIVE<MULTIPLEX_BEAM,"split order");
  double[] core=multiplexCore(0,0,0,0,20);check(core[0]==0&&core[2]==3&&core[1]==3,"core in front of caster");
  System.out.println("PASS multiplex copies: cap 5, nearest targets, main 100%, copies 50%");
 }
}
