import dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCinematicStyle;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import java.util.*;
class CinematicStyleTest{
 public static void main(String[] unused){
  Set<Integer> palettes=new HashSet<>();Set<String> titles=new HashSet<>();int assertions=0,grand=0;
  for(Page page:Page.values()){
   var style=CrossReverieCinematicStyle.of(page);
   if(page==Page.FLIGHT){if(style!=null)throw new AssertionError("flight not combat");continue;}
   if(style==null||!palettes.add(style.color())||!titles.add(style.title())||style.size()<=0||style.glyphPoints()<3)throw new AssertionError(page);
   if(page.grand)grand++;
   for(int ticks=1;ticks<=200;ticks++)for(int i=-1;i<=ticks+1;i++)for(int phase=0;phase<=2;phase++){
      double age=i+.125,d=style.fov(page,phase==0,phase==2,age,ticks,1);
      if(!Double.isFinite(d)||Math.abs(d)>8)throw new AssertionError("bounded camera");
      if(!page.grand&&d!=0)throw new AssertionError("ordinary spell moved camera");
      if((age<0||age>=ticks)&&d!=0)throw new AssertionError("camera leaked");
      if(style.fov(page,phase==0,phase==2,age,ticks,0)!=0)throw new AssertionError("opt-out");
      assertions+=4;
   }
  }
  if(titles.size()!=13||grand!=4)throw new AssertionError("roster");
  System.out.println("13 unique styles, four grand; "+assertions+" camera assertions passed");
 }
}
