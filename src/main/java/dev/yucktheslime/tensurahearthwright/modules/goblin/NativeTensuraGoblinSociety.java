package dev.yucktheslime.tensurahearthwright.modules.goblin;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryDirector;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.UUID;

/**
 * v0.6.3 native Tensura goblin society.
 * - Never spawns Hearthwright custom goblin camps or custom goblin entities by default.
 * - Uses Tensura: Reincarnated's own tensura:goblin entities and Tensura goblin villages.
 * - Raids: rare by default, scaled by lore disturbances; only male goblins/hobgoblins raid.
 * - Goblin King: dynamically the strongest native Tensura goblin/hobgoblin (EP, else max HP / hobgoblin tier),
 *   marked with the Goblin King Sovereignty effect; rally at <=50% HP; drops Royal Goblin Blood.
 * - Captives are adult female MCA villagers; kidnapping -> escape -> Missing Person Poster -> Rescue Order.
 */
public final class NativeTensuraGoblinSociety {
    private static int tickCounter = 0;
    private static long lastScheduledRaidTick = -1L;
    public static int customCampsSpawnedBySociety = 0; // diagnostic: stays 0 while custom camps are disabled
    public static int nativeRaidsSpawned = 0;

    private NativeTensuraGoblinSociety() {}

    // ---------------- config helpers ----------------
    private static boolean cfgBool(net.neoforged.neoforge.common.ModConfigSpec.BooleanValue v, boolean def) {
        try { return v.get(); } catch (Throwable t) { return def; }
    }
    private static double cfgDouble(net.neoforged.neoforge.common.ModConfigSpec.DoubleValue v, double def) {
        try { return v.get(); } catch (Throwable t) { return def; }
    }
    private static int cfgInt(net.neoforged.neoforge.common.ModConfigSpec.IntValue v, int def) {
        try { return v.get(); } catch (Throwable t) { return def; }
    }

    public static boolean societyEnabled() {
        return cfgBool(SuperPatchConfig.GOBLIN_SOCIETY_ENABLED, true);
    }

    public static boolean nativeEnabled() {
        return societyEnabled() && cfgBool(SuperPatchConfig.GOBLIN_NATIVE_TENSURA_SOCIETY, true)
                && TensuraGoblinAccess.isTensuraAvailable();
    }

    public static boolean customCampsAllowed() {
        return GoblinSocietyRules063.customCampsAllowed(
                societyEnabled(),
                cfgBool(SuperPatchConfig.GOBLIN_CAMPS_ENABLED, false),
                cfgBool(SuperPatchConfig.GOBLIN_SPAWN_CUSTOM_CAMPS, false));
    }

    public static boolean maleOnlyRaids() {
        return cfgBool(SuperPatchConfig.GOBLIN_RAID_MALE_ONLY, true);
    }

    // ---------------- Tensura goblin village detection ----------------
    public static boolean isInTensuraGoblinVillage(ServerLevel level, BlockPos pos) {
        return TensuraGoblinVillageLookup.containing(level, pos) != null;
    }

    /** Finds the nearest loaded, real Tensura goblin village; no arbitrary mob-cluster fallback. */
    public static BlockPos findNearbyTensuraGoblinVillage(ServerLevel level, BlockPos around, int radius) {
        if (!TensuraGoblinAccess.isTensuraAvailable()) return null;
        return TensuraGoblinVillageLookup.nearby(level, around, radius).stream()
                .findFirst().map(TensuraGoblinVillageLookup.Village::center).orElse(null);
    }

    // ---------------- dynamic Goblin King ----------------
    public static double strength(LivingEntity g) {
        OptionalDouble ep = TensuraGoblinAccess.ep(g);
        return GoblinSocietyRules063.kingStrength(ep.isPresent(), ep.orElse(0.0), g.getMaxHealth(), TensuraGoblinAccess.isHobgoblin(g));
    }

    public static void designateKing(ServerLevel level, List<Mob> group) {
        List<Mob> candidates = new ArrayList<>();
        for (Mob g : group) {
            if (g.isAlive() && TensuraGoblinAccess.isTensuraGoblin(g) && !g.isBaby()) candidates.add(g);
        }
        if (candidates.isEmpty()) return;
        Mob incumbent = null;
        for (Mob g : candidates) if (TensuraGoblinAccess.isKing(g)) { incumbent = g; break; }
        // A crowned (scepter) king keeps sovereignty.
        for (Mob g : candidates) if (TensuraGoblinAccess.isCrowned(g)) { incumbent = g; break; }
        Mob best = incumbent;
        for (Mob g : candidates) {
            if (best == null) { best = g; continue; }
            if (TensuraGoblinAccess.isCrowned(best)) continue;
            if (GoblinSocietyRules063.challengerBeatsKing(strength(g), strength(best), g == best)) best = g;
        }
        for (Mob g : candidates) {
            if (g == best) {
                makeKing(level, g, TensuraGoblinAccess.isCrowned(g));
            } else if (TensuraGoblinAccess.isKing(g) && !TensuraGoblinAccess.isCrowned(g)) {
                g.getPersistentData().remove(TensuraGoblinAccess.TAG_KING);
                g.removeEffect(GoblinKingEffects.sovereignty());
                if (g.hasCustomName() && "Goblin King".equals(g.getCustomName().getString())) {
                    g.setCustomName(null);
                    g.setCustomNameVisible(false);
                }
            }
        }
    }

    /** The king is dead: the strongest of his own people takes over at once. A raid follows its own, a village its own. */
    private static void passCrown(ServerLevel sl, Mob dead) {
        dead.getPersistentData().remove(TensuraGoblinAccess.TAG_KING);
        boolean raid = TensuraGoblinAccess.isRaidMember(dead);
        var village = raid ? null : TensuraGoblinVillageLookup.containing(sl, dead.blockPosition());
        List<Mob> heirs = village != null ? new ArrayList<>(villageResidents(sl, village))
                : sl.getEntitiesOfClass(Mob.class, dead.getBoundingBox().inflate(64.0), g -> g.isAlive() && TensuraGoblinAccess.isTensuraGoblin(g)
                        && !TensuraGoblinAccess.isAllied(g) && TensuraGoblinAccess.isRaidMember(g) == raid);
        heirs.removeIf(g -> g == dead || g.isBaby() || maleOnlyRaids() && raid && !TensuraGoblinAccess.isMaleGoblin(g));
        if (heirs.isEmpty()) return;
        designateKing(sl, heirs);
        for (Mob g : heirs) {
            if (!TensuraGoblinAccess.isKing(g)) continue;
            // Succession still happens exactly as before; keep this world-state notice server-only.
            dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.info(
                    "[Goblin Society] The Goblin King has fallen. The strongest goblin takes the crown! dimension={} pos={} fallen={} successor={} raid={}",
                    sl.dimension().location(), dead.blockPosition(), dead.getUUID(), g.getUUID(), raid);
            return;
        }
    }

    public static void makeKing(ServerLevel level, Mob g, boolean crowned) {
        CompoundTag pd = g.getPersistentData();
        pd.putBoolean(TensuraGoblinAccess.TAG_KING, true);
        if (crowned) pd.putBoolean(TensuraGoblinAccess.TAG_CROWNED, true);
        if (!g.hasEffect(GoblinKingEffects.sovereignty())) {
            g.addEffect(new MobEffectInstance(GoblinKingEffects.sovereignty(), MobEffectInstance.INFINITE_DURATION, 0, false, true, true));
        }
        if (!g.hasCustomName()) {
            g.setCustomName(Component.literal("Goblin King"));
            g.setCustomNameVisible(true);
        }
    }

    // ---------------- raids ----------------
    public record NativeRaidResult(List<Mob> leaders, List<Mob> commons, List<Mob> hobgoblins, Mob king) {
        public int total() { return leaders.size() + commons.size() + hobgoblins.size(); }
        public List<Mob> all() {
            List<Mob> a = new ArrayList<>(leaders);
            a.addAll(commons);
            a.addAll(hobgoblins);
            return a;
        }
    }

    /** Spawns a 9-goblin raid of native male Tensura goblins (3 leaders, 3 common, 3 hobgoblins). */
    public static NativeRaidResult spawnNativeRaid(ServerLevel level, BlockPos center) {
        List<Mob> leaders = new ArrayList<>();
        List<Mob> commons = new ArrayList<>();
        List<Mob> hobs = new ArrayList<>();
        if (!TensuraGoblinAccess.isTensuraAvailable()) return new NativeRaidResult(leaders, commons, hobs, null);
        for (int squad = 0; squad < 3; squad++) {
            double angle = squad * (Math.PI * 2.0 / 3.0);
            double bx = center.getX() + 0.5 + Math.cos(angle) * 3.5;
            double bz = center.getZ() + 0.5 + Math.sin(angle) * 3.5;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(bx), (int) Math.floor(bz));
            Mob leader = TensuraGoblinAccess.spawnGoblin(level, bx, y, bz, TensuraGoblinAccess.GENDER_MALE, false);
            Mob common = TensuraGoblinAccess.spawnGoblin(level, bx + 1.2, y, bz + 0.6, TensuraGoblinAccess.GENDER_MALE, false);
            Mob hob = TensuraGoblinAccess.spawnGoblin(level, bx - 1.2, y, bz - 0.6, TensuraGoblinAccess.GENDER_MALE, true);
            for (Mob m : new Mob[]{leader, common, hob}) {
                if (m == null) continue;
                // Strict male-only: if Tensura randomized gender and it is not male, force male for raiders.
                if (maleOnlyRaids() && !TensuraGoblinAccess.isMaleGoblin(m)) {
                    TensuraGoblinAccess.setGender(m, TensuraGoblinAccess.GENDER_MALE);
                }
                m.getPersistentData().putBoolean(TensuraGoblinAccess.TAG_RAID, true);
            }
            if (leader != null) {
                TensuraGoblinAccess.setRole(leader, TensuraGoblinAccess.ROLE_LEADER);
                leaders.add(leader);
            }
            if (common != null) {
                TensuraGoblinAccess.setRole(common, TensuraGoblinAccess.ROLE_COMMON);
                if (leader != null) common.getPersistentData().putUUID(TensuraGoblinAccess.TAG_LEADER, leader.getUUID());
                commons.add(common);
            }
            if (hob != null) {
                TensuraGoblinAccess.setRole(hob, TensuraGoblinAccess.ROLE_HOBGOBLIN);
                if (leader != null) hob.getPersistentData().putUUID(TensuraGoblinAccess.TAG_LEADER, leader.getUUID());
                hobs.add(hob);
            }
        }
        NativeRaidResult r = new NativeRaidResult(leaders, commons, hobs, null);
        designateKing(level, r.all());
        Mob king = null;
        for (Mob m : r.all()) if (TensuraGoblinAccess.isKing(m)) king = m;
        nativeRaidsSpawned++;
        lastNativeRaidResult = new NativeRaidResult(leaders, commons, hobs, king);
        return lastNativeRaidResult;
    }

    /** Do not bias authored events for a raid that failed to add any real native actors. */
    static boolean recordRaidEvidence(ServerLevel level, NativeRaidResult result) {
        if (result == null || result.total() <= 0) return false;
        StoryDirector.happened(level, StoryDirector.GOBLIN_RAID);
        return true;
    }

    private static volatile NativeRaidResult lastNativeRaidResult;

    /** Result of the most recent native raid spawn (used by the raid command to avoid spawning twice). */
    public static NativeRaidResult lastNativeRaid() {
        return lastNativeRaidResult;
    }

    public static boolean loreDisturbanceNear(ServerLevel level, BlockPos pos, double radius) {
        AABB box = new AABB(pos).inflate(radius);
        if (!level.getEntitiesOfClass(TrueDragonEntity.class, box, d -> d.isAlive()
                && (d.getTarget() != null || "chaos".equalsIgnoreCase(speciesOf(d)))).isEmpty()) {
            return true;
        }
        if (!level.getEntitiesOfClass(SecondaryDragonEntity.class, box, d -> d.isAlive() && d.getTarget() != null).isEmpty()) {
            return true;
        }
        // Boss / disaster-class threats: hostile mobs with very high max HP (e.g., Tensura disaster-class monsters).
        return !level.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && m.getMaxHealth() >= 150f
                && m instanceof net.minecraft.world.entity.monster.Enemy).isEmpty();
    }

    private static String speciesOf(TrueDragonEntity d) {
        try {
            var m = d.getClass().getMethod("getSpecies");
            Object o = m.invoke(d);
            return o == null ? "" : o.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    // ---------------- Tensura village seeding (cradle + female MCA captives) ----------------
    public static int seedTensuraVillage(ServerLevel level, BlockPos center) {
        if (!nativeEnabled() || !cfgBool(SuperPatchConfig.GOBLIN_SEED_TENSURA_VILLAGES, true)) return 0;
        var village = TensuraGoblinVillageLookup.containing(level, center);
        return village == null ? 0 : seedVillage(level, village);
    }

    private static List<Mob> villageResidents(ServerLevel level, TensuraGoblinVillageLookup.Village village) {
        return level.getEntitiesOfClass(Mob.class, village.area(), g ->
                g.isAlive() && TensuraGoblinAccess.isTensuraGoblin(g) && !TensuraGoblinAccess.isRaidMember(g)
                        && !TensuraGoblinAccess.isAllied(g));
    }

    private static boolean alreadySeeded(GoblinSocietySavedData saved, TensuraGoblinVillageLookup.Village village) {
        if (saved.isNativeVillageSeeded(village.key())) return true;
        // Migrate old saves whose camp position actually lies within this village; never use an arbitrary nearby camp.
        if (saved.getCampPositions().stream().anyMatch(village::contains)) {
            saved.markNativeVillageSeeded(village.key());
            return true;
        }
        return false;
    }

    private static int seedVillage(ServerLevel level, TensuraGoblinVillageLookup.Village village) {
        GoblinSocietySavedData saved = GoblinSocietySavedData.get(level);
        if (alreadySeeded(saved, village) || !village.allChunksLoaded(level)) return 0;
        List<Mob> residents = villageResidents(level, village);
        List<Integer> genders = new ArrayList<>();
        if (residents.isEmpty()) {
            for (int i = 0; i < 3; i++) genders.add(TensuraGoblinAccess.GENDER_FEMALE);
            for (int i = 0; i < 3; i++) genders.add(TensuraGoblinAccess.GENDER_MALE);
        } else {
            long females = residents.stream().filter(g -> !g.isBaby()).filter(TensuraGoblinAccess::isFemaleGoblin).count();
            for (long i = females; i < 2; i++) genders.add(TensuraGoblinAccess.GENDER_FEMALE);
        }
        // Preflight all positions before modifying any block or adding any entity.
        List<BlockPos> slots = TensuraGoblinVillageLookup.safeSlots(level, village, 4 + genders.size());
        if (slots.isEmpty()) return 0;
        String[] names = {"Captive Elena", "Captive Mira", "Captive Soren"};
        List<LivingEntity> pending = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            LivingEntity captive = TensuraGoblinAccess.createFemaleMcaVillager(level);
            if (captive == null) return 0; // no vanilla or non-adult fallback
            BlockPos p = slots.get(i + 1);
            captive.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
            captive.setCustomName(Component.literal(names[i]));
            GoblinKidnappingService.restrainCaptive(captive, null, true);
            if (captive instanceof Mob mob) mob.setPersistenceRequired();
            pending.add(captive);
        }
        List<Mob> addedResidents = new ArrayList<>();
        for (int i = 0; i < genders.size(); i++) {
            BlockPos p = slots.get(i + 4);
            Mob g = TensuraGoblinAccess.createGoblin(level, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, genders.get(i), false);
            if (g == null) return 0;
            pending.add(g);
            addedResidents.add(g);
        }
        // If a mod's spawn hook vetoes any of these new entities, roll back only this uncommitted group.
        List<LivingEntity> added = new ArrayList<>();
        for (LivingEntity entity : pending) {
            if (!level.addFreshEntity(entity)) {
                added.forEach(Entity::discard);
                return 0;
            }
            added.add(entity);
        }
        BlockPos cradlePos = slots.getFirst();
        BlockState original = level.getBlockState(cradlePos);
        if (!original.isAir() || !level.setBlock(cradlePos, GoblinSocietyRegistry.STRAW_CRADLE_BLOCK.get().defaultBlockState(), 3)) {
            added.forEach(Entity::discard);
            return 0;
        }
        BlockEntity be = level.getBlockEntity(cradlePos);
        if (!(be instanceof StrawCradleBlockEntity cradle)) {
            level.setBlock(cradlePos, original, 3);
            added.forEach(Entity::discard);
            return 0;
        }
        cradle.setHasGoblinBaby(true);
        List<Mob> allResidents = new ArrayList<>(residents);
        allResidents.addAll(addedResidents);
        designateKing(level, allResidents);
        saved.markNativeVillageSeeded(village.key());
        saved.addCampPosition(village.center());
        return added.size() + 1;
    }

    // ---------------- events ----------------
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!sl.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) return;
        tickCounter++;
        if (!nativeEnabled()) return;

        if (tickCounter % 10 == 0) {
            tickNativeGoblins(sl);
            GoblinRaidVictims.tick(sl);
            GoblinRaidBreaking.cleanUp(sl);
        }

        List<ServerPlayer> players = sl.players();
        if (players.isEmpty()) return;

        // Seed Tensura goblin villages occasionally (cradle + female MCA captives), never building camps.
        if (tickCounter % 1200 == 0 && cfgBool(SuperPatchConfig.GOBLIN_SEED_TENSURA_VILLAGES, true)) {
            GoblinSocietySavedData saved = GoblinSocietySavedData.get(sl);
            // Process one unseeded, loaded village per scan; repeated visits can discover further villages.
            outer: for (ServerPlayer player : players) {
                for (var village : TensuraGoblinVillageLookup.nearby(sl, player.blockPosition(), 96)) {
                    if (!alreadySeeded(saved, village) && seedVillage(sl, village) > 0) break outer;
                }
            }
        }

        // Rare, lore-driven raid scheduler: one check per in-game day.
        if (tickCounter % GoblinSocietyRules063.DEFAULT_RAID_SCHEDULER_INTERVAL_TICKS == 0) {
            boolean raidsEnabled = cfgBool(SuperPatchConfig.GOBLIN_RAIDS_ENABLED, true);
            int cooldown = cfgInt(SuperPatchConfig.GOBLIN_RAID_MIN_COOLDOWN_TICKS, GoblinSocietyRules063.DEFAULT_RAID_MIN_COOLDOWN_TICKS);
            long now = sl.getGameTime();
            ServerPlayer anchor = players.get(sl.random.nextInt(players.size()));
            double radius = cfgDouble(SuperPatchConfig.GOBLIN_RAID_DISTURBANCE_RADIUS, 128.0);
            boolean disturbed = loreDisturbanceNear(sl, anchor.blockPosition(), radius);
            boolean peace = StoryDirector.truceAt(sl, anchor.blockPosition()); // somebody talked them out of it
            if (!peace && GoblinSocietyRules063.shouldScheduleRaid(raidsEnabled,
                    GoblinSocietyRules063.raidCooldownElapsed(now, lastScheduledRaidTick, cooldown),
                    sl.random.nextDouble() / dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWeb.raids(sl), disturbed, // a world quest that ended badly
                    cfgDouble(SuperPatchConfig.GOBLIN_RAID_BASE_CHANCE, GoblinSocietyRules063.DEFAULT_RAID_BASE_CHANCE),
                    cfgDouble(SuperPatchConfig.GOBLIN_RAID_DISTURBANCE_CHANCE, GoblinSocietyRules063.DEFAULT_RAID_DISTURBANCE_CHANCE))) {
                BlockPos origin = findNearbyTensuraGoblinVillage(sl, anchor.blockPosition(), 160);
                BlockPos prey = GoblinRaidMarch.villageNear(sl, anchor.blockPosition());
                BlockPos start = prey == null ? null : GoblinRaidMarch.startFor(sl, prey, origin);
                if (start != null) {
                    NativeRaidResult raid = spawnNativeRaid(sl, start);
                    recordRaidEvidence(sl, raid);
                    GoblinRaidMarch.send(raid.all(), prey, origin);
                    lastScheduledRaidTick = now;
                    return;
                }
                if (origin == null) origin = anchor.blockPosition().offset(40, 0, 40);
                BlockPos spawn = origin.offset(anchor.blockPosition().getX() > origin.getX() ? 24 : -24, 0,
                        anchor.blockPosition().getZ() > origin.getZ() ? 24 : -24);
                NativeRaidResult raid = spawnNativeRaid(sl, spawn);
                recordRaidEvidence(sl, raid);
                lastScheduledRaidTick = now;
            }
        }
    }

    private static void tickNativeGoblins(ServerLevel sl) {
        for (ServerPlayer player : sl.players()) {
            GoblinRaidMarch.hold(sl, player.getBoundingBox().inflate(64.0));
            List<Mob> goblins = sl.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(96.0),
                    g -> TensuraGoblinAccess.isTensuraGoblin(g) && g.isAlive());
            // Keep village kings designated among loaded native goblins.
            if (tickCounter % 200 == 0 && !goblins.isEmpty()) {
                for (var village : TensuraGoblinVillageLookup.nearby(sl, player.blockPosition(), 96)) {
                    if (village.allChunksLoaded(sl)) designateKing(sl, villageResidents(sl, village));
                }
            }
            for (Mob g : goblins) {
                CompoundTag pd = g.getPersistentData();
                if (pd.getInt(TensuraGoblinAccess.TAG_SHIELD_CD) > 0) pd.putInt(TensuraGoblinAccess.TAG_SHIELD_CD, pd.getInt(TensuraGoblinAccess.TAG_SHIELD_CD) - 10);
                if (pd.getInt(TensuraGoblinAccess.TAG_RALLY_CD) > 0) pd.putInt(TensuraGoblinAccess.TAG_RALLY_CD, pd.getInt(TensuraGoblinAccess.TAG_RALLY_CD) - 10);
                if (TensuraGoblinAccess.isKing(g)) {
                    if (!g.hasEffect(GoblinKingEffects.sovereignty())) {
                        g.addEffect(new MobEffectInstance(GoblinKingEffects.sovereignty(), MobEffectInstance.INFINITE_DURATION, 0, false, true, true));
                    }
                    tryRoyalRally(sl, g);
                }
                boolean raid = TensuraGoblinAccess.isRaidMember(g);
                // Heal legacy wrong-role records without replacing or changing a resident's gender.
                if (raid && maleOnlyRaids() && !TensuraGoblinAccess.isMaleGoblin(g)) {
                    pd.remove(TensuraGoblinAccess.TAG_RAID);
                    pd.remove(TensuraGoblinAccess.TAG_ROLE);
                    pd.remove(TensuraGoblinAccess.TAG_LEADER);
                    g.setTarget(null);
                    raid = false;
                }
                String role = TensuraGoblinAccess.role(g);
                if (TensuraGoblinAccess.ROLE_LEADER.equals(role)) {
                    tickLeader(sl, g);
                } else if (raid && pd.hasUUID(TensuraGoblinAccess.TAG_LEADER)) {
                    Entity leader = sl.getEntity(pd.getUUID(TensuraGoblinAccess.TAG_LEADER));
                    if (leader instanceof LivingEntity l && l.isAlive() && g.distanceToSqr(l) > 16.0 && g.getTarget() == null) {
                        g.getNavigation().moveTo(l, 1.1); // leader coordination
                    }
                }
                if (raid && !TensuraGoblinAccess.isAllied(g)) {
                    raidTargeting(sl, g);
                    if (!pd.hasUUID(TensuraGoblinAccess.TAG_CAPTIVE)) {
                        LivingEntity prey = preyOf(sl, g);
                        GoblinRaidBreaking.tick(sl, g, prey);
                        if (prey == null) GoblinRaidMarch.march(sl, g);
                    }
                }
            }
        }
    }

    private static LivingEntity preyOf(ServerLevel sl, Mob g) {
        if (g.getTarget() != null && g.getTarget().isAlive()) return g.getTarget();
        if (!TensuraGoblinAccess.ROLE_LEADER.equals(TensuraGoblinAccess.role(g))) return null;
        List<LivingEntity> candidates = captiveCandidates(sl, g);
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private static void raidTargeting(ServerLevel sl, Mob g) {
        if (g.getTarget() != null && g.getTarget().isAlive()) return;
        if (g.getPersistentData().hasUUID(TensuraGoblinAccess.TAG_CAPTIVE)) return;
        // a leader goes for a captive first
        if (TensuraGoblinAccess.ROLE_LEADER.equals(TensuraGoblinAccess.role(g)) && !captiveCandidates(sl, g).isEmpty()) return;
        boolean livestock = cfgBool(SuperPatchConfig.GOBLIN_RAID_KILL_LIVESTOCK, true);
        AABB box = g.getBoundingBox().inflate(16.0);
        List<AbstractVillager> villagers = sl.getEntitiesOfClass(AbstractVillager.class, box,
                v -> v.isAlive() && GoblinRaidVictims.mayAttack(v));
        if (!villagers.isEmpty()) {
            villagers.sort(java.util.Comparator.comparingDouble(g::distanceToSqr));
            g.setTarget(villagers.get(0));
            return;
        }
        List<Player> players = sl.getEntitiesOfClass(Player.class, box, p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
        if (!players.isEmpty()) {
            g.setTarget(players.get(0));
            return;
        }
        if (livestock) {
            List<Animal> animals = sl.getEntitiesOfClass(Animal.class, box, Animal::isAlive);
            if (!animals.isEmpty()) g.setTarget(animals.get(0));
        }
        if (cfgBool(SuperPatchConfig.GOBLIN_RAID_DESTROY_CROPS, true) && sl.random.nextInt(4) == 0) {
            BlockPos base = g.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(base.offset(-2, -1, -2), base.offset(2, 1, 2))) {
                BlockState st = sl.getBlockState(p);
                if (st.getBlock() instanceof CropBlock) {
                    sl.destroyBlock(p.immutable(), false, g);
                    break;
                }
            }
        }
    }

    private static void tickLeader(ServerLevel sl, Mob leader) {
        CompoundTag pd = leader.getPersistentData();
        if (pd.hasUUID(TensuraGoblinAccess.TAG_CAPTIVE)) {
            tickAbduction(sl, leader);
            return;
        }
        List<LivingEntity> candidates = captiveCandidates(sl, leader);
        if (candidates.isEmpty()) return;
        LivingEntity target = candidates.get(0);
        leader.getNavigation().moveTo(target, 1.2);
        if (leader.distanceToSqr(target) <= 6.25) {
            capture(sl, leader, target);
        }
    }

    private static List<LivingEntity> captiveCandidates(ServerLevel sl, Mob leader) {
        if (!GoblinKidnappingService.isKidnappingEnabled() || TensuraGoblinAccess.isAllied(leader)) return List.of();
        if (!TensuraGoblinAccess.isRaidMember(leader)) return List.of();
        if (maleOnlyRaids() && !TensuraGoblinAccess.isMaleGoblin(leader)) return List.of();
        return sl.getEntitiesOfClass(LivingEntity.class, leader.getBoundingBox().inflate(18.0),
                v -> TensuraGoblinAccess.isAdultFemaleMcaVillager(v)
                        && GoblinKidnappingService.canLeaderKidnap(sl, v));
    }

    public static boolean capture(ServerLevel sl, Mob leader, LivingEntity villager) {
        if (!TensuraGoblinAccess.isAdultFemaleMcaVillager(villager)) return false;
        if (!GoblinKidnappingService.canLeaderKidnap(sl, villager)) return false;
        MissingPersonData snapshot = GoblinKidnappingService.snapshotVillager(villager);
        GoblinKidnappingService.restrainCaptive(villager, leader.getUUID(), false);
        CompoundTag pd = leader.getPersistentData();
        pd.putUUID(TensuraGoblinAccess.TAG_CAPTIVE, villager.getUUID());
        pd.putInt(TensuraGoblinAccess.TAG_ESCAPE, GoblinKidnappingService.getConfiguredEscapeTimerTicks());
        pd.put("hw_goblin_captive_snapshot", snapshot.toTag());
        leader.setTarget(null);
        return true;
    }

    private static void tickAbduction(ServerLevel sl, Mob leader) {
        CompoundTag pd = leader.getPersistentData();
        Entity captiveEntity = sl.getEntity(pd.getUUID(TensuraGoblinAccess.TAG_CAPTIVE));
        if (!(captiveEntity instanceof LivingEntity captive) || !captive.isAlive()) {
            clearAbduction(leader);
            return;
        }
        captive.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 4, false, false));
        if (leader.distanceToSqr(captive) > 4.0) {
            Vec3 behind = leader.position().subtract(leader.getLookAngle().scale(1.4));
            captive.teleportTo(behind.x, leader.getY(), behind.z);
        }
        boolean goingHome = GoblinRaidMarch.goHome(sl, leader, captive);
        if (!hasCaptive(leader)) return; // she is in the goblin village now
        // Flee away from nearest player/guard threat
        Player threat = goingHome ? null : sl.getNearestPlayer(leader, 16.0);
        if (threat != null) {
            Vec3 away = leader.position().subtract(threat.position()).normalize().scale(10.0);
            leader.getNavigation().moveTo(leader.getX() + away.x, leader.getY(), leader.getZ() + away.z, 1.3);
        }
        int timer = pd.getInt(TensuraGoblinAccess.TAG_ESCAPE) - 10;
        if (timer <= 0) {
            completeEscape(sl, leader, captive);
        } else {
            pd.putInt(TensuraGoblinAccess.TAG_ESCAPE, timer);
        }
    }

    /** A stored snapshot must describe the same living captive, not an unrelated or incomplete record. */
    static boolean usableEscapeSnapshot(LivingEntity captive, MissingPersonData data) {
        return captive != null && captive.isAlive() && data != null && data.isValid()
            && captive.getUUID().toString().equals(data.villagerUuid());
    }

    /** Fail safely rather than erase a living captive without a valid, matching rescue record. */
    static boolean preserveOrReleaseInvalidEscape(Mob leader, LivingEntity captive, MissingPersonData data) {
        if (leader != null && usableEscapeSnapshot(captive, data)) return true;
        if (captive != null && captive.isAlive()) GoblinKidnappingService.releaseCaptiveInPlace(captive);
        if (leader != null) clearAbduction(leader);
        return false;
    }

    public static MissingPersonData completeEscape(ServerLevel sl, Mob leader, LivingEntity captive) {
        if (leader == null || captive == null || !captive.isAlive()) {
            preserveOrReleaseInvalidEscape(leader, captive, null);
            return null;
        }
        CompoundTag pd = leader.getPersistentData();
        MissingPersonData data = pd.contains("hw_goblin_captive_snapshot")
                ? MissingPersonData.fromTag(pd.getCompound("hw_goblin_captive_snapshot"))
                : GoblinKidnappingService.snapshotVillager(captive);
        if (!usableEscapeSnapshot(captive, data)) data = GoblinKidnappingService.snapshotVillager(captive);
        if (!preserveOrReleaseInvalidEscape(leader, captive, data)) return null;
        GoblinSocietySavedData.get(sl).recordMissingPerson(data);
        StoryDirector.happened(sl, StoryDirector.ABDUCTION);
        BlockPos posterPos = leader.blockPosition();
        if (sl.getBlockState(posterPos).canBeReplaced()) {
            sl.setBlock(posterPos, GoblinSocietyRegistry.MISSING_PERSON_POSTER_BLOCK.get().defaultBlockState(), 3);
            BlockEntity be = sl.getBlockEntity(posterPos);
            if (be instanceof MissingPersonPosterBlockEntity posterBe) posterBe.setMissingPerson(data);
        } else {
            leader.spawnAtLocation(GoblinKidnappingService.createPosterItem(data));
        }
        clearAbduction(leader);
        captive.discard();
        leader.discard();
        return data;
    }

    static void clearAbduction(Mob leader) {
        CompoundTag pd = leader.getPersistentData();
        pd.remove(TensuraGoblinAccess.TAG_CAPTIVE);
        pd.remove(TensuraGoblinAccess.TAG_ESCAPE);
        pd.remove("hw_goblin_captive_snapshot");
    }

    public static boolean hasCaptive(Entity leader) {
        return leader != null && leader.getPersistentData().hasUUID(TensuraGoblinAccess.TAG_CAPTIVE);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel sl) || !TensuraGoblinAccess.isTensuraGoblin(dead)) return;
        CompoundTag pd = dead.getPersistentData();
        if (pd.hasUUID(TensuraGoblinAccess.TAG_CAPTIVE)) {
            Entity captiveEntity = sl.getEntity(pd.getUUID(TensuraGoblinAccess.TAG_CAPTIVE));
            if (captiveEntity instanceof LivingEntity captive && captive.isAlive()) {
                GoblinKidnappingService.releaseCaptiveInPlace(captive);
                if (event.getSource().getEntity() instanceof ServerPlayer savior) {
                    GoblinKidnappingService.awardRescueReputationAndGratitude(sl, savior, captive, true);
                }
            }
            clearAbduction((Mob) dead);
        }
        if (TensuraGoblinAccess.isKing(dead)
                && GoblinSocietyRules.shouldDropRoyalGoblinBlood(true, TensuraGoblinAccess.isCrowned(dead) || pd.getBoolean(TensuraGoblinAccess.TAG_ALLIED))) {
            dead.spawnAtLocation(new ItemStack(GoblinSocietyRegistry.ROYAL_GOBLIN_BLOOD.get()));
        }
        if (dead instanceof Mob king && TensuraGoblinAccess.isKing(dead)) passCrown(sl, king);
    }

    public static boolean tryRoyalRally(ServerLevel sl, Mob king) {
        boolean enabled = societyEnabled() && cfgBool(SuperPatchConfig.GOBLIN_KING_RALLY_ENABLED, true);
        double threshold = cfgDouble(SuperPatchConfig.GOBLIN_KING_RALLY_THRESHOLD, 0.5);
        CompoundTag pd = king.getPersistentData();
        if (!GoblinSocietyRules.shouldTriggerRoyalRally(enabled, king.getHealth(), king.getMaxHealth(), threshold,
                pd.getInt(TensuraGoblinAccess.TAG_RALLY_CD))) {
            return false;
        }
        pd.putInt(TensuraGoblinAccess.TAG_RALLY_CD, cfgInt(SuperPatchConfig.GOBLIN_KING_RALLY_COOLDOWN_TICKS, 300));
        double radius = cfgDouble(SuperPatchConfig.GOBLIN_KING_RALLY_RADIUS, 20.0);
        boolean allied = TensuraGoblinAccess.isAllied(king);
        for (Mob g : sl.getEntitiesOfClass(Mob.class, king.getBoundingBox().inflate(radius),
                m -> m.isAlive() && TensuraGoblinAccess.isTensuraGoblin(m) && TensuraGoblinAccess.isAllied(m) == allied)) {
            g.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, GoblinSocietyRules.DEFAULT_KING_RALLY_DURATION_TICKS, 0));
            g.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, GoblinSocietyRules.DEFAULT_KING_RALLY_DURATION_TICKS, 0));
            g.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, GoblinSocietyRules.DEFAULT_KING_RALLY_DURATION_TICKS, 0));
        }
        return true;
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !TensuraGoblinAccess.isTensuraGoblin(victim)) return;
        boolean hob = TensuraGoblinAccess.ROLE_HOBGOBLIN.equals(TensuraGoblinAccess.role(victim)) || TensuraGoblinAccess.isHobgoblin(victim);
        if (!hob) return;
        boolean shieldEnabled = societyEnabled() && cfgBool(SuperPatchConfig.GOBLIN_HOBGOBLIN_SHIELD_ENABLED, true);
        var source = event.getSource();
        boolean bypass = source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        boolean meleeOrProjectile = source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() != null;
        boolean frontal = true;
        Vec3 pos = source.getSourcePosition();
        if (pos != null) {
            Vec3 look = victim.getViewVector(1f);
            Vec3 to = pos.subtract(victim.position());
            Vec3 fl = new Vec3(look.x, 0, look.z).normalize();
            Vec3 ft = new Vec3(to.x, 0, to.z).normalize();
            frontal = fl.dot(ft) > 0.0;
        }
        CompoundTag pd = victim.getPersistentData();
        var outcome = GoblinSocietyRules.evaluateHobgoblinShieldBlock(shieldEnabled, pd.getInt(TensuraGoblinAccess.TAG_SHIELD_CD),
                frontal, meleeOrProjectile, bypass, event.getAmount());
        if (outcome == GoblinSocietyRules.ShieldBlockOutcome.BLOCKED) {
            pd.putInt(TensuraGoblinAccess.TAG_SHIELD_CD, cfgInt(SuperPatchConfig.GOBLIN_HOBGOBLIN_SHIELD_COOLDOWN_TICKS, 60));
            victim.playSound(net.minecraft.sounds.SoundEvents.SHIELD_BLOCK, 1f, 1f);
            event.setCanceled(true);
        }
    }

    // ---------------- scepter & baby ----------------
    public static boolean crownNativeGoblin(Mob target, Player player) {
        if (!TensuraGoblinAccess.isTensuraGoblin(target)) return false;
        boolean enabled = societyEnabled() && cfgBool(SuperPatchConfig.GOBLIN_SCEPTER_CROWNING_ENABLED, true);
        UUID owner = TensuraGoblinAccess.owner(target);
        boolean allied = TensuraGoblinAccess.isAllied(target);
        boolean ownerMatches = owner == null || (player != null && owner.equals(player.getUUID()));
        if (!GoblinSocietyRules.canCrownGoblin(enabled, true, allied, ownerMatches, TensuraGoblinAccess.isCrowned(target))) return false;
        CompoundTag pd = target.getPersistentData();
        pd.putBoolean(TensuraGoblinAccess.TAG_ALLIED, true);
        if (player != null) pd.putUUID(TensuraGoblinAccess.TAG_OWNER, player.getUUID());
        if (target.level() instanceof ServerLevel sl) makeKing(sl, target, true);
        target.setPersistenceRequired();
        return true;
    }

    public static Mob raiseNativeGoblin(ServerLevel sl, BlockPos pos, Player player) {
        Mob g = TensuraGoblinAccess.spawnGoblin(sl, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, TensuraGoblinAccess.GENDER_MALE, false);
        if (g == null) return null;
        CompoundTag pd = g.getPersistentData();
        pd.putBoolean(TensuraGoblinAccess.TAG_ALLIED, true);
        pd.putBoolean(TensuraGoblinAccess.TAG_FROM_BABY, true);
        if (player != null) pd.putUUID(TensuraGoblinAccess.TAG_OWNER, player.getUUID());
        g.setCustomName(Component.literal("Allied Goblin"));
        try {
            if (player != null) {
                var m = TensuraGoblinAccess.class; // no-op keeps reflection-only access
            }
            Method t = null;
            for (Class<?> k = g.getClass(); k != null && t == null; k = k.getSuperclass()) {
                try { t = k.getDeclaredMethod("tame", Player.class); } catch (NoSuchMethodException ignored) {}
            }
            if (t != null && player != null) { t.setAccessible(true); t.invoke(g, player); }
        } catch (Throwable ignored) {
        }
        return g;
    }
}
