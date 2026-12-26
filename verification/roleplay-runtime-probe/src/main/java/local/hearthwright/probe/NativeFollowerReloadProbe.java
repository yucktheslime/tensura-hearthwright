package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.follower.NativeFollowerOrders;
import dev.yucktheslime.tensurahearthwright.modules.follower.NativeFollowerOrders.Order;
import dev.yucktheslime.tensurahearthwright.modules.follower.NativeTensuraFollowerOrders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;
import java.util.Map;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class NativeFollowerReloadProbe {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("NativeFollowerReloadProbe");
    private static final class OwnerFixture {
        final ServerLevel level;final UUID id=UUID.randomUUID();final Map<UUID,ServerPlayer> lookup;final BlockPos pos;FakePlayer player;
        @SuppressWarnings("unchecked") OwnerFixture(GameTestHelper h)throws ReflectiveOperationException{
            level=h.getLevel();pos=h.absolutePos(new BlockPos(4,1,5));
            var f=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");f.setAccessible(true);
            lookup=(Map<UUID,ServerPlayer>)f.get(level.getServer().getPlayerList());
        }
        FakePlayer join(GameTestHelper h){
            h.assertTrue(player==null,"fixture owner already joined");
            player=new FakePlayer(level,new GameProfile(id,"ReloadOwner"));
            player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);player.setGameMode(GameType.SURVIVAL);
            h.assertTrue(lookup.putIfAbsent(id,player)==null,"owner fixture UUID collision");
            level.addNewPlayer(player);
            h.assertTrue(level.getPlayerByUUID(id)==player&&!level.getServer().getPlayerList().getPlayers().contains(player),
                "packetless actual level owner fixture unavailable");
            return player;
        }
        void leave(){
            if(player==null)return;
            var old=player;player=null;lookup.remove(id,old);
            if(level.getPlayerByUUID(id)==old)level.removePlayerImmediately(old,Entity.RemovalReason.DISCARDED);
        }
    }
    static void position(GameTestHelper h,Entity actor){var pos=h.absolutePos(new BlockPos(4,1,4));actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);}
    static void move(AgeableMob actor,Player owner,String key)throws ReflectiveOperationException{
        var brain=actor.getClass().getMethod("getVillagerBrain").invoke(actor);var state=Class.forName("net.conczin.mca.entity.ai.MoveState");
        Object order=java.util.Arrays.stream(state.getEnumConstants()).filter(x->key.equals(x.toString())).findFirst().orElseThrow();
        brain.getClass().getMethod("setMoveState",state,Player.class).invoke(brain,order,owner);
    }
    static String move(AgeableMob actor)throws ReflectiveOperationException{
        var brain=actor.getClass().getMethod("getVillagerBrain").invoke(actor);return String.valueOf(brain.getClass().getMethod("getMoveState").invoke(brain));
    }
    static CompoundTag unload(Entity actor){CompoundTag tag=actor.saveWithoutId(new CompoundTag());actor.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);return tag;}
    static <E extends Entity> E reload(GameTestHelper h,EntityType<?> type,CompoundTag tag,Class<E> shape){
        E copy=shape.cast(type.create(h.getLevel()));h.assertTrue(copy!=null,"Native entity factory unavailable");
        copy.load(tag);h.assertTrue(h.getLevel().addFreshEntity(copy),"Native deserialized actor could not join");return copy;
    }
    @GameTest(template="floor",timeoutTicks=160,batch="mca_follower_reload")
    public static void actualMcaFollowerReload(GameTestHelper h)throws ReflectiveOperationException{
        var fixture=new OwnerFixture(h);var leader=fixture.join(h);var level=h.getLevel();
        var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager"));
        AgeableMob first=(AgeableMob)type.create(level);var actors=new java.util.ArrayList<Entity>();actors.add(first);
        FakePlayer stranger=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"ReloadStranger"));position(h,stranger);
        try{
            position(h,first);first.finalizeSpawn(level,level.getCurrentDifficultyAt(first.blockPosition()),MobSpawnType.COMMAND,null);
            first.setAge(0);h.assertTrue(level.addFreshEntity(first),"Actual native MCA join failed");
            first.getClass().getMethod("setProfession",VillagerProfession.class).invoke(first,VillagerProfession.NONE);
            first.setCustomName(Component.literal("Persistent Native MCA"));
            var inventory=(Container)first.getClass().getMethod("getInventory").invoke(first);
            ItemStack sword=new ItemStack(Items.IRON_SWORD);sword.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal("Persistent native sword"));
            int slot=-1;for(int i=0;i<inventory.getContainerSize();i++)if(inventory.getItem(i).isEmpty()){slot=i;break;}
            h.assertTrue(slot>=0,"Native inventory has no empty slot");inventory.setItem(slot,sword);
            UUID id=first.getUUID();String name=first.getName().getString();Object clothes=first.getClass().getMethod("getClothes").invoke(first);
            move(first,leader,"FOLLOW");h.assertTrue(NativeFollowerOrders.order(leader,first,Order.PROTECT),"Native protect before save failed");
            CompoundTag saved=unload(first);fixture.leave();var rejoined=fixture.join(h);h.assertTrue(rejoined!=leader&&leader.getUUID().equals(rejoined.getUUID()),"Owner fixture did not rejoin with same UUID");
            AgeableMob copy=reload(h,type,saved,AgeableMob.class);actors.add(copy);
            LOG.info("Native MCA reload: uuid={} savedMove={} loadedMove={} following={} protecting={} strangerAllowed={}",
                copy.getUUID(),saved.get("MoveState"),move(copy),McaBridge.getFollowingPlayerUuid(copy),NativeFollowerOrders.isProtecting(copy,rejoined),NativeFollowerOrders.nativeFollower(copy,stranger));
            h.assertTrue(id.equals(copy.getUUID())&&copy.getName().getString().equals(name)&&clothes.equals(copy.getClass().getMethod("getClothes").invoke(copy)),"Native MCA identity or outfit changed after reload");
            var inv=(Container)copy.getClass().getMethod("getInventory").invoke(copy);
            h.assertTrue(ItemStack.isSameItemSameComponents(sword,inv.getItem(slot))&&inv.getItem(slot).getCount()==1,"Native MCA owned sword changed after reload");
            h.assertTrue(!NativeFollowerOrders.order(stranger,copy,Order.PROTECT),"Stranger stole native follow after reload");
            h.assertTrue(NativeFollowerOrders.nativeFollower(copy,rejoined)&&NativeFollowerOrders.isProtecting(copy,rejoined),"MCA follow/protect authority did not survive true save/load");
            @SuppressWarnings("unchecked") var nativeMemory=(net.minecraft.world.entity.ai.memory.MemoryModuleType<Player>)
                Class.forName("net.conczin.mca.entity.ai.MemoryModuleTypeMCA").getField("PLAYER_FOLLOWING").get(null);
            h.assertTrue(copy.getBrain().getMemory(nativeMemory).orElse(null)==rejoined,"Reload did not resolve the actual new owner Player object");
            // Native UI takeover then native original re-follow must never resurrect old Hearthwright protect.
            move(copy,stranger,"FOLLOW");
            h.assertTrue(NativeFollowerOrders.nativeFollower(copy,stranger)&&!NativeFollowerOrders.isProtecting(copy,stranger),"Native owner change kept an unrelated protect order");
            move(copy,rejoined,"FOLLOW");
            h.assertTrue(!NativeFollowerOrders.isProtecting(copy,rejoined),"Old protect order resurrected after native owner changed");
            h.assertTrue(!copy.saveWithoutId(new CompoundTag()).contains("HearthwrightNativeFollowerResume"),"Old explicit binding serialized after native owner change");
            h.assertTrue(NativeFollowerOrders.order(rejoined,copy,Order.FOLLOW),"Explicit follow before offline save failed");
            CompoundTag offline=unload(copy);fixture.leave();AgeableMob offlineCopy=reload(h,type,offline,AgeableMob.class);actors.add(offlineCopy);
            h.assertTrue(!NativeFollowerOrders.order(stranger,offlineCopy,Order.PROTECT)&&McaBridge.getFollowingPlayerUuid(offlineCopy).isEmpty(),"Absent owner resume granted native authority");
            var returned=fixture.join(h);
            h.assertTrue(!NativeFollowerOrders.nativeFollower(offlineCopy,returned)&&!NativeFollowerOrders.order(returned,offlineCopy,Order.PROTECT),
                "Failed offline rebind resurrected stale ownership when owner later appeared");
            move(offlineCopy,returned,"FOLLOW");
            h.assertTrue(NativeFollowerOrders.order(returned,offlineCopy,Order.PROTECT),"Native owner could not manually renew after offline rejection");
            // Native WAIT, without calling Hearthwright, must likewise revoke the explicit binding.
            move(offlineCopy,returned,"STAY");
            h.assertTrue(!offlineCopy.saveWithoutId(new CompoundTag()).contains("HearthwrightNativeFollowerResume"),"Native WAIT retained a serialized explicit binding");
            move(offlineCopy,returned,"FOLLOW");
            h.assertTrue(!NativeFollowerOrders.isProtecting(offlineCopy,returned)&&NativeFollowerOrders.order(returned,offlineCopy,Order.FOLLOW),"Native WAIT retained prior protect");
            h.assertTrue(NativeFollowerOrders.order(returned,offlineCopy,Order.WAIT),"Native MCA wait after reload failed");
            CompoundTag wait=unload(offlineCopy);AgeableMob waiting=reload(h,type,wait,AgeableMob.class);actors.add(waiting);
            h.assertTrue("STAY".equals(move(waiting))&&McaBridge.getFollowingPlayerUuid(waiting).isEmpty()
                &&!NativeFollowerOrders.nativeFollower(waiting,returned)&&!NativeFollowerOrders.order(returned,waiting,Order.PROTECT)&&!NativeFollowerOrders.order(stranger,waiting,Order.PROTECT),
                "Native wait unexpectedly resurrected follow or allowed unauthorized orders");
            h.succeed();
        }finally{for(Entity e:actors)e.discard();fixture.leave();stranger.discard();}
    }
    @GameTest(template="floor",timeoutTicks=160,batch="tensura_follower_reload")
    @SuppressWarnings({"unchecked","rawtypes"})
    public static void actualNamedTensuraFollowerReload(GameTestHelper h)throws ReflectiveOperationException{
        if(!ModList.get().isLoaded("tensura")){LOG.info("Native Tensura reload optional absence");h.succeed();return;}
        var fixture=new OwnerFixture(h);var leader=fixture.join(h);var level=h.getLevel();
        var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("tensura:goblin"));
        TamableAnimal first=(TamableAnimal)type.create(level);var actors=new java.util.ArrayList<Entity>();actors.add(first);
        FakePlayer stranger=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"GoblinReloadStranger"));position(h,stranger);
        try{
            position(h,first);first.finalizeSpawn(level,level.getCurrentDifficultyAt(first.blockPosition()),MobSpawnType.COMMAND,null);
            first.setAge(0);h.assertTrue(level.addFreshEntity(first),"Native goblin join failed");
            UUID id=first.getUUID();NativeTensuraFollowerProbe.fund(leader,1000000);first.setHealth(.5f);
            var can=NativeTensuraFollowerProbe.cls("network.c2s.RequestNamingKeyPacket").getMethod("canName",Player.class,LivingEntity.class);
            var api=NativeTensuraFollowerProbe.cls("network.c2s.RequestNamingMenuPacket");var flavor=NativeTensuraFollowerProbe.cls("network.c2s.RequestNamingMenuPacket$NamingType");
            h.assertTrue(Boolean.TRUE.equals(can.invoke(null,leader,first)),"Native naming rejected");
            api.getMethod("name",LivingEntity.class,ServerPlayer.class,flavor,String.class).invoke(null,first,leader,Enum.valueOf((Class)flavor,"MEDIUM"),"Persistent Native Goblin");
            h.assertTrue(NativeTensuraFollowerOrders.nativeOwner(leader,first)&&NativeTensuraFollowerOrders.order(leader,first,Order.PROTECT),"Native named protect before save failed");
            Object evo=first.getClass().getMethod("getCurrentEvolutionState").invoke(first);double ep=((Number)NativeTensuraFollowerProbe.ex(first,"getEP")).doubleValue();
            String name=(String)NativeTensuraFollowerProbe.ex(first,"getName");
            var inventory=(Container)first.getClass().getField("inventory").get(first);int slot=(Integer)first.getClass().getMethod("getSlotId",EquipmentSlot.class).invoke(first,EquipmentSlot.MAINHAND);
            ItemStack sword=new ItemStack(Items.IRON_SWORD);inventory.setItem(slot,sword);first.getClass().getMethod("updateContainerEquipment").invoke(first);
            CompoundTag saved=unload(first);fixture.leave();var rejoined=fixture.join(h);h.assertTrue(rejoined!=leader&&leader.getUUID().equals(rejoined.getUUID()),"Owner fixture did not rejoin with same UUID");
            TamableAnimal copy=reload(h,type,saved,TamableAnimal.class);actors.add(copy);
            LOG.info("Native Goblin reload uuid={} nativeName={} owner={} evolution={} EP={} behavior={} sit={}",copy.getUUID(),NativeTensuraFollowerProbe.ex(copy,"getName"),copy.getOwnerUUID(),copy.getClass().getMethod("getCurrentEvolutionState").invoke(copy),NativeTensuraFollowerProbe.ex(copy,"getEP"),copy.getClass().getMethod("getBehaviour").invoke(copy),copy.isOrderedToSit());
            h.assertTrue(id.equals(copy.getUUID())&&name.equals(NativeTensuraFollowerProbe.ex(copy,"getName"))&&evo.equals(copy.getClass().getMethod("getCurrentEvolutionState").invoke(copy))
                &&Math.abs(ep-((Number)NativeTensuraFollowerProbe.ex(copy,"getEP")).doubleValue())<.001&&NativeTensuraFollowerOrders.nativeOwner(rejoined,copy),"Native named owner, evolution, EP or UUID did not persist");
            var inv=(Container)copy.getClass().getField("inventory").get(copy);h.assertTrue(ItemStack.isSameItemSameComponents(sword,inv.getItem(slot))&&inv.getItem(slot).getCount()==1,"Native owned goblin gear changed after reload");
            h.assertTrue(Integer.valueOf(3).equals(copy.getClass().getMethod("getBehaviour").invoke(copy))&&!copy.isOrderedToSit(),"Native protect order did not persist");
            h.assertTrue(!NativeTensuraFollowerOrders.order(stranger,copy,Order.WAIT),"Stranger stole named goblin authority");
            h.assertTrue(NativeTensuraFollowerOrders.order(rejoined,copy,Order.WAIT),"Native wait after reload failed");
            CompoundTag wait=unload(copy);fixture.leave();TamableAnimal waiting=reload(h,type,wait,TamableAnimal.class);actors.add(waiting);
            h.assertTrue(waiting.isOrderedToSit()&&Integer.valueOf(1).equals(waiting.getClass().getMethod("getBehaviour").invoke(waiting))
                &&!NativeTensuraFollowerOrders.order(stranger,waiting,Order.PROTECT),"Native waiting order or offline safety failed");
            var again=fixture.join(h);
            h.assertTrue(NativeTensuraFollowerOrders.nativeOwner(again,waiting)&&NativeTensuraFollowerOrders.order(again,waiting,Order.FOLLOW)
                &&!waiting.isOrderedToSit()&&id.equals(waiting.getUUID()),"Same rejoined native owner could not resume wait safely");
            h.succeed();
        }finally{for(Entity e:actors)e.discard();fixture.leave();stranger.discard();}
    }
}
