package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.weapons.*;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.*;

/** Actual native GameTests for Stage 2: no direct production state mutations except explicit test fixtures/configs. */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class LegendTierProbe {
    static boolean enabled(){return Boolean.getBoolean("hearthwright.probe.legendTiered");}
    static void log(String s){System.out.println("[HEARTHWRIGHT_LEGEND_TIER_TEST] "+s);}
    // Use existing independent test fixtures from previous 44-game-test suite.
    static Map<String,Integer> map(ItemStack s){var component=s.get(ModDataComponents.WEAPON_TRAITS.get());return component==null?Map.of():component.traits();}
    static List<String> majors(ItemStack s){return LegacyWeaponRules.existingMajors(map(s));}
    static void rank(GameTestHelper h,ItemStack s,int kills,int bosses,int n,String tier){var l=LegendaryExpansionProbe.legend(s);h.assertTrue(l!=null&&l.awakened(),"Expected awakened actual item");h.assertTrue(l.kills()==kills&&l.bossKills()==bosses,"Incorrect actual kill/boss history "+l.kills()+"/"+l.bossKills()+" expected "+kills+"/"+bosses);h.assertTrue(majors(s).size()==n&&LegacyWeaponRules.tier(map(s)).equals(tier),"Incorrect actual rank/majors: "+majors(s)+" "+LegacyWeaponRules.tier(map(s)));h.assertTrue(map(s).size()<=6,"Exceeded six total traits");}
    static void exact(GameTestHelper h,ItemStack s,UUID uuid,String title){h.assertTrue(LegendaryExpansionProbe.legend(s).legendId().equals(uuid)&&LegendaryExpansionProbe.legend(s).legendTitle().equals(title),"Tier changed frozen UUID/title");LegendaryExpansionProbe.assertOneRegistry(h,s);}
    static void saved(GameTestHelper h,ItemStack s){var leg=LegendaryExpansionProbe.legend(s);var entry=WeaponLegendRegistry.get(h.getLevel()).get(leg.legendId()).orElseThrow();ItemStack restored=ItemStack.parseOptional(h.getLevel().registryAccess(),entry.itemSnapshot());h.assertTrue(!restored.isEmpty()&&leg.equals(LegendaryExpansionProbe.legend(restored))&&map(s).equals(map(restored)),"Actual world recovery snapshot did not preserve exact tier/title/identity and traits");}
    @GameTest(template="floor",timeoutTicks=120,batch="legend_tier_natural")
    public static void actualNaturalTierBothThresholds(GameTestHelper h){
        if(!enabled()){h.succeed();return;}
        var p=LegendaryExpansionProbe.player(h,"TierMilestoneFixture");var cfg=WeaponTraitConfig.TIERED_POWERS;boolean oldT=cfg.get();int oldM=WeaponTraitConfig.MYTHIC_KILLS.get(),oldMB=WeaponTraitConfig.MYTHIC_BOSSES.get(),oldG=WeaponTraitConfig.GOD_KILLS.get(),oldGB=WeaponTraitConfig.GOD_BOSSES.get(),oldBase=SuperPatchConfig.WEAPON_LEGENDS_AWAKEN_KILLS.get();double oldChance=WeaponTraitConfig.BOSS_AWAKEN_CHANCE.get();
        try{
            cfg.set(true);WeaponTraitConfig.MYTHIC_KILLS.set(6);WeaponTraitConfig.MYTHIC_BOSSES.set(2);WeaponTraitConfig.GOD_KILLS.set(9);WeaponTraitConfig.GOD_BOSSES.set(3);SuperPatchConfig.WEAPON_LEGENDS_AWAKEN_KILLS.set(3);WeaponTraitConfig.BOSS_AWAKEN_CHANCE.set(0d);
            var s=LegendaryExpansionProbe.sword(p,"Genocide");UUID seed;do{seed=UUID.randomUUID();}while(!LegacyWeaponRules.select(seed,true).equals("skyfall"));s.set(ModDataComponents.WEAPON_LEGEND.get(),new WeaponLegendComponent(seed,0,0,false,"",WeaponAlignment.NEUTRAL,"TierMilestoneFixture","TierMilestoneFixture"));
            for(int i=0;i<3;i++)LegendaryExpansionProbe.kill(h,p,EntityType.ZOMBIE);rank(h,s,3,0,1,"Awakened");
            String title=LegendaryExpansionProbe.legend(s).legendTitle();String expected=LegendTitles.of(seed,"minecraft:zombie","",EntityType.ZOMBIE.getDescription().getString(),"","skyfall",LegendaryExpansionProbe.legend(s).alignment(),false);
            h.assertTrue(title.equals(expected),"Actual native Zombie title differs from canon derivation: "+title+" vs "+expected);exact(h,s,seed,title);saved(h,s);
            LegendaryExpansionProbe.kill(h,p,EntityType.WITHER);rank(h,s,4,1,1,"Awakened");
            LegendaryExpansionProbe.kill(h,p,EntityType.WITHER);rank(h,s,5,2,1,"Awakened");
            var before2=Map.copyOf(map(s));String selected2=LegacyWeaponRules.selectNext(seed,2,before2,true);
            LegendaryExpansionProbe.kill(h,p,EntityType.ZOMBIE);rank(h,s,6,2,2,"Mythic");h.assertTrue(majors(s).contains(selected2)&&majors(s).containsAll(LegacyWeaponRules.existingMajors(before2)),"Actual Mythic random slot not deterministic compatible selection");exact(h,s,seed,title);saved(h,s);
            for(int i=0;i<3;i++)LegendaryExpansionProbe.kill(h,p,EntityType.ZOMBIE);rank(h,s,9,2,2,"Mythic");
            var before3=Map.copyOf(map(s));String selected3=LegacyWeaponRules.selectNext(seed,3,before3,true);
            LegendaryExpansionProbe.kill(h,p,EntityType.WITHER);rank(h,s,10,3,3,"God-Grade");h.assertTrue(majors(s).contains(selected3)&&majors(s).containsAll(LegacyWeaponRules.existingMajors(before3)),"Actual God-Grade random slot not deterministic compatible selection");exact(h,s,seed,title);saved(h,s);
            var frozen=Set.copyOf(majors(s));for(int i=0;i<5;i++)LegendaryExpansionProbe.kill(h,p,EntityType.ZOMBIE);rank(h,s,15,3,3,"God-Grade");h.assertTrue(Set.copyOf(majors(s)).equals(frozen),"Later real kills rerolled 3 majors");exact(h,s,seed,title);saved(h,s);
            log("actual natural tier 3→6+2→10+3, both thresholds strictly required, all 3 deterministic major selections="+frozen+" exact native title="+title+" six total cap "+map(s));h.succeed();
        }finally{cfg.set(oldT);WeaponTraitConfig.MYTHIC_KILLS.set(oldM);WeaponTraitConfig.MYTHIC_BOSSES.set(oldMB);WeaponTraitConfig.GOD_KILLS.set(oldG);WeaponTraitConfig.GOD_BOSSES.set(oldGB);SuperPatchConfig.WEAPON_LEGENDS_AWAKEN_KILLS.set(oldBase);WeaponTraitConfig.BOSS_AWAKEN_CHANCE.set(oldChance);p.remove(Entity.RemovalReason.DISCARDED);}
    }
    @GameTest(template="floor",timeoutTicks=120,batch="legend_tier_old_full")
    public static void oldFullItemKeepsAllSavedTraits(GameTestHelper h){
        if(!enabled()){h.succeed();return;}
        var p=LegendaryExpansionProbe.player(h,"OldFullFixture");int m=WeaponTraitConfig.MYTHIC_KILLS.get(),mb=WeaponTraitConfig.MYTHIC_BOSSES.get(),g=WeaponTraitConfig.GOD_KILLS.get(),gb=WeaponTraitConfig.GOD_BOSSES.get();
        try{
            WeaponTraitConfig.MYTHIC_KILLS.set(1);WeaponTraitConfig.MYTHIC_BOSSES.set(0);WeaponTraitConfig.GOD_KILLS.set(2);WeaponTraitConfig.GOD_BOSSES.set(0);
            var s=LegendaryExpansionProbe.sword(p,"Old six-slot relic");var initial=new WeaponLegendComponent(UUID.randomUUID(),0,0,true,"The Old Frozen Inscription",WeaponAlignment.VALOR,"OldFullFixture","OldFullFixture");
            s.set(ModDataComponents.WEAPON_LEGEND.get(),initial);var original=Map.of("genocide",1,"guard_breaker",1,"elemental_edge",1,"last_stand",1,"dragonbane",1,"oathbound",1);s.set(ModDataComponents.WEAPON_TRAITS.get(),new WeaponTraitsComponent(original,17d,300));s.set(DataComponents.UNBREAKABLE,new net.minecraft.world.item.component.Unbreakable(true));
            for(int i=0;i<3;i++)LegendaryExpansionProbe.kill(h,p,EntityType.ZOMBIE);rank(h,s,3,0,1,"Awakened");h.assertTrue(map(s).keySet().equals(original.keySet()),"Existing full item lost/changed trait types");exact(h,s,initial.legendId(),initial.legendTitle());saved(h,s);
            LegendaryExpansionProbe.command(h,p,4,"hearthwright legend ascend storm_vortex");s=p.getMainHandItem();h.assertTrue(map(s).keySet().equals(original.keySet())&&majors(s).equals(List.of("genocide")),"OP ascend evicted old full item trait");exact(h,s,initial.legendId(),initial.legendTitle());saved(h,s);
            log("actual old full 6-slot legacy preserved all original saved traits and UUID/title even after earned milestones/OP ascend");h.succeed();
        }finally{WeaponTraitConfig.MYTHIC_KILLS.set(m);WeaponTraitConfig.MYTHIC_BOSSES.set(mb);WeaponTraitConfig.GOD_KILLS.set(g);WeaponTraitConfig.GOD_BOSSES.set(gb);p.remove(Entity.RemovalReason.DISCARDED);}
    }
    @GameTest(template="floor",timeoutTicks=120,batch="legend_tier_op_gate")
    public static void opAscendConflictAndMaxCap(GameTestHelper h){
        if(!enabled()){h.succeed();return;}
        var p=LegendaryExpansionProbe.player(h,"AscendPrivilegeFixture");
        try{
            var s=LegendaryExpansionProbe.grant(h,p,"death_ward");UUID id=LegendaryExpansionProbe.legend(s).legendId();String title=LegendaryExpansionProbe.legend(s).legendTitle();rank(h,s,0,0,1,"Awakened");
            LegendaryExpansionProbe.command(h,p,0,"hearthwright legend ascend glacial_prison");rank(h,p.getMainHandItem(),0,0,1,"Awakened");
            h.assertTrue(!LegacyWeaponRules.canGrant(map(s),"second_dawn"),"Fatal-rescue conflict policy missing");LegendaryExpansionProbe.command(h,p,4,"hearthwright legend ascend second_dawn");rank(h,p.getMainHandItem(),0,0,1,"Awakened");
            LegendaryExpansionProbe.command(h,p,4,"hearthwright legend ascend glacial_prison");s=p.getMainHandItem();rank(h,s,0,0,2,"Mythic");h.assertTrue(majors(s).containsAll(List.of("death_ward","glacial_prison")),"Compatible second major not added");exact(h,s,id,title);saved(h,s);
            LegendaryExpansionProbe.command(h,p,4,"hearthwright legend ascend glacial_prison");rank(h,p.getMainHandItem(),0,0,2,"Mythic");
            LegendaryExpansionProbe.command(h,p,4,"hearthwright legend ascend echo_strike");s=p.getMainHandItem();rank(h,s,0,0,3,"God-Grade");h.assertTrue(majors(s).containsAll(List.of("death_ward","glacial_prison","echo_strike")),"Compatible third major not added");exact(h,s,id,title);saved(h,s);
            LegendaryExpansionProbe.command(h,p,4,"hearthwright legend ascend storm_vortex");s=p.getMainHandItem();rank(h,s,0,0,3,"God-Grade");h.assertTrue(!majors(s).contains("storm_vortex"),"Fourth major cap bypass");exact(h,s,id,title);saved(h,s);
            log("actual OP-only ascend: ordinary denied; ward/dawn conflict denied; duplicate denied; two/three compatible granted; fourth denied; zero fabricated history");h.succeed();
        }finally{p.remove(Entity.RemovalReason.DISCARDED);}
    }
    /** Read-only, exact native per-fixture damage attribution; never prevents or edits any damage. */
    public static final class LiftDamageTrace {
        final Entity target;
        LiftDamageTrace(Entity target){this.target=target;}
        @net.neoforged.bus.api.SubscribeEvent
        public void damaged(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e){
            if(e.getEntity()!=target)return;
            var s=e.getSource();
            log("lift target actual native damage source="+s.getMsgId()+" amount="+e.getNewDamage()+" direct="+s.getDirectEntity()+" owner="+s.getEntity()+" position="+target.position()+" burning="+target.isOnFire());
        }
    }
    @GameTest(template="floor",timeoutTicks=120,batch="legend_tier_multi_dispatch")
    public static void actualMultiPowerDispatchOnce(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var p=LegendaryExpansionProbe.player(h,"MultiPowerFixture");LegendaryExpansionProbe.openSky(h);
        // Like the standalone glacial probe, shelter this fixture and use a non-sunburning husk.
        // Native daylight burning can thaw an open-sky zombie within the two-tick observation,
        // obscuring the real multi-power dispatch even though Slow and Weakness were applied.
        for(int x=0;x<13;x++)for(int z=0;z<13;z++)h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x,25,z)),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        LegendaryExpansionProbe.position(h,p,6,21,6);
        var s=LegendaryExpansionProbe.grant(h,p,"glacial_prison");LegendaryExpansionProbe.command(h,p,4,"hearthwright legend ascend storm_vortex");LegendaryExpansionProbe.command(h,p,4,"hearthwright legend ascend echo_strike");s=p.getMainHandItem();rank(h,s,0,0,3,"God-Grade");
        var a=LegendaryExpansionProbe.targetKind(h,7,6,EntityType.HUSK);LegendaryExpansionProbe.position(h,a,7,21,6);var b=LegendaryExpansionProbe.target(h,3,6);LegendaryExpansionProbe.position(h,b,3,21,6);float a0=a.getHealth(),b0=b.getHealth();var trace=new LiftDamageTrace(b);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(trace);
        float initial=LegendaryExpansionProbe.hit(h,p,a),after=a.getHealth();var held=s;
        h.runAfterDelay(2,()->{try{
            log("actual multipower freeze fixture day="+h.getLevel().getDayTime()+" fire="+a.isOnFire()+" frozen="+a.getTicksFrozen()+" effects="+a.getActiveEffects()+" health="+a.getHealth());
            h.assertTrue(!a.isOnFire(),"Sheltered frost target unexpectedly burning");
            h.assertTrue(a.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)&&a.getTicksFrozen()>0,"First independent major did not apply freeze");h.assertTrue(b.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION)&&b.getDeltaMovement().y>0,"Second independent major did not apply actual lift");LegendaryExpansionProbe.near(h,after-a.getHealth(),initial,"Third echo major dispatched exact one extra health hit");LegendaryExpansionProbe.near(h,b.getHealth(),b0,"Non-damaging lift incorrectly dealt damage");float settled=a.getHealth();
            h.runAfterDelay(3,()->{try{LegendaryExpansionProbe.near(h,a.getHealth(),settled,"Secondary magical echo recursively triggered");h.assertTrue(LegendaryExpansionProbe.legend(held).kills()==0,"Multi-power dispatch invented kill history");log("one actual direct hit triggered glacial+vortex+one echo concurrently, exact HP delta "+(a0-settled)+" initial="+initial+", no recursive damage");h.succeed();}finally{net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(trace);a.discard();b.discard();p.remove(Entity.RemovalReason.DISCARDED);}});
        }catch(RuntimeException ex){net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(trace);a.discard();b.discard();p.remove(Entity.RemovalReason.DISCARDED);throw ex;}});
    }
}
