package dev.yucktheslime.tensurahearthwright.modules.crossreverie;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;
public final class DarkLadderTest{
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args){
  Page[] ladder={Page.DARK_ARC_SEEK,Page.BLACK_HOLE_ARROW,Page.BLACK_WELL,Page.GRAVITY_ABYSS};
  int[] start={0,18,40,65};
  check(DARK_ARROW_HOLD==18&&DARK_WELL_HOLD==40&&DARK_GRAVITY_HOLD==65,"hold thresholds");
  for(int i=0;i<4;i++){
   Page p=ladder[i];
   check(darkChargeStart(i+1)==start[i]&&darkCharges(p)==i+1,"charge "+(i+1));
   check(darkForm(Page.DARK_ARC_SEEK,start[i])==p&&chargedPage(Page.DARK_ARC_SEEK,start[i])==p,"ladder step "+p);
   if(i>0)check(darkForm(Page.DARK_ARC_SEEK,start[i]-1)==ladder[i-1],"early step "+p);
   check(of(p)!=null&&darkFamily(p)&&p.magiculeFraction>0&&p.cooldownTicks()>0,"standalone "+p);
   if(i>0)for(int t=0;t<=maxHoldTicks(p);t++)check(chargedPage(p,t)==p,"standalone "+p+" changed");
   if(i>0)check(p.damageFactor>ladder[i-1].damageFactor&&p.magiculeFraction>ladder[i-1].magiculeFraction,"ladder scaling "+p);
  }
  for(int t=0;t<=maxHoldTicks(Page.DARK_ARC_SEEK);t++)check(chargedPage(Page.DARK_ARC_SEEK,t)!=Page.MULTIPLEX_MAGIC,"Multiplex Magic still on the ladder");
  check(chargedPage(Page.MULTIPLEX_MAGIC,150)==Page.MULTIPLEX_MAGIC&&of(Page.MULTIPLEX_MAGIC)!=null,"Multiplex Magic standalone");
  check(Page.BLACK_WELL.ordinal()==Page.ABYSSAL_THRONE.ordinal()+1&&of(Page.BLACK_WELL).motion()==Motion.FIELD&&category(Page.BLACK_WELL)==UltimateCategory.ORDINARY,"Black Well page");
  check(category(Page.GRAVITY_ABYSS)==UltimateCategory.BOSS_BUSTER&&!routeAllows(Route.INSTANT,Page.GRAVITY_ABYSS)&&routeAllows(Route.EARNED,Page.GRAVITY_ABYSS)&&routeAllows(Route.INSTANT,Page.BLACK_WELL),"route locks");
  for(int top=1;top<=4;top++){
   final int n=top;
   java.util.function.Predicate<Page> open=p->darkCharges(p)>0&&darkCharges(p)<=n;
   check(unlockedForm(Page.DARK_ARC_SEEK,Page.GRAVITY_ABYSS,open)==ladder[n-1],"fallback "+n);
   int cap=holdCap(Page.DARK_ARC_SEEK,open);
   check(cap==(n==4?0:n),"cap "+n);
   check(darkForm(Page.DARK_ARC_SEEK,(long)cappedHold(Page.DARK_ARC_SEEK,170,cap))==ladder[n-1],"preview cap "+n);
  }
  var cd=new CrossReverieCooldowns();
  check(cd.commit(Page.BLACK_WELL,0)&&!cd.ready(Page.DARK_ARC_SEEK,1)&&!cd.ready(Page.GRAVITY_ABYSS,1)&&cd.ready(Page.BLACK_WELL,Page.BLACK_WELL.cooldownTicks()),"shared dark cooldown");
  System.out.println("PASS dark ladder: Dark Arc Seek 0, Black Hole Arrow 18, Black Well 40, Gravity Abyss 65");
 }
}
