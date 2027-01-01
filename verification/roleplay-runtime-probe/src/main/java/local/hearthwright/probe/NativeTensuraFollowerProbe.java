package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.follower.NativeFollowerOrders.Order;
import dev.yucktheslime.tensurahearthwright.modules.follower.NativeTensuraFollowerOrders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class NativeTensuraFollowerProbe {
    private static final String NS="io.github.manasmods.tensura.";
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("NativeTensuraFollowerProbe");
    static Class<?> cls(String name)throws ReflectiveOperationException{return Class.forName(NS+name);}
    static Object existence(LivingEntity e)throws ReflectiveOperationException{
        return cls("storage.TensuraStorages").getMethod("getExistenceFrom",LivingEntity.class).invoke(null,e);
    }
    static Object ex(LivingEntity e,String method)throws ReflectiveOperationException{
        return cls("storage.ep.IExistence").getMethod(method).invoke(existence(e));
    }
    @SuppressWarnings("unchecked") static void fund(LivingEntity e,double n)throws ReflectiveOperationException{
        var a=(Holder<Attribute>)cls("registry.attribute.TensuraAttributes").getField("MAX_MAGICULE").get(null);
        e.getAttribute(a).setBaseValue(n);
        var x=existence(e);
        for(String method:new String[]{"setEP","setMagicule","setAura"})cls("storage.ep.IExistence").getMethod(method,double.class).invoke(x,n);
        cls("storage.ep.IExistence").getMethod("markDirty").invoke(x);
    }
    @GameTest(template="floor",timeoutTicks=240,batch="native_tensura_follower_physical")
    @SuppressWarnings({"unchecked","rawtypes"})
    public static void realNamedGoblinNativeProtect(GameTestHelper h)throws ReflectiveOperationException{
        var level=h.getLevel(); BlockPos pos=h.absolutePos(new BlockPos(4,1,4));
        if(!ModList.get().isLoaded("tensura")){
            var wolf=EntityType.WOLF.create(level);
            var p=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"TensuraAbsent"));
            try{
                h.assertTrue(wolf!=null&&!NativeTensuraFollowerOrders.nativeOwner(p,wolf)
                    &&!NativeTensuraFollowerOrders.order(p,wolf,Order.PROTECT),"Optional mod absence must fail closed");
                LOG.info("Native Tensura absent, ordinary animals rejected");
                h.succeed();
            }finally{if(wolf!=null)wolf.discard();p.discard();}
            return;
        }
        var goblinType=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("tensura:goblin"));
        var actor=(TamableAnimal)goblinType.create(level);
        var husk=EntityType.HUSK.create(level);
        var wolf=EntityType.WOLF.create(level);
        h.assertTrue(actor!=null&&husk!=null&&wolf!=null,"Native fixtures unavailable");
        FakePlayer leader=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"GoblinOwner")) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) {
                return source.getDirectEntity()!=husk || source.getEntity()!=husk;
            }
        };
        FakePlayer stranger=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"GoblinStranger"));
        var playerList=level.getServer().getPlayerList();
        var playersField=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
        playersField.setAccessible(true);
        var lookup=(java.util.Map<UUID,ServerPlayer>)playersField.get(playerList);
        boolean[] leaderHit={false},actualHit={false},actualDeath={false};
        Consumer<LivingDamageEvent.Post> damage=e->{
            if(e.getEntity()==leader&&e.getSource().getEntity()==husk&&e.getNewDamage()>0)leaderHit[0]=true;
            if(e.getEntity()==husk&&e.getSource().getEntity()==actor&&e.getSource().getDirectEntity()==actor&&e.getNewDamage()>0){
                actualHit[0]=true;
                LOG.info("Native goblin melee amount={} source={} actor={}",e.getNewDamage(),e.getSource().typeHolder().unwrapKey(),actor.getUUID());
            }
        };
        Consumer<LivingDeathEvent> death=e->{if(e.getEntity()==husk){
            actualDeath[0]=e.getSource().getEntity()==actor&&e.getSource().getDirectEntity()==actor;
            LOG.info("Native goblin fatal direct attribution={}",actualDeath[0]);
        }};
        Runnable cleanup=()->{
            NeoForge.EVENT_BUS.unregister(damage);NeoForge.EVENT_BUS.unregister(death);
            lookup.remove(leader.getUUID(),leader);
            if(level.getPlayerByUUID(leader.getUUID())==leader)level.removePlayerImmediately(leader,Entity.RemovalReason.DISCARDED);
            actor.discard();husk.discard();wolf.discard();stranger.discard();
        };
        boolean scheduled=false;
        try{
            leader.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+2.5);leader.setGameMode(GameType.SURVIVAL);
            leader.getAbilities().invulnerable=false;
            var joinGrace=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");joinGrace.setAccessible(true);joinGrace.setInt(leader,0);
            h.assertTrue(lookup.putIfAbsent(leader.getUUID(),leader)==null,"Fixture UUID collision");
            // The native Tensura owner resolver uses Level.getPlayerByUUID. Admit only a packetless
            // player into this GameTest level (not online broadcasts) and unregister it in finally.
            level.addNewPlayer(leader);
            h.assertTrue(level.getPlayerByUUID(leader.getUUID())==leader&&playerList.getPlayer(leader.getUUID())==leader
                &&!playerList.getPlayers().contains(leader),"Native level owner lookup fixture not registered");
            stranger.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+2.5);
            actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            actor.finalizeSpawn(level,level.getCurrentDifficultyAt(pos),MobSpawnType.COMMAND,null);actor.setAge(0);
            husk.setPos(pos.getX()+1.8,pos.getY(),pos.getZ()+.5);husk.setNoAi(true);husk.setHealth(1);
            h.assertTrue(level.addFreshEntity(actor)&&level.addFreshEntity(husk),"Native fixture join failed");
            UUID id=actor.getUUID();
            h.assertTrue(!actor.isTame()&&!NativeTensuraFollowerOrders.order(leader,actor,Order.PROTECT),"Unowned wild goblin was claimed");
            h.assertTrue(!NativeTensuraFollowerOrders.order(leader,wolf,Order.PROTECT),"Non-Tensura animal was affected");
            // Exact Tensura MixinTamableAnimal posts POST_TAME_EVENT from the genuine vanilla tame path.
            // Join first while wild, so the entity-join fallback cannot manufacture the callback evidence.
            wolf.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+3.5);
            h.assertTrue(level.addFreshEntity(wolf),"Native tame event fixture could not join");
            String socialKey="tensura_hearthwright:humanoid_social_v1";
            h.assertTrue(!wolf.getPersistentData().getCompound(socialKey).getBoolean("bound"),"Wild tame fixture already marked bound");
            wolf.tame(leader);
            boolean bridgeTame=wolf.getPersistentData().getCompound(socialKey).getBoolean("bound");
            LOG.info("Actual native Tensura POST_TAME_EVENT callback: nativeTame={} ownerMatches={} hearthwrightBound={}",
                wolf.isTame(),leader.getUUID().equals(wolf.getOwnerUUID()),bridgeTame);
            h.assertTrue(wolf.isTame()&&leader.getUUID().equals(wolf.getOwnerUUID())&&bridgeTame,
                "Tensura native post-tame callback failed to write Hearthwright subordination");
            h.assertTrue(!NativeTensuraFollowerOrders.order(leader,wolf,Order.PROTECT),"Tamed vanilla animal escaped exact goblin allowlist");
            wolf.discard();
            fund(leader,1000000); actor.setHealth(.5f);
            var can=cls("network.c2s.RequestNamingKeyPacket").getMethod("canName",Player.class,LivingEntity.class);
            var nameApi=cls("network.c2s.RequestNamingMenuPacket");var flavor=cls("network.c2s.RequestNamingMenuPacket$NamingType");
            h.assertTrue(Boolean.TRUE.equals(can.invoke(null,leader,actor)),"Native goblin naming eligibility rejected fixture");
            Object medium=Enum.valueOf((Class)flavor,"MEDIUM");
            nameApi.getMethod("name",LivingEntity.class,ServerPlayer.class,flavor,String.class).invoke(null,actor,leader,medium,"Genuine Goblin Follower");
            Object evo=actor.getClass().getMethod("getCurrentEvolutionState").invoke(actor);
            LOG.info("Native magical naming permanent={} temporary={} summoner={} name={} evolution={} tame={} ownerUUID={}",
                ex(actor,"getPermanentOwner"),ex(actor,"getTemporaryOwner"),ex(actor,"getSummoner"),ex(actor,"getName"),evo,actor.isTame(),actor.getOwnerUUID());
            // This is about the native body; an evolved hobgoblin would become an MCA villager, which HobgoblinPeopleProbe covers.
            actor.getPersistentData().putLong("hw_people_again",Long.MAX_VALUE);
            h.assertTrue("Genuine Goblin Follower".equals(ex(actor,"getName"))&&TensuraBridge.isNamedBy(actor,leader.getUUID())
                &&leader.getUUID().equals(ex(actor,"getPermanentOwner"))&&ex(actor,"getTemporaryOwner")==null&&ex(actor,"getSummoner")==null
                &&actor.isTame()&&NativeTensuraFollowerOrders.nativeOwner(leader,actor)
                &&id.equals(actor.getUUID())&&level.getEntity(id)==actor,"Actual native naming did not preserve actor or establish permanent tame owner");
            h.assertTrue(!NativeTensuraFollowerOrders.order(stranger,actor,Order.WAIT),"Outsider exercised native owner orders");
            // Verify native temporary override cannot authorize even when the actor also has a permanent bond.
            var storage=existence(actor);var storageClass=cls("storage.ep.IExistence");
            var temporary=storageClass.getMethod("setTemporaryOwner",UUID.class);
            temporary.invoke(storage,stranger.getUUID());
            try{h.assertTrue(!NativeTensuraFollowerOrders.nativeOwner(leader,actor)&&!NativeTensuraFollowerOrders.nativeOwner(stranger,actor)
                &&!NativeTensuraFollowerOrders.order(stranger,actor,Order.PROTECT),"Temporary override escaped permanent authorizer");}
            finally{temporary.invoke(storage,(Object)null);}
            h.assertTrue(NativeTensuraFollowerOrders.order(leader,actor,Order.WAIT)&&actor.isOrderedToSit(),"Native wait not applied");
            h.assertTrue(NativeTensuraFollowerOrders.order(leader,actor,Order.FOLLOW)&&!actor.isOrderedToSit(),"Native follow not applied");
            h.assertTrue(NativeTensuraFollowerOrders.order(leader,actor,Order.PROTECT),"Native protect not applied");
            // Use the native equipment inventory and its native equipment update, not a replacement actor or fake damage.
            var inventory=(net.minecraft.world.Container)actor.getClass().getField("inventory").get(actor);
            int slot=(Integer)actor.getClass().getMethod("getSlotId",EquipmentSlot.class).invoke(actor,EquipmentSlot.MAINHAND);
            h.assertTrue(slot>=0&&slot<inventory.getContainerSize(),"Native equipment slot unavailable");
            ItemStack sword=new ItemStack(Items.IRON_SWORD);
            inventory.setItem(slot,sword);actor.getClass().getMethod("updateContainerEquipment").invoke(actor);
            h.assertTrue(actor.getMainHandItem().is(Items.IRON_SWORD),"Native goblin weapon was not equipped");
            actor.setHealth(actor.getMaxHealth());
            double epBefore=((Number)ex(actor,"getEP")).doubleValue();
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,LivingDamageEvent.Post.class,damage);
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,LivingDeathEvent.class,death);
            boolean landed=husk.doHurtTarget(leader);
            LOG.info("Actual hostile attack leader result={} positiveEvent={} leaderHP={}",landed,leaderHit[0],leader.getHealth());
            h.assertTrue(leaderHit[0],"Native hostile did not inflict positive owner damage");
            h.runAfterDelay(140,()->{
                try{
                    LOG.info("Native protect actualHit={} death={} actorAlive={} victimAlive={} target={} evolution={} nativeName={} EP before={} now={}",
                        actualHit[0],actualDeath[0],actor.isAlive(),husk.isAlive(),actor.getTarget(),actor.getClass().getMethod("getCurrentEvolutionState").invoke(actor),ex(actor,"getName"),epBefore,ex(actor,"getEP"));
                    h.assertTrue(actualHit[0]&&actualDeath[0]&&!husk.isAlive(),"Native Tensura protect did not inflict genuine physical lethal melee");
                    h.assertTrue(actor.isAlive()&&actor.getUUID().equals(id)&&level.getEntity(id)==actor
                        &&evo.equals(actor.getClass().getMethod("getCurrentEvolutionState").invoke(actor))
                        &&"Genuine Goblin Follower".equals(ex(actor,"getName"))&&NativeTensuraFollowerOrders.nativeOwner(leader,actor),"Native actor, ownership, evolution or name changed");
                    h.assertTrue(inventory.getItem(slot).is(Items.IRON_SWORD)&&inventory.getItem(slot).getCount()==1,"Native owned sword lost or duplicated");
                    h.assertTrue(((Number)ex(actor,"getEP")).doubleValue()>=epBefore,"Native EP regressed after melee");
                    h.assertTrue(NativeTensuraFollowerOrders.order(leader,actor,Order.WAIT)&&actor.isOrderedToSit()
                        &&NativeTensuraFollowerOrders.nativeOwner(leader,actor)&&!NativeTensuraFollowerOrders.order(stranger,actor,Order.FOLLOW),"Post-combat wait or native bond failed");
                    h.succeed();
                }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}finally{cleanup.run();}
            });
            scheduled=true;
        }finally{if(!scheduled)cleanup.run();}
    }
}
