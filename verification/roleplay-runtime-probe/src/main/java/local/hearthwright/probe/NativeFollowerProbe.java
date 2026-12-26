package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.modules.follower.NativeFollowerOrders;
import dev.yucktheslime.tensurahearthwright.modules.follower.NativeFollowerOrders.Order;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class NativeFollowerProbe {
    @GameTest(template="floor",timeoutTicks=120,batch="native_follower")
    public static void actualNativeFollowOrdersAndDefensiveTarget(GameTestHelper h) throws ReflectiveOperationException {
        var level=h.getLevel();
        BlockPos pos=h.absolutePos(new BlockPos(4,1,4));
        var npc=(AgeableMob)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
        var zombie=EntityType.ZOMBIE.create(level);
        h.assertTrue(npc!=null&&zombie!=null,"Missing native fixture");
        FakePlayer leader=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"FollowerOwner"));
        FakePlayer stranger=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"FollowerStranger"));
        try {
            npc.setAge(0);
            npc.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5);
            zombie.setPos(pos.getX()+2.5,pos.getY(),pos.getZ()+0.5);
            leader.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+1.5);
            stranger.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+1.5);
            h.assertTrue(level.addFreshEntity(npc)&&level.addFreshEntity(zombie),"Actual native fixture could not join");
            npc.getClass().getMethod("setProfession",VillagerProfession.class).invoke(npc,VillagerProfession.NONE);
            npc.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
            npc.setCustomName(Component.literal("Follower Test"));
            UUID id=npc.getUUID();
            String name=npc.getName().getString();
            Component customName=npc.getCustomName();
            Object clothes=npc.getClass().getMethod("getClothes").invoke(npc);
            h.assertTrue(!NativeFollowerOrders.order(leader,npc,Order.PROTECT),"Unrecruited villager was claimed");
            var brain=npc.getClass().getMethod("getVillagerBrain").invoke(npc);
            var states=Class.forName("net.conczin.mca.entity.ai.MoveState");
            var follow=java.util.Arrays.stream(states.getEnumConstants()).filter(x->"FOLLOW".equals(x.toString())).findFirst().orElseThrow();
            brain.getClass().getMethod("setMoveState",states,Player.class).invoke(brain,follow,leader);
            h.assertTrue(NativeFollowerOrders.nativeFollower(npc,leader),"Real native follow memory not recognized");
            h.assertTrue(!NativeFollowerOrders.order(stranger,npc,Order.PROTECT),"Stranger changed native follower order");
            h.assertTrue(NativeFollowerOrders.order(leader,npc,Order.PROTECT),"Protect order rejected");
            zombie.setCustomName(Component.literal("Named Test Enemy"));
            h.assertTrue(!NativeFollowerOrders.offerThreat((PathfinderMob)npc,leader,zombie),"Named target should be conservatively rejected");
            zombie.setCustomName(null);
            h.assertTrue(NativeFollowerOrders.offerThreat((PathfinderMob)npc,leader,zombie),"Actual nearby vanilla hostile was not assigned");
            h.assertTrue(npc.getTarget()==zombie,"Native mob target not assigned");
            h.assertTrue(NativeFollowerOrders.order(leader,npc,Order.FOLLOW),"Follow-only order failed");
            h.assertTrue(npc.getTarget()==null&&!NativeFollowerOrders.isProtecting(npc,leader),"Own combat target was not cleared");
            h.assertTrue(!NativeFollowerOrders.offerThreat((PathfinderMob)npc,leader,zombie),"Follow-only should not add defense goal");
            h.assertTrue(NativeFollowerOrders.order(leader,npc,Order.WAIT),"Native STAY transition failed");
            h.assertTrue(!NativeFollowerOrders.nativeFollower(npc,leader)&&McaBridge.getFollowingPlayerUuid(npc).isEmpty(),"Native follow was not released");
            h.assertTrue(!NativeFollowerOrders.order(leader,npc,Order.PROTECT),"Stale ownership enabled protect after wait");
            h.assertTrue(npc.getUUID().equals(id)&&level.getEntity(id)==npc,"Native UUID or live actor changed");
            // MCA display labels legitimately append MoveState suffix (FOLLOW/STAY); compare the actual native name.
            h.assertTrue(npc.getName().getString().equals(name)&&java.util.Objects.equals(customName,npc.getCustomName()),"Native personal name changed");
            h.assertTrue(npc.getMainHandItem().is(Items.IRON_SWORD)&&clothes.equals(npc.getClass().getMethod("getClothes").invoke(npc)),"Equipment or outfit changed");
            h.succeed();
        } finally {npc.discard();zombie.discard();}
    }

    @GameTest(template="floor",timeoutTicks=160,batch="native_follower_physical")
    public static void actualNativeFollowerMelee(GameTestHelper h) throws ReflectiveOperationException {
        var level=h.getLevel();
        BlockPos pos=h.absolutePos(new BlockPos(4,1,4));
        var npc=(AgeableMob)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
        var husk=EntityType.HUSK.create(level);
        h.assertTrue(npc!=null&&husk!=null,"Missing native melee fixture");
        // Official GameTest mock is a clientless login and MCA Quests sends registered-client
        // payloads to it on global ticks. A packetless FakePlayer remains outside the online
        // broadcast list; only the UUID lookup is scoped to this real server tick fixture.
        FakePlayer leader=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"MeleeFollowerOwner")) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) {
                return source.getDirectEntity()!=husk || source.getEntity()!=husk;
            }
        };
        var playerList=level.getServer().getPlayerList();
        var playersField=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
        playersField.setAccessible(true);
        @SuppressWarnings("unchecked") var lookup=(java.util.Map<UUID,ServerPlayer>)playersField.get(playerList);
        FakePlayer stranger=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"MeleeStranger"));
        boolean[] hit={false},death={false},leaderHit={false};
        Consumer<LivingDamageEvent.Post> damage=e->{
            if(e.getEntity()==leader&&e.getSource().getEntity()==husk&&e.getNewDamage()>0) leaderHit[0]=true;
            if(e.getEntity()==husk&&e.getSource().getEntity()==npc&&e.getSource().getDirectEntity()==npc&&e.getNewDamage()>0) {
                hit[0]=true;
                org.slf4j.LoggerFactory.getLogger("NativeFollowerProbe").info("Real native NPC melee amount={} source={} actor={}",e.getNewDamage(),e.getSource().typeHolder().unwrapKey(),npc.getUUID());
            }
        };
        Consumer<LivingDeathEvent> dead=e->{if(e.getEntity()==husk) {
            death[0]=e.getSource().getEntity()==npc&&e.getSource().getDirectEntity()==npc;
            org.slf4j.LoggerFactory.getLogger("NativeFollowerProbe").info("Native NPC fatal source={} actualActor={}",e.getSource().typeHolder().unwrapKey(),death[0]);
        }};
        Runnable cleanup=()->{
            NeoForge.EVENT_BUS.unregister(damage);NeoForge.EVENT_BUS.unregister(dead);
            npc.discard();husk.discard();
            lookup.remove(leader.getUUID(),leader);
        };
        boolean scheduled=false;
        try {
            h.assertTrue(lookup.putIfAbsent(leader.getUUID(),leader)==null,"Fixture UUID collision");
            h.assertTrue(playerList.getPlayer(leader.getUUID())==leader&&!playerList.getPlayers().contains(leader),"Packetless scoped UUID lookup did not register owner");
            leader.setGameMode(GameType.SURVIVAL);
            leader.getAbilities().invulnerable=false;
            // FakePlayer never ticks, so its vanilla join-protection timer never expires.
            var joinGrace=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            joinGrace.setAccessible(true);
            org.slf4j.LoggerFactory.getLogger("NativeFollowerProbe").info("Fixture join grace ticks={}",joinGrace.getInt(leader));
            joinGrace.setInt(leader,0);
            leader.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+2.5);
            stranger.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+2.5);
            npc.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5);
            npc.finalizeSpawn(level,level.getCurrentDifficultyAt(pos),net.minecraft.world.entity.MobSpawnType.COMMAND,null);
            npc.setAge(0);
            husk.setPos(pos.getX()+1.8,pos.getY(),pos.getZ()+0.5);
            husk.setNoAi(true);husk.setHealth(1);
            h.assertTrue(level.addFreshEntity(npc)&&level.addFreshEntity(husk),"Actual native melee entities could not join");
            npc.getClass().getMethod("setProfession",VillagerProfession.class).invoke(npc,VillagerProfession.NONE);
            // MCA 7.7.36-beta.3 equips its inventory stack by reference and clears idle hand slots.
            // Give gear via that real inventory ownership model rather than a transient hand-only prop.
            var inventory=(net.minecraft.world.Container)npc.getClass().getMethod("getInventory").invoke(npc);
            ItemStack sword=new ItemStack(Items.IRON_SWORD);
            sword.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal("Melee Follower's Sword"));
            int slot=-1;
            for(int i=0;i<inventory.getContainerSize();i++) if(inventory.getItem(i).isEmpty()){slot=i;break;}
            h.assertTrue(slot>=0,"No empty native inventory slot");
            inventory.setItem(slot,sword);
            npc.setItemSlot(EquipmentSlot.MAINHAND,inventory.getItem(slot));
            ItemStack expectedSword=sword.copy();
            npc.setCustomName(Component.literal("Melee Follower"));
            UUID id=npc.getUUID();
            String name=npc.getName().getString();
            Object clothes=npc.getClass().getMethod("getClothes").invoke(npc);
            h.assertTrue(!NativeFollowerOrders.order(leader,npc,Order.PROTECT),"Unrecruited villager was claimed");
            var brain=npc.getClass().getMethod("getVillagerBrain").invoke(npc);
            var states=Class.forName("net.conczin.mca.entity.ai.MoveState");
            var follow=java.util.Arrays.stream(states.getEnumConstants()).filter(x->"FOLLOW".equals(x.toString())).findFirst().orElseThrow();
            brain.getClass().getMethod("setMoveState",states,Player.class).invoke(brain,follow,leader);
            h.assertTrue(NativeFollowerOrders.nativeFollower(npc,leader)&&NativeFollowerOrders.order(leader,npc,Order.PROTECT),"Native owner cannot order protect");
            h.assertTrue(!NativeFollowerOrders.order(stranger,npc,Order.PROTECT),"Stranger changed native order");
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,LivingDamageEvent.Post.class,damage);
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,LivingDeathEvent.class,dead);
            // Trigger the normal damage pipeline from the genuine hostile; do not set the follower target or damage the victim manually.
            float before=leader.getHealth();
            var nearbyBefore=level.getEntitiesOfClass(PathfinderMob.class,leader.getBoundingBox().inflate(12),m->m==npc).contains(npc);
            org.slf4j.LoggerFactory.getLogger("NativeFollowerProbe").info("Physical threat before: protected={} nativeFollow={} existingTarget={} validLOS={} canAttack={} ally={} ownerAlly={} ownerDistanceSq={} attackerDistanceSq={} candidateQuery={} profession={}",
                NativeFollowerOrders.isProtecting(npc,leader),NativeFollowerOrders.nativeFollower(npc,leader),npc.getTarget(),
                npc.getSensing().hasLineOfSight(husk),npc.canAttack(husk),npc.isAlliedTo(husk)||husk.isAlliedTo(npc),leader.isAlliedTo(husk)||husk.isAlliedTo(leader),
                npc.distanceToSqr(leader),npc.distanceToSqr(husk),nearbyBefore,McaBridge.getProfessionId(npc));
            boolean landed=husk.doHurtTarget(leader);
            org.slf4j.LoggerFactory.getLogger("NativeFollowerProbe").info("Physical threat after: protected={} nativeFollow={} actualTarget={} expectedTarget={} validLOS={} canAttack={} candidateQuery={}",
                NativeFollowerOrders.isProtecting(npc,leader),NativeFollowerOrders.nativeFollower(npc,leader),npc.getTarget(),husk.getUUID(),
                npc.getSensing().hasLineOfSight(husk),npc.canAttack(husk),level.getEntitiesOfClass(PathfinderMob.class,leader.getBoundingBox().inflate(12),m->m==npc).contains(npc));
            org.slf4j.LoggerFactory.getLogger("NativeFollowerProbe").info("Actual hostile melee result={} leaderHP={}->{} positiveEvent={} gameMode={} difficulty={}",landed,before,leader.getHealth(),leaderHit[0],leader.gameMode.getGameModeForPlayer(),level.getDifficulty());
            h.assertTrue(leaderHit[0],"Native hostile attack did not cause positive owner damage");
            h.assertTrue(npc.getTarget()==husk,"Damage-driven protect did not assign genuine attacker");
            h.runAfterDelay(100,()->{
                try{
                    org.slf4j.LoggerFactory.getLogger("NativeFollowerProbe").info("Physical follow attack result hit={} death={} targetAlive={} followerAlive={} target={} ownerPresent={}",
                        hit[0],death[0],husk.isAlive(),npc.isAlive(),npc.getTarget(),level.getServer().getPlayerList().getPlayer(leader.getUUID())==leader);
                    h.assertTrue(hit[0]&&death[0]&&!husk.isAlive(),"No genuine native follower melee fatal damage was observed");
                    h.assertTrue(npc.isAlive()&&npc.getUUID().equals(id)&&level.getEntity(id)==npc&&npc.getName().getString().equals(name),"Native follower actor changed");
                    var seen=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<ItemStack,Boolean>());
                    for(int i=0;i<inventory.getContainerSize();i++) seen.add(inventory.getItem(i));
                    for(EquipmentSlot equipmentSlot:EquipmentSlot.values()) seen.add(npc.getItemBySlot(equipmentSlot));
                    int owned=0; boolean retainedComponents=true;
                    for(ItemStack stack:seen) if(!stack.isEmpty()&&stack.is(Items.IRON_SWORD)&&
                        java.util.Objects.equals(stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME),expectedSword.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME))) {
                        owned+=stack.getCount();
                        var legendType=dev.yucktheslime.tensurahearthwright.registry.ModDataComponents.WEAPON_LEGEND.get();
                        var legend=stack.get(legendType);
                        boolean exactlyOneKill=legend!=null&&legend.kills()==1&&legend.bossKills()==0&&!legend.awakened()
                            &&!legend.legendId().equals(dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendComponent.ZERO_UUID);
                        ItemStack normalized=stack.copy(); normalized.setDamageValue(expectedSword.getDamageValue());
                        // The exact named weapon legitimately gains one recorded kill from this proved melee.
                        // Compare all other components without allowing extra metadata drift.
                        normalized.remove(legendType);
                        // The exact optional Tensura stack initialized its absent maximum EP to 0.0
                        // on first native melee. Only allow this single default initialization;
                        // a nonzero change, an altered existing value, and every other component still fail.
                        var epKey=ResourceLocation.parse("tensura:max_existence_point");
                        if(BuiltInRegistries.DATA_COMPONENT_TYPE.containsKey(epKey)) {
                            var epType=BuiltInRegistries.DATA_COMPONENT_TYPE.get(epKey);
                            Object beforeEp=expectedSword.get(epType),afterEp=normalized.get(epType);
                            boolean zeroInit=beforeEp==null&&afterEp instanceof Number n&&n.doubleValue()==0.0;
                            if(zeroInit) normalized.remove(epType);
                            org.slf4j.LoggerFactory.getLogger("NativeFollowerProbe").info("Optional native Tensura EP before={} after={} exactZeroInitialization={}",beforeEp,afterEp,zeroInit);
                        }
                        org.slf4j.LoggerFactory.getLogger("NativeFollowerProbe").info("Named sword damageBefore={} damageAfter={} realLegend={} exactlyOneKill={} otherComponentsMatch={}",
                            expectedSword.getDamageValue(),stack.getDamageValue(),legend,exactlyOneKill,ItemStack.isSameItemSameComponents(normalized,expectedSword));
                        if(!ItemStack.isSameItemSameComponents(normalized,expectedSword)) {
                            var keys=new java.util.HashSet<net.minecraft.core.component.DataComponentType<?>>();
                            keys.addAll(normalized.getComponents().keySet());keys.addAll(expectedSword.getComponents().keySet());
                            for(var key:keys) if(!java.util.Objects.equals(normalized.get(key),expectedSword.get(key))) {
                                org.slf4j.LoggerFactory.getLogger("NativeFollowerProbe").info("Sword component difference {} before={} after={}",
                                    BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(key),expectedSword.get(key),normalized.get(key));
                            }
                        }
                        retainedComponents &= exactlyOneKill && ItemStack.isSameItemSameComponents(normalized,expectedSword)
                            &&stack.getDamageValue()>=expectedSword.getDamageValue()
                            &&stack.getDamageValue()<=expectedSword.getDamageValue()+1;
                    }
                    Object currentClothes=npc.getClass().getMethod("getClothes").invoke(npc);
                    org.slf4j.LoggerFactory.getLogger("NativeFollowerProbe").info("Owned exact sword copies={} componentsPreserved={} equipped={} clothesBefore={} clothesAfter={}",
                        owned,retainedComponents,npc.getMainHandItem(),clothes,currentClothes);
                    h.assertTrue(owned==1&&retainedComponents,"Native owned gear lost, duplicated or altered");
                    h.assertTrue(clothes.equals(currentClothes),"Native outfit changed");
                    h.assertTrue(NativeFollowerOrders.order(leader,npc,Order.FOLLOW)&&!NativeFollowerOrders.isProtecting(npc,leader),"Follow order did not cancel supplemental protect");
                    h.assertTrue(NativeFollowerOrders.order(leader,npc,Order.WAIT)&&McaBridge.getFollowingPlayerUuid(npc).isEmpty(),"Native WAIT failed after real combat");
                    h.assertTrue(!NativeFollowerOrders.order(stranger,npc,Order.PROTECT)&&!NativeFollowerOrders.order(leader,npc,Order.PROTECT),"Unauthorized stale or stranger command after WAIT");
                    h.succeed();
                }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}finally{cleanup.run();}
            });
            scheduled=true;
        } finally{if(!scheduled)cleanup.run();}
    }
}
