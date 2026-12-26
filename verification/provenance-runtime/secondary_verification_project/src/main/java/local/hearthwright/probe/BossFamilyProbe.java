package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.modules.family.BossFamily;
import dev.yucktheslime.tensurahearthwright.modules.luminous.Faith;
import dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.Answer;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.item.BabyItem;
import net.conczin.mca.registry.DataComponentsMCA;
import net.conczin.mca.server.world.data.FamilyTree;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class BossFamilyProbe {
    static Mob actor(GameTestHelper h,String id) {
        var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(id));
        Mob mob=(Mob)type.create(h.getLevel());
        var at=h.absoluteVec(new net.minecraft.world.phys.Vec3(2,2,2));
        mob.moveTo(at.x,at.y,at.z,0,0);mob.setNoAi(true);mob.setPersistenceRequired();
        h.assertTrue(h.getLevel().addFreshEntity(mob),"Actor failed to spawn "+id);
        return mob;
    }
    static FakePlayer near(GameTestHelper h,Mob e,String name) {
        FakePlayer p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),name));
        p.setPos(e.getX()+1,e.getY(),e.getZ());return p;
    }
    static void trust(Entity e,FakePlayer p,int hearts) {
        CompoundTag record=new CompoundTag(),value=new CompoundTag();
        value.putInt("hearts",hearts);record.put(p.getUUID().toString(),value);
        e.getPersistentData().put("hw_boss_family_courtship",record);
    }
    static void ring(FakePlayer p) {
        p.getInventory().setItem(0,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mca:wedding_ring"))));
    }
    static List<Answer> rows(FakePlayer p,Entity e) {
        List<Answer> rows=new ArrayList<>();BossFamily.add(rows,p,e);return rows;
    }
    @GameTest(template="flight_floor",timeoutTicks=120,batch="boss_family")
    public static void nativeFamilyPaths(GameTestHelper h) {
        // Old shared branch intentionally does not load the optional boss mods.
        boolean both=BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse("tensura_neb:luminous_valentine"))
          && BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse("foxboss:milim"));
        if(!both){
            h.assertTrue(!Boolean.getBoolean("hearthwright.bossFamilyRequired"),"Pinned optional boss fixtures missing");
            h.succeed();return;
        }
        Mob luminous=actor(h,"tensura_neb:luminous_valentine"),milim=actor(h,"foxboss:milim");
        FakePlayer p=near(h,luminous,"LuminousFamily"),q=near(h,milim,"AdoptionFamily");
        Faith.set(p,100);LuminousTalk.follow(p,luminous);
        CompoundTag yield=new CompoundTag();yield.putUUID("winner",q.getUUID());yield.putUUID("owner",q.getUUID());
        milim.getPersistentData().put("hearthwright_yielded",yield);
        ring(p);ring(q);
        h.assertTrue(rows(q,luminous).isEmpty(),"Other player can access family choices");
        trust(luminous,p,40);BossFamily.answer(p,luminous,"family:marry");
        var tree=FamilyTree.get(h.getLevel());
        h.assertTrue(!tree.getOrCreate(p).getRelationshipState().isMarried(),"Early wedding bypassed");
        trust(luminous,p,100);trust(milim,q,100);
        BossFamily.answer(p,luminous,"family:marry");BossFamily.answer(q,milim,"family:marry");
        var ln=tree.getOrEmpty(luminous.getUUID()).orElseThrow();var mn=tree.getOrEmpty(milim.getUUID()).orElseThrow();
        h.assertTrue(ln.partner().equals(p.getUUID())&&mn.partner().equals(q.getUUID())
            &&tree.getOrCreate(p).partner().equals(luminous.getUUID())&&tree.getOrCreate(q).partner().equals(milim.getUUID()),"Native reciprocal family records missing");
        h.assertTrue(rows(p,luminous).stream().anyMatch(a->a.id().equals("family:procreate")),"Luminous procreation row missing");
        h.assertTrue(rows(q,milim).stream().noneMatch(a->a.id().equals("family:procreate")),"Adoption-only actor exposed unsupported action");
        BossFamily.answer(q,milim,"family:procreate");
        h.assertTrue(q.getInventory().items.stream().noneMatch(s->s.getItem() instanceof BabyItem),"Unsupported action created an item");
        VillagerEntityMCA orphan=(VillagerEntityMCA)actor(h,"mca:male_villager");
        orphan.setAge(-24000);var child=tree.getOrCreate(orphan);child.clearParents();
        BossFamily.answer(q,milim,"family:adopt:"+orphan.getUUID());
        h.assertTrue(child.isParent(q.getUUID())&&child.isParent(milim.getUUID()),"Native adoption parent links missing");
        h.assertTrue(orphan.isAlive()&&child.id().equals(orphan.getUUID()),"Adoption replaced the child");
        BossFamily.answer(p,luminous,"family:adopt:"+orphan.getUUID());
        h.assertTrue(child.isParent(q.getUUID())&&child.isParent(milim.getUUID()),"Existing parents overwritten");
        // Native birth on Luminous, with an ordinary fake player and no configured race.
        BossFamily.answer(p,luminous,"family:procreate");
        ItemStack baby=p.getInventory().items.stream().filter(s->s.getItem() instanceof BabyItem).findFirst().orElse(ItemStack.EMPTY);
        h.assertTrue(!baby.isEmpty(),"Luminous native baby was not generated");
        var parents=baby.get(DataComponentsMCA.BABY_PARENTS);
        h.assertTrue(parents!=null&&parents.mother().equals(luminous.getUUID())&&parents.father().equals(p.getUUID()),"Native baby parent IDs incorrect");
        BossFamily.answer(p,luminous,"family:procreate");
        h.assertTrue(p.getInventory().items.stream().filter(s->s.getItem() instanceof BabyItem).count()==1,"Repeated creation bypassed cooldown");
        orphan.discard();luminous.discard();milim.discard();h.succeed();
    }
}
