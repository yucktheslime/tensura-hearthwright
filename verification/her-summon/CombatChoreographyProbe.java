import dev.yucktheslime.tensurahearthwright.client.hersummon.JinkyungCombatChoreography;
import dev.yucktheslime.tensurahearthwright.client.hersummon.JinkyungCombatChoreography.*;
import dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.*;
import java.util.*;

public final class CombatChoreographyProbe {
    private static int checks;
    private static void need(boolean c,String why){checks++;if(!c)throw new AssertionError(why);}
    private static float[] coords(Pose p){return new float[]{p.torsoX(),p.torsoY(),p.rightX(),p.rightY(),p.rightZ(),p.leftX(),p.leftY(),p.leftZ(),p.rightLegX(),p.leftLegX()};}
    private static float distance(Pose a,Pose b){float d=0;float[] aa=coords(a),bb=coords(b);for(int i=0;i<aa.length;i++)d=Math.max(d,Math.abs(aa[i]-bb[i]));return d;}
    private static void valid(Frame f){
        need(f!=null&&f.weight()>=0&&f.weight()<=1&&Float.isFinite(f.weight()),"invalid weight");
        for(float v:coords(f.pose()))need(Float.isFinite(v)&&Math.abs(v)<1.9f,"flail or nonfinite pose");
        need(f.pose().equals(f.pose().mirror().mirror()),"handedness involution");
    }
    public static void main(String...args){
        for(boolean armed:new boolean[]{false,true}){
            Frame last=null;
            for(int i=0;i<=1000;i++){Frame f=JinkyungCombatChoreography.melee(i/1000d,armed);valid(f);if(last!=null)need(distance(last.pose(),f.pose())<.035f,"melee discontinuity");last=f;}
            need(JinkyungCombatChoreography.melee(0,armed).weight()==0&&JinkyungCombatChoreography.melee(1,armed).weight()==0,"melee blended boundaries");
            Pose wind=JinkyungCombatChoreography.melee(.24f,armed).pose(),hit=JinkyungCombatChoreography.melee(.46f,armed).pose(),follow=JinkyungCombatChoreography.melee(.68f,armed).pose();
            need(distance(wind,hit)>.25f&&distance(hit,follow)>.25f,"melee beats not distinct");
            need(Math.abs(wind.torsoY()-hit.torsoY())>.10&&Math.abs(hit.torsoY()-follow.torsoY())>.04,"melee torso involvement");
        }
        var ready=new HashSet<Pose>();var hit=new HashSet<Pose>();
        for(EarthItem item:EarthItem.values()){
            if(item==EarthItem.LASER_POINTER){
                need(JinkyungCombatChoreography.earth(item,0,0,30)==null,"laser remains untouched");
                need(JinkyungCombatChoreography.showEarthProp(item,1,19,20),"laser presentation unaffected");
                continue;
            }
            Frame last=null;
            for(int i=0;i<=1000;i++){Frame f=JinkyungCombatChoreography.earth(item,0,i*30/1000d,30);valid(f);if(last!=null)need(distance(last.pose(),f.pose())<.035f,"windup discontinuity "+item);last=f;}
            Frame release=JinkyungCombatChoreography.earth(item,1,0,80);
            need(distance(last.pose(),release.pose())<.0001f&&release.weight()==1,"phase join "+item);
            ready.add(last.pose()); hit.add(JinkyungCombatChoreography.earth(item,1,2.5,80).pose());
            for(int i=0;i<=1000;i++){Frame f=JinkyungCombatChoreography.earth(item,1,i*20/1000d,80);valid(f);if(i>0)need(distance(release.pose(),f.pose())<.035f,"release discontinuity "+item);release=f;}
            need(release.weight()==0&&!JinkyungCombatChoreography.showEarthProp(item,1,20,80),"motion/prop must stop before lingering VFX "+item);
        }
        need(ready.size()==7&&hit.size()==7,"utility silhouette differences");
        for(LearnedMove move:LearnedMove.values()){
            Frame end=JinkyungCombatChoreography.learned(move,0,30,30),first=JinkyungCombatChoreography.learned(move,1,0,55);
            valid(end);valid(first);need(distance(end.pose(),first.pose())<.0001f,"learned phase join");
            need(JinkyungCombatChoreography.learned(move,1,20,55).weight()==0,"learned recovery");
        }
        System.out.println("PASS Jinkyung authored melee, seven Earth utility and learned animation timelines: "+checks+" checks");
    }
}
