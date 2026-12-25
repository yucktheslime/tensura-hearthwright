package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryCatalog;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWeb;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.web.StoryRelics;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.web.StoryWitness;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.UUID;

/** The web of quests on a real server: the file is read, chests hold the find, deeds are written down, and all of it survives a restart. */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class StoryWebProbe {
    private static final String STORY = "calamity_relic_caravan";

    private static ServerPlayer hero(GameTestHelper h) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "WebHero"));
        p.moveTo(h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1)).getCenter());
        return p;
    }

    private static String state(ServerPlayer p, String story) throws ReflectiveOperationException {
        Method m = StoryWeb.class.getDeclaredMethod("state", ServerPlayer.class, String.class);
        m.setAccessible(true);
        return m.invoke(null, p, story).toString();
    }

    private static ItemStack open(GameTestHelper h, ServerPlayer p, String table) {
        LootTable chest = h.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace(table)));
        LootParams.Builder with = new LootParams.Builder(h.getLevel()).withParameter(LootContextParams.ORIGIN, p.position()).withParameter(LootContextParams.THIS_ENTITY, p);
        for (int i = 0; i < 300; i++) for (ItemStack s : chest.getRandomItems(with.create(LootContextParamSets.CHEST))) if (StoryRelics.of(s) != null) return s;
        return ItemStack.EMPTY;
    }

    @GameTest(template = "floor", timeoutTicks = 100, batch = "story_web_relic")
    public static void aFindInAChestOpensAStory(GameTestHelper h) throws ReflectiveOperationException {
        h.assertTrue(StoryWeb.rules().links().size() == StoryCatalog.all().size() && StoryCatalog.all().size() >= 36, "The web and the stories differ: " + StoryWeb.rules().links().size() + "/" + StoryCatalog.all().size());
        ServerPlayer p = hero(h);
        h.assertTrue(state(p, STORY).equals("LOCKED"), "Open before anything was found: " + state(p, STORY));
        ItemStack find = open(h, p, "chests/simple_dungeon");
        h.assertTrue(STORY.equals(StoryRelics.of(find)), "300 dungeon chests without the seal");
        h.assertTrue(p.getInventory().add(find), "No room for it");
        StoryWitness.look(p);
        h.assertTrue(StoryWeb.did(p, "relic:" + STORY) && state(p, STORY).equals("OPEN"), "The find opened nothing");
        h.assertTrue(open(h, p, "chests/simple_dungeon").isEmpty(), "A second seal");
        h.succeed();
    }

    @GameTest(template = "floor", timeoutTicks = 100, batch = "story_web_deeds")
    public static void deedsAreSeenAndSaved(GameTestHelper h) throws ReflectiveOperationException {
        ServerPlayer p = hero(h), other = hero(h);
        h.assertTrue(state(p, "megalodon_charybdis").equals("LOCKED"), "Open from the start");
        LivingEntity guardian = EntityType.ELDER_GUARDIAN.create(h.getLevel());
        guardian.moveTo(p.position());
        h.assertTrue(h.getLevel().addFreshEntity(guardian), "No guardian");
        guardian.setHealth(1);
        guardian.hurt(h.getLevel().damageSources().playerAttack(p), 1000);
        h.assertTrue(guardian.isDeadOrDying() && StoryWeb.did(p, "killed:minecraft:elder_guardian"), "The kill was not seen");
        h.assertTrue(state(p, "megalodon_charybdis").equals("OPEN") && state(other, "megalodon_charybdis").equals("LOCKED"), "Opened for the wrong player");
        guardian.discard();

        Class<?> type = Class.forName(StoryWeb.class.getName() + "$Book");
        Method get = type.getDeclaredMethod("get", MinecraftServer.class), save = type.getDeclaredMethod("save", CompoundTag.class, HolderLookup.Provider.class), load = type.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        for (Method m : new Method[] {get, save, load}) m.setAccessible(true);
        CompoundTag once = (CompoundTag) save.invoke(get.invoke(null, h.getLevel().getServer()), new CompoundTag(), h.getLevel().registryAccess());
        h.assertTrue(once.getCompound("players").getCompound(p.getUUID().toString()).getCompound("deeds").getInt("killed:minecraft:elder_guardian") == 1, "Not in the save file");
        h.assertTrue(save.invoke(load.invoke(null, once, h.getLevel().registryAccess()), new CompoundTag(), h.getLevel().registryAccess()).equals(once), "Changed by a restart");
        h.succeed();
    }
}
