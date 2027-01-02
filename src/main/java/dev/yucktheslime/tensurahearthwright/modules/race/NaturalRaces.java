package dev.yucktheslime.tensurahearthwright.modules.race;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Villages of goblins, orcs, slimes, dwarves, elves and others appear by themselves, without spawn eggs. Only villagers that are new in the
 * world are touched, once. Everyone a player already knows stays who they are, and children take after their parents as before.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class NaturalRaces {
    private static final String TAG = "tensura_hearthwright_natural_race";
    /** MCA finishes a new villager, its family and its job in the first moments. */
    private static final int WAIT = 40;

    private record Waiting(LivingEntity who, long due) {}

    private static final List<Waiting> NEW = new ArrayList<>();

    private NaturalRaces() {}

    private static void mark(LivingEntity e, boolean done) {
        CompoundTag t = e.getPersistentData().getCompound(TAG);
        t.putBoolean("done", done);
        e.getPersistentData().put(TAG, t);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof LivingEntity e) || !McaBridge.isMcaVillager(e)) return;
        if (e instanceof net.conczin.mca.entity.VillagerEntityMCA v && dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels.isAuthoredSkin(v.getSkin())) { mark(e, true); return; }
        boolean seen = e.getPersistentData().contains(TAG);
        if (seen && e.getPersistentData().getCompound(TAG).getBoolean("done")) return;
        if (!seen && event.loadedFromDisk()) { mark(e, true); return; } // was here before this was added
        mark(e, false); // so it is picked up again if the world closes right now
        NEW.add(new Waiting(e, level.getServer().overworld().getGameTime() + WAIT));
    }

    /** A villager someone made with an egg on purpose is what they asked for. */
    @SubscribeEvent
    public static void onEgg(FinalizeSpawnEvent event) {
        if (event.getSpawnType() == MobSpawnType.SPAWN_EGG && McaBridge.isMcaVillager(event.getEntity())) mark(event.getEntity(), true);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (NEW.isEmpty()) return;
        long now = event.getServer().overworld().getGameTime();
        List<Waiting> due = NEW.stream().filter(w -> w.due() <= now).toList();
        if (due.isEmpty()) return;
        NEW.removeAll(due);
        NEW.removeIf(w -> w.who().isRemoved());
        for (Waiting w : due) if (w.who().isAlive() && w.who().level() instanceof ServerLevel level) settle(level, w.who());
    }

    private static void settle(ServerLevel level, LivingEntity e) {
        if (e.getPersistentData().getCompound(TAG).getBoolean("done")) return;
        mark(e, true);
        if (e instanceof net.conczin.mca.entity.VillagerEntityMCA v && dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels.isAuthoredSkin(v.getSkin())) return;
        if (!SuperPatchConfig.NATURAL_VILLAGER_RACES.get() || !VillagerRaceChange.current(e).isEmpty()) return; // raced already: an egg, a birth, a comeback
        if (!McaBridge.getParentUuids(e).isEmpty() || MineColoniesBridge.isColonyCitizen(e)) return;
        String biome = level.getBiome(e.blockPosition()).unwrapKey().map(k -> k.location().getPath()).orElse("");
        String village = villageOf(level, e, biome);
        CompoundTag t = e.getPersistentData().getCompound(TAG);
        t.putString("village", village);
        e.getPersistentData().put(TAG, t);
        String race = NaturalRaceRules.villager(village, biome, e.getRandom().nextDouble(), e.getRandom().nextDouble());
        if (!race.isEmpty()) VillagerRaceChange.apply(e, race);
    }

    /** The same as the nearest neighbour's, so a village keeps one character. A place nobody has settled yet gets its own. */
    private static String villageOf(ServerLevel level, LivingEntity e, String biome) {
        LivingEntity neighbour = level.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(96, 48, 96),
                o -> o != e && McaBridge.isMcaVillager(o) && o.getPersistentData().getCompound(TAG).contains("village"))
            .stream().min(Comparator.comparingDouble(e::distanceToSqr)).orElse(null);
        if (neighbour != null) return neighbour.getPersistentData().getCompound(TAG).getString("village");
        // from the world seed and the place, so the same world always has the same villages
        long place = level.getSeed() ^ ((long) (e.blockPosition().getX() >> 8) * 341873128712L) ^ ((long) (e.blockPosition().getZ() >> 8) * 132897987541L);
        RandomSource dice = RandomSource.create(place);
        return NaturalRaceRules.village(biome, SuperPatchConfig.HUMAN_VILLAGE_SHARE.get(), dice.nextDouble(), dice.nextDouble());
    }
}
