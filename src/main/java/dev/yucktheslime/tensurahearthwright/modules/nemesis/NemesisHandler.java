package dev.yucktheslime.tensurahearthwright.modules.nemesis;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.modules.reawakening.ReawakeningData;
import dev.yucktheslime.tensurahearthwright.modules.reawakening.ReawakeningHandler;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendHandler;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Module J: Nemesis, Betrayal & Hidden Allegiance for MCA villagers (zero entity replacement).
 * Tracks persistent nemesisId separately from activeEntityUuid to prevent duplicate spawns,
 * and grants dynamic escalation titles based on escapeCount and stolen relics/gear.
 */
public final class NemesisHandler {
    private static final String ALLEGIANCE_ROLLED_TAG = "hw_allegiance_rolled";
    private static final List<String> FACTION_NAMES = List.of(
        "Crimson Syndicate",
        "Shadow Sovereign",
        "Fallen Court",
        "Iron Hand"
    );

    private static int tickCounter = 0;

    private NemesisHandler() {}

    /**
     * Computes a dynamic Nemesis escalation title based on escape count and stolen relic/gear status.
     */
    public static String computeEscalationTitle(int escapeCount, boolean hasStolenGear) {
        if (hasStolenGear && escapeCount >= 2) {
            return "the Twice-Spared Relic-Thief";
        }
        if (hasStolenGear) {
            return "Relic-Thief";
        }
        if (escapeCount >= 3) {
            return "the Undying";
        }
        if (escapeCount >= 2) {
            return "the Twice-Spared";
        }
        return "";
    }

    /** Strips any leading [Title] prefix and trailing escalation suffix (", ...") to recover clean base name. */
    public static String cleanBaseName(String raw) {
        String stripped = ReawakeningHandler.stripTitlePrefix(raw);
        int comma = stripped.indexOf(", ");
        if (comma > 0) {
            return stripped.substring(0, comma).trim();
        }
        return stripped;
    }

    /** Formats the returning Nemesis display name with return counter and dynamic escalation title. */
    public static String formatNemesisDisplayName(String baseName, int returnCount, int escapeCount, boolean hasStolenGear) {
        String clean = cleanBaseName(baseName);
        if (clean.isBlank()) clean = "Nemesis";
        String prefix = returnCount > 1 ? "[Nemesis x" + returnCount + "] " : "[Nemesis] ";
        String escalation = computeEscalationTitle(escapeCount, hasStolenGear);
        if (escalation.isBlank()) {
            return prefix + clean;
        }
        return prefix + clean + ", " + escalation;
    }

    /** Verifies whether an entity with {@code activeUuid} is currently alive in any loaded ServerLevel. */
    public static boolean isEntityAliveInAnyLevel(MinecraftServer server, UUID activeUuid) {
        if (server == null || activeUuid == null) return false;
        for (ServerLevel lvl : server.getAllLevels()) {
            Entity existing = lvl.getEntity(activeUuid);
            if (existing != null && existing.isAlive() && !existing.isRemoved()) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!SuperPatchConfig.NEMESIS_ENABLED.get()) return;
        if (!ModCompat.isMcaLoaded()) return;
        if (!(event.getEntity() instanceof Mob mob) || !McaBridge.isMcaVillager(mob)) return;

        NemesisData data = mob.getData(ModAttachments.NEMESIS_DATA.get());
        if (data.isBetrayed()) {
            attachNemesisGoal(mob);
        }

        if (data.rank() == NemesisRank.NONE
            && McaBridge.isMcaVillagerAdult(mob)
            && !mob.getPersistentData().getBoolean(ALLEGIANCE_ROLLED_TAG)) {
            mob.getPersistentData().putBoolean(ALLEGIANCE_ROLLED_TAG, true);
            double chance = SuperPatchConfig.NEMESIS_HIDDEN_ALLEGIANCE_CHANCE.get();
            if (chance > 0.0 && mob.getRandom().nextDouble() < chance) {
                NemesisRank rolledRank = rollRank(mob.getRandom().nextDouble());
                String bossName = FACTION_NAMES.get(mob.getRandom().nextInt(FACTION_NAMES.size()));
                mob.setData(ModAttachments.NEMESIS_DATA.get(), data.withAllegiance(Optional.empty(), bossName, rolledRank));
            }
        }
    }

    public static NemesisRank rollRank(double roll01) {
        if (roll01 < 0.45) return NemesisRank.FOLLOWER;
        if (roll01 < 0.70) return NemesisRank.SPY;
        if (roll01 < 0.85) return NemesisRank.ENFORCER;
        if (roll01 < 0.95) return NemesisRank.LIEUTENANT;
        return NemesisRank.GENERAL;
    }

    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (!SuperPatchConfig.NEMESIS_ENABLED.get()) return;
        if (!ModCompat.isMcaLoaded()) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) return;

        LivingEntity victim = event.getEntity();
        if (!McaBridge.isMcaVillager(victim)) return;

        addResentment(level, victim, attacker, 25, "attacked_directly");

        AABB box = victim.getBoundingBox().inflate(20.0);
        for (LivingEntity nearby : level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e != victim && e.isAlive() && McaBridge.isMcaVillager(e))) {
            if (McaBridge.isRelativeOf(nearby, victim.getUUID())) {
                addResentment(level, nearby, attacker, 15, "harmed_family");
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (!SuperPatchConfig.NEMESIS_ENABLED.get()) return;
        LivingEntity entity = event.getEntity();
        NemesisData data = entity.getData(ModAttachments.NEMESIS_DATA.get());
        if (data.isBetrayed() && data.nemesisId().isPresent()) {
            // Defeated Nemesis is removed from active/escaped tracking
            NemesisRegistry.get(level).remove(data.nemesisId().get());
        }
    }

    public static NemesisData addResentment(ServerLevel level, LivingEntity villager, ServerPlayer player, int delta, String reason) {
        NemesisData current = villager.getData(ModAttachments.NEMESIS_DATA.get());
        int extra = 0;
        if (player != null && McaBridge.getHearts(villager, player) < -20) {
            extra = 10;
        }
        NemesisData updated = current.withResentmentDelta(delta + extra);
        if (reason != null && !reason.isBlank()) {
            updated = updated.withGrudgeReason(reason);
        }

        int warnThreshold = SuperPatchConfig.NEMESIS_WARNING_RESENTMENT.get();
        int betrayThreshold = SuperPatchConfig.NEMESIS_BETRAYAL_RESENTMENT.get();

        if (updated.resentment() >= warnThreshold && !updated.betrayalWarned()) {
            updated = updated.withWarningSent();
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, villager.getX(), villager.getY() + 1.8, villager.getZ(), 10, 0.4, 0.3, 0.4, 0.02);
            if (player != null) {
                String vName = cleanBaseName(villager.getDisplayName().getString());
                player.sendSystemMessage(Component.literal(vName + " glares at you with cold resentment: \"You won't forget what you've done...\"")
                    .withStyle(ChatFormatting.YELLOW));
            }
        }

        if (updated.resentment() >= betrayThreshold && !updated.isBetrayed() && player != null) {
            updated = updated.withBetrayal(player.getUUID(), reason == null ? "betrayal" : reason);
            villager.setData(ModAttachments.NEMESIS_DATA.get(), updated);
            applyBetrayalCombatBoost(level, villager, updated, player);
            return updated;
        }

        villager.setData(ModAttachments.NEMESIS_DATA.get(), updated);
        return updated;
    }

    private static void applyBetrayalCombatBoost(ServerLevel level, LivingEntity villager, NemesisData data, ServerPlayer target) {
        int amp = data.rank().powerMultiplier() >= 1.5 ? 1 : 0;
        villager.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 1200, amp));
        villager.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200, 0));
        villager.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1200, 0));
        if (TensuraBridge.isAvailable()) {
            TensuraBridge.addEp(villager, 800.0 * data.rank().powerMultiplier());
        }

        McaBridge.setAttackTarget(villager, target);
        if (villager instanceof Mob mob) {
            attachNemesisGoal(mob);
        }

        level.sendParticles(ParticleTypes.SMOKE, villager.getX(), villager.getY() + 1.0, villager.getZ(), 20, 0.4, 0.6, 0.4, 0.04);
        level.playSound(null, villager.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.7f, 1.3f);

        String vName = cleanBaseName(villager.getDisplayName().getString());
        String factionSuffix = data.allegianceBossName().isBlank() ? "" : " (" + data.allegianceBossName() + ")";
        target.sendSystemMessage(Component.literal(vName + factionSuffix + " has betrayed you and turned hostile!")
            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
    }

    public static void attachNemesisGoal(Mob mob) {
        boolean exists = mob.targetSelector.getAvailableGoals().stream()
            .anyMatch(g -> g.getGoal() instanceof NemesisTargetGoal);
        if (!exists) {
            mob.targetSelector.addGoal(1, new NemesisTargetGoal(mob));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingIncomingDamageEscape(LivingIncomingDamageEvent event) {
        if (event.isCanceled()) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level)) return;
        if (!SuperPatchConfig.NEMESIS_ENABLED.get() || !SuperPatchConfig.NEMESIS_ALLOW_ESCAPE.get()) return;
        if (!ModCompat.isMcaLoaded() || !McaBridge.isMcaVillager(entity)) return;

        NemesisData data = entity.getData(ModAttachments.NEMESIS_DATA.get());
        if (!data.isBetrayed()) return;
        // A world title holder must keep its original MCA identity. Unlike an ordinary nemesis,
        // it cannot be discarded and later recreated by the escape mechanism. Let damage resolve.
        if (dev.yucktheslime.tensurahearthwright.modules.roleplay.title.WorldTitleEvents.hasActiveTitle(entity)
            || dev.yucktheslime.tensurahearthwright.modules.race.WildernessGoblinEncounters.isEncounter(entity)) return;

        float maxHp = entity.getMaxHealth();
        if (maxHp <= 0.0f) return;
        float projectedHp = entity.getHealth() - event.getAmount();
        if (projectedHp <= maxHp * SuperPatchConfig.NEMESIS_ESCAPE_HP_THRESHOLD.get()) {
            event.setCanceled(true);
            triggerEscape(level, entity, List.of());
        }
    }

    /**
     * Triggers a smoke-bomb escape, records the Nemesis in Overworld {@link NemesisRegistry} under its
     * persistent {@code nemesisId} (with activeEntityUuid cleared), and safely removes the entity.
     */
    public static NemesisRecord triggerEscape(ServerLevel level, LivingEntity entity, List<CompoundTag> extraStolenItems) {
        if (dev.yucktheslime.tensurahearthwright.modules.roleplay.title.WorldTitleEvents.hasActiveTitle(entity)
            || dev.yucktheslime.tensurahearthwright.modules.race.WildernessGoblinEncounters.isEncounter(entity)) return null;
        NemesisData data = entity.getData(ModAttachments.NEMESIS_DATA.get()).withEscaped();
        UUID persistentId = data.nemesisId().orElseGet(UUID::randomUUID);
        if (data.nemesisId().isEmpty()) {
            data = data.withNemesisId(persistentId);
        }
        entity.setData(ModAttachments.NEMESIS_DATA.get(), data);

        ReawakeningData reawaken = entity.getData(ModAttachments.REAWAKENING_DATA.get());
        DescendantTensuraData desc = entity.getData(ModAttachments.DESCENDANT_TENSURA.get());
        String raceId = desc != null && desc.motherRaceId() != null ? desc.motherRaceId() : "";

        List<CompoundTag> stolen = new ArrayList<>();
        if (extraStolenItems != null) {
            for (CompoundTag tag : extraStolenItems) {
                if (tag != null && !tag.isEmpty()) stolen.add(tag.copy());
            }
        }
        ItemStack mainHand = entity.getMainHandItem();
        if (!mainHand.isEmpty()) {
            WeaponLegendHandler.markNemesisIfAwakened(level, mainHand);
            TagHelper.saveStack(level, mainHand).ifPresent(stolen::add);
        }

        String displayName = cleanBaseName(entity.getDisplayName().getString());
        UUID targetId = data.betrayedPlayerId().orElse(NemesisRecord.ZERO_UUID);

        NemesisRecord record = new NemesisRecord(
            persistentId,
            Optional.empty(),
            displayName,
            raceId,
            data.rank(),
            data.allegianceBossName(),
            targetId,
            data.resentment(),
            reawaken.tier(),
            stolen,
            level.getGameTime(),
            data.escapedCount(),
            true
        );
        NemesisRegistry.get(level).addEscaped(record);

        level.sendParticles(ParticleTypes.LARGE_SMOKE, entity.getX(), entity.getY() + 1.0, entity.getZ(), 35, 0.6, 0.8, 0.6, 0.05);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, entity.getX(), entity.getY() + 1.0, entity.getZ(), 20, 0.5, 0.7, 0.5, 0.04);
        level.playSound(null, entity.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0f, 0.75f);

        if (!targetId.equals(NemesisRecord.ZERO_UUID) && level.getServer() != null) {
            ServerPlayer target = level.getServer().getPlayerList().getPlayer(targetId);
            if (target != null) {
                target.sendSystemMessage(Component.literal(displayName + " vanished in a cloud of smoke! They will return stronger...")
                    .withStyle(ChatFormatting.DARK_RED));
            }
        }

        entity.discard();
        TensuraHearthwrightMod.LOGGER.debug("[Nemesis] {} (nemesisId={}) escaped into NemesisRegistry (count={})",
            displayName, persistentId, data.escapedCount());
        return record;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!SuperPatchConfig.NEMESIS_ENABLED.get()) return;
        tickCounter++;
        if (tickCounter % 100 != 0) return;

        MinecraftServer server = event.getServer();
        ServerLevel overworld = server.overworld();
        NemesisRegistry registry = NemesisRegistry.get(overworld);
        if (registry.count() == 0) return;

        long gameTime = overworld.getGameTime();
        long cooldown = SuperPatchConfig.NEMESIS_RETURN_COOLDOWN_TICKS.get();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            registry.popReadyReturn(player.getUUID(), gameTime, cooldown)
                .ifPresent(record -> spawnReturningNemesis(player.serverLevel(), player, record));
        }
    }

    /**
     * Spawns an escaped Nemesis back near the grudge target player, stronger and carrying any recorded gear.
     * Verifies no entity with the Nemesis's activeEntityUuid is currently alive in any loaded ServerLevel,
     * assigns a fresh unique entity UUID, and updates activeEntityUuid in {@link NemesisRegistry}.
     */
    public static Optional<Entity> spawnReturningNemesis(ServerLevel level, ServerPlayer target, NemesisRecord record) {
        if (level == null || target == null || record == null) return Optional.empty();

        NemesisRegistry reg = NemesisRegistry.get(level);
        // Guard against duplicate spawns: check both passed record and registry's current activeEntityUuid
        if (record.activeEntityUuid().isPresent() && isEntityAliveInAnyLevel(level.getServer(), record.activeEntityUuid().get())) {
            TensuraHearthwrightMod.LOGGER.debug("[Nemesis] Refused duplicate respawn for {} (activeEntityUuid={} still alive)",
                record.nemesisId(), record.activeEntityUuid().get());
            return Optional.empty();
        }
        Optional<NemesisRecord> tracked = reg.get(record.nemesisId());
        if (tracked.isPresent() && tracked.get().activeEntityUuid().isPresent()
            && isEntityAliveInAnyLevel(level.getServer(), tracked.get().activeEntityUuid().get())) {
            TensuraHearthwrightMod.LOGGER.debug("[Nemesis] Refused duplicate respawn for {} (tracked activeEntityUuid={} still alive)",
                record.nemesisId(), tracked.get().activeEntityUuid().get());
            return Optional.empty();
        }

        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("mca", "male_villager"))
            .orElse(EntityType.VILLAGER);
        Entity spawned = type.create(level);
        if (!(spawned instanceof LivingEntity living)) return Optional.empty();

        double angle = level.random.nextDouble() * Math.PI * 2.0;
        double dist = 9.0 + level.random.nextDouble() * 4.0;
        double sx = target.getX() + Math.cos(angle) * dist;
        double sz = target.getZ() + Math.sin(angle) * dist;
        BlockPos pos = BlockPos.containing(sx, target.getY(), sz);
        living.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360.0f, 0.0f);

        int returns = record.returnCount() + 1;
        boolean hasStolenGear = !record.stolenItemTags().isEmpty();
        NemesisData restored = new NemesisData(
            Optional.of(record.nemesisId()),
            Optional.empty(),
            record.allegianceBossName(),
            record.rank(),
            Math.max(85, record.resentment()),
            true,
            Optional.of(target.getUUID()),
            returns,
            "nemesis_return"
        );
        living.setData(ModAttachments.NEMESIS_DATA.get(), restored);
        living.setData(ModAttachments.REAWAKENING_DATA.get(), new ReawakeningData(record.reawakeningTier(), "", level.getGameTime()));

        String formattedName = formatNemesisDisplayName(record.displayName(), returns, record.returnCount(), hasStolenGear);
        living.setCustomName(Component.literal(formattedName));
        living.setCustomNameVisible(true);

        // Equip stolen/recorded items
        for (CompoundTag itemTag : record.stolenItemTags()) {
            ItemStack stack = ItemStack.parseOptional(level.registryAccess(), itemTag);
            if (!stack.isEmpty() && living.getMainHandItem().isEmpty()) {
                living.setItemSlot(EquipmentSlot.MAINHAND, stack);
                WeaponLegendHandler.markNemesisIfAwakened(level, stack);
            }
        }

        // Stronger on return
        int amp = Math.min(3, returns);
        living.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 2400, amp));
        living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 2400, Math.min(2, returns - 1)));
        living.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 2400, Math.min(2, returns - 1)));
        if (TensuraBridge.isAvailable()) {
            TensuraBridge.addEp(living, 1500.0 * returns * record.rank().powerMultiplier());
        }

        level.addFreshEntity(living);

        // Update registry with the fresh activeEntityUuid cleanly
        if (reg.get(record.nemesisId()).isEmpty()) {
            reg.addEscaped(record);
        }
        reg.markActive(record.nemesisId(), living.getUUID(), returns);

        McaBridge.setAttackTarget(living, target);
        if (living instanceof Mob mob) {
            attachNemesisGoal(mob);
        }

        // Module L synergy: returning Nemesis may resurface a lost Legendary Weapon
        if (living.getMainHandItem().isEmpty()) {
            WeaponLegendHandler.tryResurfaceOnNpc(level, living, false);
        }

        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, living.getX(), living.getY() + 1.0, living.getZ(), 40, 0.6, 0.9, 0.6, 0.08);
        level.playSound(null, living.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.6f, 1.1f);
        target.sendSystemMessage(Component.literal("Your Nemesis " + formattedName + " has returned stronger than before!")
            .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));

        return Optional.of(living);
    }

    /** Small internal NBT helper for ItemStack serialization without throwing. */
    public static final class TagHelper {
        private TagHelper() {}
        public static Optional<CompoundTag> saveStack(ServerLevel level, ItemStack stack) {
            if (stack == null || stack.isEmpty()) return Optional.empty();
            try {
                if (stack.save(level.registryAccess()) instanceof CompoundTag ct) {
                    return Optional.of(ct);
                }
            } catch (Throwable ignored) {}
            return Optional.empty();
        }
    }
}
