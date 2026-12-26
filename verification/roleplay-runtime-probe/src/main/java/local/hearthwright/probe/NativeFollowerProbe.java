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
}
