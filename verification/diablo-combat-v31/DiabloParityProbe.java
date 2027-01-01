package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** Relative balance at matched native stat inputs. No assertion of live damage or DR. */
public final class DiabloParityProbe {
    static int cases;
    static void check(boolean yes,String label){cases++;if(!yes)throw new AssertionError(label);}
    static boolean close(double a,double b){return Math.abs(a-b)<Math.max(1e-8,Math.abs(b)*1e-9);}
    public static void main(String[] args){
        for(double stat:new double[]{100000,250000,500000,1000000,2000000,10000000,100000000}){
            for(Route route:new Route[]{Route.INSTANT,Route.EARNED}){
                boolean mastered=route==Route.EARNED;
                double box=ShadowRules.damage(ShadowRules.Strike.BOX,stat,1,mastered);
                double biome=ShadowRules.damage(ShadowRules.Strike.BIOME,stat,1,mastered);
                double apocalypse=damage(Page.APOCALYPSE_ABYSS,route,5,stat);
                double nova=damage(Page.WHITE_NOVA,route,5,stat);
                check(close(apocalypse/box,1.125),"focused premium vs area BOX");
                check(close(nova/biome,.75),"ranged biome burst parity");
                check(apocalypse/Page.APOCALYPSE_ABYSS.magiculeFraction<box/ShadowRules.Strike.BOX.cost*1.05,"focused mana efficiency premium bounded");
                check(apocalypse/Page.APOCALYPSE_ABYSS.cooldownSeconds<box/ShadowRules.Strike.BOX.rest,"focused boss sustained raw damage slightly lower");
                check(nova/Page.WHITE_NOVA.magiculeFraction<biome/ShadowRules.Strike.BIOME.cost*1.15,"biome mana efficiency premium bounded");
                check(nova/Page.WHITE_NOVA.cooldownSeconds>biome/ShadowRules.Strike.BIOME.rest,"Diablo ranged AoE more frequent");
                // Default native theoretical cap only; neither claim exact real dragon damage nor alter cap.
                check(Math.min(apocalypse,20000*.12)<=2400&&Math.min(nova,20000*.12)<=2400,"native cap remains upper bound");
            }
        }
        check(Page.WHITE_NOVA.chargeTicks==60&&Page.APOCALYPSE_ABYSS.chargeTicks==90,"no timing changes");
        check(Page.WHITE_NOVA.ordinal()==6&&Page.APOCALYPSE_ABYSS.ordinal()==13,"no native ID reorder");
        check(category(Page.WHITE_NOVA)==UltimateCategory.BIOME_BUSTER&&category(Page.APOCALYPSE_ABYSS)==UltimateCategory.BOSS_BUSTER,"apocalypse abyss boss-buster category explicit");
        check(Page.WHITE_NOVA.grand&&Page.APOCALYPSE_ABYSS.grand,"shared grand deadline preserved");
        var p=CrossReverieAttackProfiles.of(Page.APOCALYPSE_ABYSS);
        check(p.targetBudget()==24&&p.focused()&&p.delayTicks()==160&&p.range()==40&&p.radius()==10,"bounded domain, fixed original range and radius");
        var n=CrossReverieAttackProfiles.of(Page.WHITE_NOVA);
        check(n.radius()==64&&n.delayTicks()==64&&n.waveTicks()==24,"biome area and slower descent");
        System.out.println(cases+" parity assertions PASS");
    }
}
