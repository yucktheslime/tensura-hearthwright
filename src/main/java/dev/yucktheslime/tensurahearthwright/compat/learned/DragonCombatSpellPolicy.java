package dev.yucktheslime.tensurahearthwright.compat.learned;

import dev.yucktheslime.tensurahearthwright.compat.IronsSpellsBridge;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossAction;
import dev.yucktheslime.tensurahearthwright.modules.boss.ElementalAffinity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafTrueDragonBreath;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import java.util.*;

public final class DragonCombatSpellPolicy {
    private DragonCombatSpellPolicy() {}
    public enum FormDecision { KEEP, TO_HUMAN, TO_DRAGON }
    public static final int FORM_MIN_DWELL_TICKS=180, FORM_FAILED_RETRY_TICKS=240, CAST_MIN_INTERVAL_TICKS=60;
    public static final double HUMAN_CAST_RANGE=22d;
    public static boolean isBreath(BossAction a){
        return a==BossAction.BREATH_SWEEP||a==BossAction.FEINT_BITE_TO_BREATH
            ||a==BossAction.FOCUSED_BREATH_RAY||a==BossAction.STARDUST_NOVA_CAST;
    }
    public static ElementalAffinity actionElement(BossAction a,ElementalAffinity primary,ElementalAffinity selected){
        return isBreath(a)||selected==null?primary:selected;
    }
    public static FormDecision desiredForm(boolean humanoid,boolean ready,boolean busy,boolean targetAlive,
           boolean hasSpells,boolean airborne,double distance,double healthRatio,int ticksInForm,int ticksSinceAttempt){
        if(busy||!targetAlive||!Double.isFinite(distance)||distance<0||!Double.isFinite(healthRatio)
            ||ticksInForm<FORM_MIN_DWELL_TICKS||ticksSinceAttempt<FORM_FAILED_RETRY_TICKS)return FormDecision.KEEP;
        if(humanoid)return !hasSpells||distance>HUMAN_CAST_RANGE+4||healthRatio<.3||ticksInForm>=360
            ?FormDecision.TO_DRAGON:FormDecision.KEEP;
        return ready&&hasSpells&&!airborne&&healthRatio>=.3&&distance>=7&&distance<=HUMAN_CAST_RANGE
            ?FormDecision.TO_HUMAN:FormDecision.KEEP;
    }
    public static boolean mayTarget(TrueDragonEntity dragon,LivingEntity victim,boolean explicitThreat){
        if(dragon==null||victim==null||victim==dragon||!victim.isAlive()||victim.level()!=dragon.level()
            ||SpellLearningEvents.isProtected(dragon,victim)||IafTrueDragonBreath.isProtectedTarget(dragon,victim)
            ||victim instanceof Player p&&(p.isCreative()||p.isSpectator()))return false;
        return !dragon.isPactBound()||explicitThreat;
    }
    public static boolean allowsTacticalAction(boolean humanoid,BossAction a){
        return !humanoid||a==BossAction.MAGIC_CIRCLE_BARRAGE||a==BossAction.ULTIMATE_ROAR_CAST;
    }
    private static String spell(String name){return "irons_spellbooks:"+name;}
    private static String wind(String name){return "wind_spellbooks:"+name;}
    public static List<String> innateCandidates(ElementalAffinity a){
        return switch(a){
            case STORM -> List.of(spell("lightning_lance"),spell("chain_lightning"),spell("lightning_bolt"),spell("ball_lightning"));
            case FROST -> List.of(spell("icicle"),spell("ice_spikes"),spell("ray_of_frost"),spell("snowball"));
            case SCORCH -> List.of(spell("firebolt"),spell("fireball"),spell("magma_bomb"),spell("flaming_strike"));
            case WIND,SKY -> List.of(wind("wind_blade"),wind("tornado"),wind("almighty_push"));
            case EARTH -> List.of(spell("root"),spell("earthquake"),spell("stomp"));
            case CHAOS -> List.of(spell("magic_missile"),spell("black_hole"),spell("sonic_boom"));
            case ELEMENTAL -> List.of(spell("firebolt"),spell("lightning_lance"),spell("icicle"),wind("wind_blade"),spell("magic_arrow"));
        };
    }
    public static List<String> allowedSpells(ElementalAffinity a,Collection<String> enabled,Collection<String> learned){
        if(enabled==null||enabled.isEmpty())return List.of();
        Set<String> live=new HashSet<>(enabled),out=new LinkedHashSet<>();
        for(String id:innateCandidates(a))if(live.contains(id))out.add(id);
        if((a==ElementalAffinity.WIND||a==ElementalAffinity.SKY)&&out.isEmpty()&&live.contains(spell("gust")))out.add(spell("gust"));
        if(learned!=null)for(String id:learned)if(id!=null&&live.contains(id))out.add(id);
        return List.copyOf(out);
    }
    private static List<String> liveInnate(TrueDragonEntity d,Collection<String> enabled) {
        if ("elemental_water".equals(d.getSpecies())) {
            // Only IDs actually present in the native registry are considered; no hard water mod dependency.
            List<String> water=List.of("somakespells:water_spear","somakespells:water_ball","somakespells:hydro_slash",
                "hazennstuff:water_bolt","hazennstuff:hydrobullet","hazennstuff:razorblade_typhoon");
            List<String> found=water.stream().filter(enabled::contains).toList();
            return found.isEmpty()?innateCandidates(ElementalAffinity.FROST).stream().filter(enabled::contains).toList():found;
        }
        return allowedSpells(d.getElementalAffinity(),enabled,List.of());
    }
    private static List<String> liveForDragon(TrueDragonEntity d,Collection<String> enabled) {
        LinkedHashSet<String> result=new LinkedHashSet<>(liveInnate(d,enabled));
        for(String id:SpellLearningLedger.getLearnedSpellIds(d))if(enabled.contains(id))result.add(id);
        return List.copyOf(result);
    }
    public static boolean hasHumanSpells(TrueDragonEntity d){
        return SpellLearningConfig.enabled(SpellLearningConfig.DRAGON_COMBAT)&&IronsSpellsBridge.isAvailable()&&!liveForDragon(d,IronsSpellsBridge.enabledSpellIds()).isEmpty();
    }
    public static boolean tryHumanSpell(TrueDragonEntity d,LivingEntity target){
        if(!SpellLearningConfig.enabled(SpellLearningConfig.DRAGON_COMBAT)||!d.isHumanoidForm()||!mayTarget(d,target,true)||d.distanceToSqr(target)>HUMAN_CAST_RANGE*HUMAN_CAST_RANGE
            ||!d.hasLineOfSight(target)||!IronsSpellsBridge.isAvailable())return false;
        var enabled=IronsSpellsBridge.enabledSpellIds();
        var spells=liveForDragon(d,enabled);
        var innateSpells=liveInnate(d,enabled);
        if(spells.isEmpty())return false;
        int start=d.getRandom().nextInt(spells.size());
        for(int i=0;i<spells.size();i++){
            String id=spells.get((start+i)%spells.size());
            int learned=SpellLearningLedger.learnedLevel(d,id);
            boolean innate=innateSpells.contains(id);
            if(IronsSpellsBridge.tryCastExactSpell(d,target,id,Math.max(innate?3:1,learned))){
                dev.yucktheslime.tensurahearthwright.modules.dragon.attack.GiantShots.circle(d,22);
                return true;
            }
        }
        return false;
    }
}
