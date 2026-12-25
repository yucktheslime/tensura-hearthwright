package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.weapons.*;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.*;

/** Independent runtime tests; no production patches or simulated event bus. */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class LegendaryExpansionProbe {
    static final class PlayerFixture extends FakePlayer {
        PlayerFixture(ServerLevel level,String name){super(level,new GameProfile(UUID.randomUUID(),name));}
        @Override public void displayClientMessage(Component message,boolean actionBar){log("player feedback: "+message.getString());}
        @Override public void sendSystemMessage(Component message){log("command feedback: "+message.getString());}
    }
    static void log(String s){System.out.println("[HEARTHWRIGHT_LEGEND_EXPANSION_TEST] "+s);}
    static void position(GameTestHelper h,Entity e,int x,int y,int z){var p=h.absolutePos(new BlockPos(x,y,z));e.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);}
    static PlayerFixture player(GameTestHelper h,String name){var p=new PlayerFixture(h.getLevel(),name);position(h,p,6,1,6);p.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1024.0);return p;}
    static ItemStack sword(PlayerFixture p,String name){var s=new ItemStack(Items.NETHERITE_SWORD);if(name!=null)s.set(DataComponents.CUSTOM_NAME,Component.literal(name));p.setItemSlot(EquipmentSlot.MAINHAND,s);return s;}
    static WeaponLegendComponent legend(ItemStack s){return s.get(ModDataComponents.WEAPON_LEGEND.get());}
    static boolean awake(ItemStack s){return legend(s)!=null&&legend(s).awakened();}
    static Set<String> traits(ItemStack s){var t=s.get(ModDataComponents.WEAPON_TRAITS.get());return t==null?Set.of():Set.copyOf(t.traits().keySet());}
    static void near(GameTestHelper h,double got,double expected,String msg){h.assertTrue(Math.abs(got-expected)<.05,msg+" actual="+got+" expected="+expected);}
    static void command(GameTestHelper h,PlayerFixture p,int perm,String cmd){h.getLevel().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(perm),cmd);}
    static void assertOneRegistry(GameTestHelper h,ItemStack s){var id=legend(s).legendId();h.assertTrue(!id.equals(WeaponLegendComponent.ZERO_UUID),"Invalid zero legend UUID");h.assertTrue(WeaponLegendRegistry.get(h.getLevel()).getAll().stream().filter(r->r.legendId().equals(id)).count()==1,"Expected precisely one registry record for actual legend");}
    static LivingEntity kill(GameTestHelper h,PlayerFixture p,EntityType<?> type){var victim=(LivingEntity)type.create(h.getLevel());position(h,victim,7,1,6);if(victim instanceof Mob m)m.setNoAi(true);h.assertTrue(h.getLevel().addFreshEntity(victim),"Fixture victim failed to join");victim.setHealth(.1f);p.setOnGround(true);p.fallDistance=0;p.setSprinting(false);p.resetAttackStrengthTicker();p.hurtMarked=false;victim.hurt(h.getLevel().damageSources().playerAttack(p),Float.MAX_VALUE);h.assertTrue(!victim.isAlive(),"Actual death fixture failed for "+type);victim.discard();return victim;}
    @SuppressWarnings("unchecked") static <T> ModConfigSpec.ConfigValue<T> config(String field){
        try{return (ModConfigSpec.ConfigValue<T>)WeaponTraitConfig.class.getField(field).get(null);}catch(ReflectiveOperationException e){throw new IllegalStateException("Candidate config field unavailable: "+field,e);}
    }
    static void fund(PlayerFixture p,double current){try{
        var attr=Class.forName("io.github.manasmods.tensura.registry.attribute.TensuraAttributes");
        for(String key:new String[]{"MAX_MAGICULE","MAX_AURA"}){@SuppressWarnings("unchecked") var holder=(net.minecraft.core.Holder<Attribute>)attr.getField(key).get(null);p.getAttribute(holder).setBaseValue(1_000_000.0);}
        var state=Class.forName("io.github.manasmods.tensura.storage.TensuraStorages").getMethod("getExistenceFrom",LivingEntity.class).invoke(null,p);
        var api=Class.forName("io.github.manasmods.tensura.storage.ep.IExistence");
        for(String key:new String[]{"setEP","setMagicule","setAura"})api.getMethod(key,double.class).invoke(state,current);
        api.getMethod("markDirty").invoke(state);
    }catch(ReflectiveOperationException ex){throw new IllegalStateException("Native Tensura fixture",ex);}}
    static double magic(PlayerFixture p){return TensuraBridge.getMagicules(p).orElseThrow(()->new IllegalStateException("Native Tensura magicule API missing"));}
    static boolean enabled(){return Boolean.getBoolean("hearthwright.probe.legendExpansion");}
    static void openSky(GameTestHelper h){for(int x=0;x<13;x++)for(int z=0;z<13;z++)h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x,20,z)),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());}

    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_milestone")
    public static void actualMilestoneNameIndependence(GameTestHelper h){
        if(!enabled()){log("EXPANSION NOT REQUESTED");h.succeed();return;}
        var chance=LegendaryExpansionProbe.<Double>config("BOSS_AWAKEN_CHANCE");var expanded=LegendaryExpansionProbe.<Boolean>config("EXPANDED_POWERS");boolean oldExpanded=expanded.get();double beforeChance=chance.get();int beforeThreshold=SuperPatchConfig.WEAPON_LEGENDS_AWAKEN_KILLS.get();
        var p=player(h,"MilestoneFixture");Set<String> powersObserved=new HashSet<>();Set<UUID> unique=new HashSet<>();
        try{
            chance.set(0d);expanded.set(true);SuperPatchConfig.WEAPON_LEGENDS_AWAKEN_KILLS.set(3);
            int i=0;
            for(String expected:LegacyWeaponRules.MAJOR_IDS){
                // Seed only fresh UUID, never kill count or a major. This covers every real weighted bucket
                // deterministically instead of waiting for rare random outcomes. Same name cannot force power.
                UUID seed;do{seed=UUID.randomUUID();}while(!LegacyWeaponRules.select(seed,true).equals(expected)||unique.contains(seed));
                h.assertTrue(LegacyWeaponRules.select(seed,"minecraft:wither","").equals(LegacyWeaponRules.select(seed,"minecraft:sheep","storm")),"Same UUID selector changed with victim or variant");
                var stack=sword(p,"Genocide");stack.set(ModDataComponents.WEAPON_LEGEND.get(),new WeaponLegendComponent(seed,0,0,false,"",WeaponAlignment.NEUTRAL,"MilestoneFixture","MilestoneFixture"));
                kill(h,p,EntityType.ZOMBIE);h.assertTrue(legend(stack)!=null&&legend(stack).kills()==1&&!awake(stack),"Premature awakening/incorrect real kill count");
                kill(h,p,EntityType.ZOMBIE);h.assertTrue(legend(stack).kills()==2&&!awake(stack),"Awakening below actual milestone");
                kill(h,p,i%2==0?EntityType.HUSK:EntityType.SHEEP);h.assertTrue(awake(stack)&&legend(stack).kills()==3,"Actual kill milestone failed");
                h.assertTrue(legend(stack).legendId().equals(seed),"Real milestone rerolled the fresh UUID");h.assertTrue(unique.add(legend(stack).legendId()),"Acquisition generated duplicate UUID");assertOneRegistry(h,stack);
                var keys=traits(stack);var major=keys.stream().filter(LegacyWeaponRules::isMajor).toList();h.assertTrue(major.size()==1&&major.getFirst().equals(expected),"Actual milestone selected wrong weighted major: "+major+" expected "+expected);powersObserved.add(major.getFirst());
                var id=legend(stack).legendId();var title=legend(stack).legendTitle();stack.set(DataComponents.CUSTOM_NAME,Component.literal("Death Sentence"));
                kill(h,p,EntityType.SHEEP);h.assertTrue(legend(stack).legendId().equals(id)&&legend(stack).legendTitle().equals(title),"Rename or later kill rerolled identity/title");
                h.assertTrue(traits(stack).containsAll(keys),"Rename removed assigned power");
                log("actual milestone i="+(i++)+" uuid="+id+" victim/title="+title+" traits="+keys);
            }
            h.assertTrue(powersObserved.size()==LegacyWeaponRules.MAJOR_IDS.size(),"Expected every weighted major actually acquired: "+powersObserved);
            log("actual milestone all registered uniquely selected weighted powers, one UUID each, 3-kill threshold and no reroll: "+powersObserved);h.succeed();
        }finally{chance.set(beforeChance);expanded.set(oldExpanded);SuperPatchConfig.WEAPON_LEGENDS_AWAKEN_KILLS.set(beforeThreshold);p.remove(Entity.RemovalReason.DISCARDED);}
    }

    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_boss")
    public static void actualBossChanceZeroOne(GameTestHelper h){
        if(!enabled()){h.succeed();return;}
        var chance=LegendaryExpansionProbe.<Double>config("BOSS_AWAKEN_CHANCE");double old=chance.get();var p=player(h,"BossRouteFixture");
        try{
            chance.set(0d);var zero=sword(p,"BossChanceZero");kill(h,p,EntityType.WITHER);
            h.assertTrue(legend(zero)!=null&&legend(zero).kills()==1&&!awake(zero),"0% boss chance awakened below milestone");
            chance.set(1d);var nonBoss=sword(p,"OrdinaryMob");kill(h,p,EntityType.ZOMBIE);h.assertTrue(legend(nonBoss).kills()==1&&!awake(nonBoss),"Ordinary hostile incorrectly qualified as boss");
            var canceled=sword(p,"CanceledBoss");var refused=EntityType.WITHER.create(h.getLevel());position(h,refused,7,1,6);refused.setNoAi(true);h.assertTrue(h.getLevel().addFreshEntity(refused),"Canceled boss fixture join failed");
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDeathEvent> cancel=e->{if(e.getEntity()==refused){e.setCanceled(true);refused.setHealth(10f);}};
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,net.neoforged.neoforge.event.entity.living.LivingDeathEvent.class,cancel);
            try{refused.hurt(h.getLevel().damageSources().playerAttack(p),Float.MAX_VALUE);h.assertTrue(refused.isAlive(),"Canceled death fixture did not survive");h.assertTrue(!awake(canceled)&&(legend(canceled)==null||legend(canceled).kills()==0),"Canceled actual boss death awarded fake awakening/history");}finally{net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(cancel);refused.discard();}
            var one=sword(p,"BossChanceOne");kill(h,p,EntityType.WITHER);h.assertTrue(awake(one)&&legend(one).kills()==1&&legend(one).bossKills()==1,"100% qualifying boss failed real one-kill awakening");assertOneRegistry(h,one);
            if(Boolean.getBoolean("hearthwright.probe.legendTiered")){
                var actual=legend(one);String major=LegacyWeaponRules.existingMajor(one.get(ModDataComponents.WEAPON_TRAITS.get()).traits());
                String expected=LegendTitles.of(actual.legendId(),"minecraft:wither","",EntityType.WITHER.getDescription().getString(),"",major,actual.alignment(),false);
                h.assertTrue(actual.legendTitle().equals(expected)&&actual.legendTitle().contains("Wither's Ruin"),"Actual native Wither lore title did not match canon derivation");log("actual Wither canon title="+actual.legendTitle());
            }
            log("actual Wither 0% failure/100% one-kill success, ordinary hostile excluded; selected traits="+traits(one));h.succeed();
        }finally{chance.set(old);p.remove(Entity.RemovalReason.DISCARDED);}
    }

    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_forge")
    public static void actualNativeMagiculeForge(GameTestHelper h){
        if(!enabled()){h.succeed();return;}
        var cost=LegendaryExpansionProbe.<Double>config("FORGE_COST");var chance=LegendaryExpansionProbe.<Double>config("FORGE_CHANCE");var on=LegendaryExpansionProbe.<Boolean>config("FORGE_ENABLED");
        double oldCost=cost.get(),oldChance=chance.get();boolean oldOn=on.get();var p=player(h,"ForgeRouteFixture");
        try{
            cost.set(100000d);chance.set(1d);on.set(true);
            fund(p,200000);near(h,magic(p),200000,"Native fixture initial magicules");
            var preview=sword(p,"ForgePreview");command(h,p,0,"hearthwright legend forge");near(h,magic(p),200000,"Unconfirmed forge cost");h.assertTrue(!awake(preview),"Unconfirmed forge awakened");
            var unnamed=sword(p,null);command(h,p,0,"hearthwright legend forge confirm");near(h,magic(p),200000,"Invalid unnamed item cost");h.assertTrue(!awake(unnamed),"Unnamed sword forged");
            fund(p,99999);var insufficient=sword(p,"Insufficient");command(h,p,0,"hearthwright legend forge confirm");near(h,magic(p),99999,"Insufficient forge changed balance");h.assertTrue(!awake(insufficient),"Insufficient forge awakened");
            fund(p,200000);chance.set(0d);var failed=sword(p,"IntentionalFailedForge");command(h,p,0,"hearthwright legend forge confirm");near(h,magic(p),100000,"Valid confirmed failed attempt exact cost");h.assertTrue(!awake(failed),"0% chance forge awakened");
            fund(p,200000);chance.set(1d);var success=sword(p,"IntentionalSuccessfulForge");command(h,p,0,"hearthwright legend forge confirm");success=p.getMainHandItem();near(h,magic(p),100000,"Valid confirmed successful attempt exact cost");h.assertTrue(awake(success)&&legend(success).kills()==0,"Native forge did not awaken without fake kills");assertOneRegistry(h,success);
            var uuid=legend(success).legendId();command(h,p,0,"hearthwright legend forge confirm");near(h,magic(p),100000,"Already-awakened repeat cost");h.assertTrue(legend(success).legendId().equals(uuid),"Repeat forge rerolled legend UUID");
            log("actual native forge preview/invalid/insufficient no debit; failed and successful valid attempts paid 100k, repeat no debit; traits="+traits(success));h.succeed();
        }finally{cost.set(oldCost);chance.set(oldChance);on.set(oldOn);p.remove(Entity.RemovalReason.DISCARDED);}
    }

    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_op_gate")
    public static void actualForcedPowerRequiresOp(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var p=player(h,"PrivilegeFixture");
        try{
            var s=sword(p,"ForbiddenForcedPower");command(h,p,0,"hearthwright legend awaken death_sentence");h.assertTrue(!awake(s)&&!traits(s).contains("death_sentence"),"Nonoperator forced explicit power");
            command(h,p,4,"hearthwright legend awaken death_sentence");s=p.getMainHandItem();h.assertTrue(awake(s)&&legend(s).kills()==0&&traits(s).contains("death_sentence"),"OP explicit test command missing requested power or fabricated kills");assertOneRegistry(h,s);
            log("actual Brigadier non-OP explicit trait denied; operator-only death_sentence grant works");h.succeed();
        }finally{p.remove(Entity.RemovalReason.DISCARDED);}
    }
    static ItemStack grant(GameTestHelper h,PlayerFixture p,String power){
        sword(p,"RuntimePower_"+power);command(h,p,4,"hearthwright legend awaken "+power);var s=p.getMainHandItem();h.assertTrue(awake(s)&&traits(s).contains(power),"Actual OP fixture power grant failed: "+power);return s;
    }
    static Mob target(GameTestHelper h,int x,int z){return targetKind(h,x,z,EntityType.ZOMBIE);}
    static Mob targetKind(GameTestHelper h,int x,int z,EntityType<? extends Mob> type){var mob=type.create(h.getLevel());position(h,mob,x,1,z);mob.setNoAi(true);mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);mob.setHealth(1000);h.assertTrue(h.getLevel().addFreshEntity(mob),"Native hostile target failed to join");return mob;}
    static float hit(GameTestHelper h,PlayerFixture p,LivingEntity victim){victim.invulnerableTime=0;float before=victim.getHealth();h.assertTrue(victim.hurt(h.getLevel().damageSources().playerAttack(p),5f),"Actual direct positive hit failed");h.assertTrue(victim.getHealth()<before,"No actual health damage from confirmed hit");return before-victim.getHealth();}
    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_lost_enemy")
    public static void actualLostLegendEnemyOneClaim(GameTestHelper h){
        if(!enabled()){h.succeed();return;}
        var chance=LegendaryExpansionProbe.<Double>config("LOST_ENEMY_CHANCE");var on=LegendaryExpansionProbe.<Boolean>config("LOST_ENEMY_ENABLED");double oldChance=chance.get();boolean oldOn=on.get();var l=h.getLevel();var p=player(h,"LostLegendProbe");
        var registry=WeaponLegendRegistry.get(l);h.assertTrue(registry.getAll().stream().noneMatch(r->r.state()==LegendState.LOST),"Fixture world already has lost entries");
        on.set(true);chance.set(0d);
        var actual=grant(h,p,"glacial_prison");var uuid=legend(actual).legendId();var exactTraits=traits(actual);var title=legend(actual).legendTitle();
        h.assertTrue(registry.get(uuid).orElseThrow().state()==LegendState.HELD,"Initial actual grant not HELD");
        // Transfer, not clone: actual ItemEntity is destroyed by the game entity lifecycle.
        p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);var dropped=new net.minecraft.world.entity.item.ItemEntity(l,p.getX(),p.getY(),p.getZ(),actual);h.assertTrue(l.addFreshEntity(dropped),"Actual dropped legendary item creation failed");dropped.kill();
        h.assertTrue(registry.get(uuid).orElseThrow().state()==LegendState.LOST,"Actual item KILLED removal did not set LOST state");
        var rejected=target(h,2,2);h.runAfterDelay(4,()->{h.assertTrue(rejected.getMainHandItem().isEmpty()&&registry.get(uuid).orElseThrow().state()==LegendState.LOST,"Chance 0 hostile somehow claimed lost legend");chance.set(1d);
            var carrier=target(h,3,3);h.runAfterDelay(4,()->{h.assertTrue(awake(carrier.getMainHandItem()),"Chance 1 actual new hostile did not receive lost legend");var resumed=carrier.getMainHandItem();h.assertTrue(legend(resumed).legendId().equals(uuid)&&traits(resumed).equals(exactTraits)&&legend(resumed).legendTitle().equals(title),"Recovered actual legend changed UUID/power/title");h.assertTrue(registry.get(uuid).orElseThrow().state()==LegendState.HELD,"Lost legend carrier did not claim registry HELD");assertOneRegistry(h,resumed);
                var duplicate=target(h,4,4);h.runAfterDelay(4,()->{try{h.assertTrue(duplicate.getMainHandItem().isEmpty(),"Second fresh hostile duplicated same lost legend");h.assertTrue(registry.get(uuid).orElseThrow().state()==LegendState.HELD,"Claimed legend lost state unexpectedly");log("actual ItemEntity destruction→LOST, chance 0 no carrier, chance 1 exact new hostile recovery and no duplicate carrier");h.succeed();}finally{chance.set(oldChance);on.set(oldOn);rejected.discard();carrier.discard();duplicate.discard();p.remove(Entity.RemovalReason.DISCARDED);}});
            });
        });
    }

    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_death_sentence")
    public static void deathSentenceTwoRealHits(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var p=player(h,"SentenceOne");var other=player(h,"SentenceTwo");var first=grant(h,p,"death_sentence");var second=grant(h,other,"death_sentence");var a=target(h,7,6);var b=target(h,8,8);
        hit(h,p,a);hit(h,p,b);h.assertTrue(a.isAlive()&&b.isAlive(),"First actual strike incorrectly executed high-HP targets");
        h.runAfterDelay(2,()->{h.assertTrue(a.isAlive()&&b.isAlive(),"First queued strike executed instead of marked");hit(h,p,a);hit(h,other,b);
            h.runAfterDelay(2,()->{h.assertTrue(!a.isAlive(),"Same wielder/legend second real damaging strike did not execute");h.assertTrue(b.isAlive(),"Different wielder/legend consumed prior mark");hit(h,other,b);
                h.runAfterDelay(2,()->{try{h.assertTrue(!b.isAlive(),"Second strike from replacement mark did not execute");h.assertTrue(legend(first).kills()==0&&legend(second).kills()==0,"Derived execution inflated real weapon kill count");log("Death Sentence actual first hit mark, same owner/legend second execution, other owner cannot consume old mark, replacement mark executes; no derived kill history");h.succeed();}finally{a.discard();b.discard();p.remove(Entity.RemovalReason.DISCARDED);other.remove(Entity.RemovalReason.DISCARDED);}});
            });
        });
    }

    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_glacial") public static void glacialPrison(GameTestHelper h){strike(h,"glacial_prison");}
    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_storm") public static void stormVortex(GameTestHelper h){strike(h,"storm_vortex");}
    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_inferno") public static void infernoEruption(GameTestHelper h){strike(h,"inferno_eruption");}
    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_thunder") public static void thunderChain(GameTestHelper h){strike(h,"thunder_chain");}
    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_void") public static void voidRift(GameTestHelper h){strike(h,"void_rift");}
    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_seismic") public static void seismicPulse(GameTestHelper h){strike(h,"seismic_pulse");}
    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_tidal") public static void tidalCage(GameTestHelper h){strike(h,"tidal_cage");}
    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_echo") public static void echoStrike(GameTestHelper h){strike(h,"echo_strike");}
    static void strike(GameTestHelper h,String power){
        if(!enabled()){h.succeed();return;}var p=player(h,"StrikeFixture");openSky(h);if(power.equals("glacial_prison"))for(int x=0;x<13;x++)for(int z=0;z<13;z++)h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x,25,z)),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());position(h,p,6,21,6);grant(h,p,power);var primary=targetKind(h,7,6,power.equals("glacial_prison")?EntityType.HUSK:EntityType.ZOMBIE);position(h,primary,7,21,6);var neighbor=target(h,3,6);position(h,neighbor,3,21,6);var innocent=h.spawn(EntityType.SHEEP,new BlockPos(4,1,7));position(h,innocent,4,21,7);innocent.setNoAi(true);float innocentHealth=innocent.getHealth(),neighborHealth=neighbor.getHealth();float first=hit(h,p,primary),after=primary.getHealth();
        h.runAfterDelay(2,()->{try{
            h.assertTrue(innocent.getHealth()==innocentHealth&&!innocent.isOnFire()&&!innocent.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION),"Signature damaged neutral non-enemy");
            var fx=net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;
            switch(power){
              case "glacial_prison" -> {h.assertTrue(primary.hasEffect(fx)&&primary.getEffect(fx).getAmplifier()>=8&&primary.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS),"Actual glacial prison status missing");log("glacial freeze fixture native fire="+primary.isOnFire()+" frozen="+primary.getTicksFrozen()+" hp="+primary.getHealth());h.assertTrue(primary.getTicksFrozen()>0,"Actual frozen status missing");}
              case "storm_vortex" -> {h.assertTrue(neighbor.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION)&&neighbor.getDeltaMovement().y>0,"Actual nearby vortex lift missing");}
              case "inferno_eruption" -> h.assertTrue(neighbor.isOnFire()&&neighbor.getHealth()<neighborHealth,"Actual eruption nearby burn/damage missing");
              case "thunder_chain" -> h.assertTrue(neighbor.getHealth()<neighborHealth,"Actual lightning chain damage missing");
              case "void_rift" -> h.assertTrue(neighbor.hasEffect(fx)&&neighbor.getHealth()<neighborHealth,"Actual rift slow/damage missing");
              case "seismic_pulse" -> h.assertTrue(neighbor.getHealth()<neighborHealth&&neighbor.getDeltaMovement().x<0,"Actual seismic damage/outward velocity missing");
              case "tidal_cage" -> h.assertTrue(neighbor.hasEffect(fx)&&neighbor.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS)&&neighbor.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN),"Actual tidal status missing");
              case "echo_strike" -> h.assertTrue(primary.getHealth()<after,"Actual echo did not inflict second health damage");
            }
            log("actual signature "+power+" primary initial hit="+first+" primary after="+primary.getHealth()+" neighbor HP="+neighborHealth+"→"+neighbor.getHealth()+" velocity="+neighbor.getDeltaMovement()+" effects="+neighbor.getActiveEffects()+" neutral protected");h.succeed();
        }finally{primary.discard();neighbor.discard();innocent.discard();p.remove(Entity.RemovalReason.DISCARDED);}});
    }

    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_aegis")
    public static void adaptiveAegisActualMitigation(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var p=player(h,"AegisGrant");var shield=grant(h,p,"adaptive_aegis");p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);var defended=target(h,8,6);var control=target(h,8,8);var attacker=target(h,6,8);
        try{defended.setItemSlot(EquipmentSlot.MAINHAND,shield);var src=h.getLevel().damageSources().mobAttack(attacker);float c=control.getHealth(),d=defended.getHealth();control.hurt(src,20f);defended.hurt(src,20f);float normal=c-control.getHealth(),actual=d-defended.getHealth();h.assertTrue(normal>0,"Aegis neutral control no positive damage");near(h,actual,normal*.25,"Actual adaptive aegis health mitigation");log("actual aegis normal health damage="+normal+" shield damage="+actual);h.succeed();}
        finally{defended.discard();control.discard();attacker.discard();p.remove(Entity.RemovalReason.DISCARDED);}
    }
    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_death_ward")
    public static void deathWardFatalCooldown(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var p=player(h,"WardGrant");var ward=grant(h,p,"death_ward");p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);var holder=target(h,8,6);var attacker=target(h,6,8);
        try{holder.setItemSlot(EquipmentSlot.MAINHAND,ward);holder.hurt(h.getLevel().damageSources().mobAttack(attacker),Float.MAX_VALUE);h.assertTrue(holder.isAlive(),"Actual ward failed to prevent first fatal hit");near(h,holder.getHealth(),holder.getMaxHealth()*.5,"Actual ward half-health restoration");holder.invulnerableTime=0;holder.hurt(h.getLevel().damageSources().mobAttack(attacker),Float.MAX_VALUE);h.assertTrue(!holder.isAlive(),"Ward incorrectly prevented second fatal blow during cooldown");log("actual fatal ward restored 50% once, immediately repeated fatal hit killed correctly");h.succeed();}
        finally{holder.discard();attacker.discard();p.remove(Entity.RemovalReason.DISCARDED);}
    }
    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_rally")
    public static void sovereignRallyActualAllies(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var p=player(h,"RallyGrant");var rally=grant(h,p,"sovereign_rally");p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);var holder=EntityType.SHEEP.create(h.getLevel());position(h,holder,6,1,6);holder.setNoAi(true);h.assertTrue(h.getLevel().addFreshEntity(holder),"Living non-undead rally holder could not join");holder.setItemSlot(EquipmentSlot.MAINHAND,rally);var enemy=target(h,4,6);var ally=EntityType.WOLF.create(h.getLevel());position(h,ally,7,1,6);ally.setTame(true,false);ally.setOwnerUUID(holder.getUUID());ally.setNoAi(true);h.assertTrue(h.getLevel().addFreshEntity(ally),"Actual tame ally fixture failed");
        h.runAfterDelay(22,()->{try{var strength=net.minecraft.world.effect.MobEffects.DAMAGE_BOOST;var regen=net.minecraft.world.effect.MobEffects.REGENERATION;var speed=net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED;log("actual rally holder effects="+holder.getActiveEffects()+" ally effects="+ally.getActiveEffects()+" hostile effects="+enemy.getActiveEffects()+" holder ticks="+holder.tickCount);h.assertTrue(holder.hasEffect(strength)&&holder.hasEffect(regen)&&holder.hasEffect(speed),"Actual rally failed living non-undead holder pulse");h.assertTrue(ally.hasEffect(strength)&&ally.hasEffect(regen)&&ally.hasEffect(speed),"Actual rally failed owned ally pulse");h.assertTrue(!enemy.hasEffect(strength)&&!enemy.hasEffect(regen),"Rally incorrectly buffed unrelated hostile");log("actual rally holder+owned tame ally buff, unrelated hostile excluded");h.succeed();}
        finally{holder.discard();enemy.discard();ally.discard();p.remove(Entity.RemovalReason.DISCARDED);}});
    }

    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_expiry")
    public static void actualExpiryExtensionVetoThenTrueLoss(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var l=h.getLevel();var p=player(h,"ExpiryGrant");var item=grant(h,p,"storm_vortex");var uuid=legend(item).legendId();var registry=WeaponLegendRegistry.get(l);
        p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);var dropped=new net.minecraft.world.entity.item.ItemEntity(l,p.getX(),p.getY(),p.getZ(),item);dropped.lifespan=1;dropped.setNoPickUpDelay();h.assertTrue(l.addFreshEntity(dropped),"Actual expiry item could not join");
        boolean[] saw={false};java.util.function.Consumer<net.neoforged.neoforge.event.entity.item.ItemExpireEvent> extend=e->{if(e.getEntity()==dropped){saw[0]=true;e.addExtraLife(30);}};
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,net.neoforged.neoforge.event.entity.item.ItemExpireEvent.class,extend);
        h.runAfterDelay(4,()->{try{h.assertTrue(saw[0]&&dropped.isAlive(),"Actual item expiration extension fixture failed");h.assertTrue(registry.get(uuid).orElseThrow().state()==LegendState.HELD,"Extended item remained alive but ledger incorrectly marked LOST");}finally{net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(extend);}
            dropped.lifespan=1; // actual native tick now expires without extension, not synthetic event posting
            h.runAfterDelay(4,()->{try{h.assertTrue(dropped.isRemoved(),"Actual no-extension expiration did not remove item");h.assertTrue(registry.get(uuid).orElseThrow().state()==LegendState.LOST,"Confirmed terminal expiry failed to mark LOST");log("actual ItemExpireEvent lifespan extension kept item alive and ledger HELD; terminal actual expiry became LOST");h.succeed();}finally{registry.markHeld(uuid);p.remove(Entity.RemovalReason.DISCARDED);}});
        });
    }

    @GameTest(template="floor",timeoutTicks=120,batch="legend_expansion_invalid_hit")
    public static void noSignatureOnLateSwapZeroOrCanceled(GameTestHelper h){
        if(!enabled()){h.succeed();return;}var l=h.getLevel();var p=player(h,"InvalidHitProbe");var powered=grant(h,p,"glacial_prison");var swapped=target(h,7,6);var zero=target(h,8,6);var canceled=target(h,9,6);
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre> late=e->{if(e.getEntity()==swapped)p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.STICK));if(e.getEntity()==zero)e.setNewDamage(0);};
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> deny=e->{if(e.getEntity()==canceled)e.setCanceled(true);};
        var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST,net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre.class,late);bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class,deny);
        try{swapped.hurt(l.damageSources().playerAttack(p),5f);p.setItemSlot(EquipmentSlot.MAINHAND,powered);zero.hurt(l.damageSources().playerAttack(p),5f);canceled.hurt(l.damageSources().playerAttack(p),5f);}
        finally{bus.unregister(late);bus.unregister(deny);}
        h.runAfterDelay(2,()->{try{var slow=net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;h.assertTrue(!swapped.hasEffect(slow)&&!zero.hasEffect(slow)&&!canceled.hasEffect(slow),"Signature triggered despite late held-stack swap, zero, or canceled damage");h.assertTrue(swapped.getTicksFrozen()==0&&zero.getTicksFrozen()==0&&canceled.getTicksFrozen()==0,"Invalid hit froze target");log("actual expanded signature rejected late held-swap, zero-health-damage and canceled incoming damage");h.succeed();}finally{swapped.discard();zero.discard();canceled.discard();p.remove(Entity.RemovalReason.DISCARDED);}});
    }

}
