package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.*;

public final class CrossReverieProgressTest {
    static int n;
    static void check(boolean ok,String what){n++;if(!ok)throw new AssertionError(what);}
    public static void main(String[] args){
        CrossReverieProgress base=CrossReverieProgress.first(Origin.HUMAN).measureBareEp(2_000_000);
        for(int i=0;i<FACADE_CASTS;i++)base=base.creditCast(UUID.randomUUID(),true,false);
        base=base.creditSurvival(UUID.randomUUID(),true,true,false);
        check(base.canChoose(),"facade unlocked");
        for(Page p:Page.values())check(!base.hasPage(p),"unchosen has no page "+p);
        CrossReverieProgress instant=base.choose(Route.INSTANT);
        CrossReverieProgress earned=base.choose(Route.EARNED);
        CrossReverieProgress first=earned.creditBoss(UUID.randomUUID(),"first",true,true,false).creditSite("first",true,false);
        check(first.tier()==1&&first.hasPage(Page.FLIGHT),"tier 1 earned Human has Flight");
        for(int i=0;i<requiredBosses(MAX_TIER);i++)earned=earned.creditBoss(UUID.randomUUID(),"boss"+i,true,true,false);
        for(int i=0;i<requiredSites(MAX_TIER);i++)earned=earned.creditSite("site"+i,true,false);
        check(earned.tier()==MAX_TIER,"earned max tier");
        for(Page p:Page.values()){
            UltimateCategory c=category(p);
            boolean locked=c==UltimateCategory.BOSS_BUSTER||c==UltimateCategory.WORLD_BUSTER;
            check(instant.hasPage(p)==!locked,"instant entitlement "+p);
            check(routeAllows(Route.INSTANT,p)==!locked,"instant rule "+p);
            check(earned.hasPage(p),"earned entitlement "+p);
        }
        check(instant.hasPage(Page.WHITE_NOVA),"instant keeps White Nova");
        check(!instant.hasPage(Page.ABYSSAL_THRONE)&&earned.hasPage(Page.ABYSSAL_THRONE),"Abyssal Throne earned only");
        check(instant.hasPage(Page.FLIGHT)&&earned.hasPage(Page.FLIGHT),"Flight on both routes");
        check(!instant.hasPage(Page.ANNIHILATION_SPHERE)&&!instant.hasPage(Page.MULTIPLEX_MAGIC)&&!instant.hasPage(Page.APOCALYPSE_ABYSS),"instant locks boss busters");
        for(MangaSlot s:MangaSlot.values())check(earned.mangaSlotReserved(s)&&!instant.mangaSlotReserved(s),"manga slots earned only");
        double a=damage(Page.WHITE_NOVA,Route.INSTANT,MAX_TIER,2_000_000),b=damage(Page.WHITE_NOVA,Route.EARNED,MAX_TIER,2_000_000);
        check(Math.abs(b-a*1.25)<1e-6,"earned 1.25x");
        check(unlockedForm(Page.SHINING_LANCE,chargedPage(Page.SHINING_LANCE,LANCE_ANNIHILATION_HOLD),instant::hasPage)==Page.DARKNESS_LANCE,"instant lance fallback");
        check(unlockedForm(Page.DARK_ARC_SEEK,chargedPage(Page.DARK_ARC_SEEK,DARK_MULTIPLEX_HOLD),instant::hasPage)==Page.GRAVITY_ABYSS,"instant dark fallback");
        check(unlockedForm(Page.SHINING_LANCE,chargedPage(Page.SHINING_LANCE,LANCE_ANNIHILATION_HOLD),earned::hasPage)==Page.ANNIHILATION_SPHERE,"earned lance top");
        check(unlockedForm(Page.DARK_ARC_SEEK,chargedPage(Page.DARK_ARC_SEEK,DARK_MULTIPLEX_HOLD),earned::hasPage)==Page.MULTIPLEX_MAGIC,"earned dark top");
        check(lanceForm(Page.SHINING_LANCE,(long)cappedHold(Page.SHINING_LANCE,150,holdCap(Page.SHINING_LANCE,instant::hasPage)))==Page.DARKNESS_LANCE,"lance preview cap");
        check(darkForm(Page.DARK_ARC_SEEK,(long)cappedHold(Page.DARK_ARC_SEEK,150,holdCap(Page.DARK_ARC_SEEK,instant::hasPage)))==Page.GRAVITY_ABYSS,"dark preview cap");
        check(holdCap(Page.SHINING_LANCE,earned::hasPage)==0&&holdCap(Page.DARK_ARC_SEEK,earned::hasPage)==0,"no earned cap");
        CrossReverieProgress reloaded=new CrossReverieProgress(instant.origin(),instant.facade(),instant.route(),instant.peakBareEp(),instant.earlyCasts(),instant.survivedEncounters(),instant.bosses(),instant.visitedSites(),instant.tier());
        check(reloaded.equals(instant),"save shape unchanged");
        System.out.println(n+" progression assertions PASS");
    }
}
