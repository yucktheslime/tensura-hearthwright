package dev.yucktheslime.tensurahearthwright.modules.goblin;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.modules.reputation.ReputationReactionHandler;
import dev.yucktheslime.tensurahearthwright.modules.reputation.ReputationReactionType;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Clean-room v0.6.2 Kidnapping & Rescue Loop.
 * Zero entity replacement: captives are restrained in-place via persistent NBT on the original villager.
 */
public final class GoblinKidnappingService {
    public static final String TAG_CAPTIVE = "hearthwright_goblin_captive";
    public static final String TAG_CAPTOR_UUID = "hearthwright_captor_uuid";
    public static final String TAG_CAMP_CAPTIVE = "hearthwright_camp_captive";

    private GoblinKidnappingService() {}

    public static boolean isKidnappingEnabled() {
        try {
            return SuperPatchConfig.GOBLIN_SOCIETY_ENABLED.get()
                && SuperPatchConfig.GOBLIN_KIDNAPPING_ENABLED.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static boolean isProtectPlayerFamilyEnabled() {
        try {
            return SuperPatchConfig.GOBLIN_PROTECT_PLAYER_FAMILY.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static int getConfiguredEscapeTimerTicks() {
        try {
            return SuperPatchConfig.GOBLIN_ESCAPE_TIMER_TICKS.get();
        } catch (IllegalStateException e) {
            return GoblinSocietyRules.DEFAULT_ESCAPE_TIMER_TICKS;
        }
    }

    public static int getConfiguredRescueBonus() {
        try {
            return SuperPatchConfig.GOBLIN_RESCUE_REPUTATION_BONUS.get();
        } catch (IllegalStateException e) {
            return 25;
        }
    }

    public static boolean isRestrainedCaptive(Entity entity) {
        return entity != null && entity.getPersistentData().getBoolean(TAG_CAPTIVE);
    }

    public static boolean isThreatVillager(Entity entity) {
        if (entity == null) return false;
        if (McaBridge.isGuard(entity)) return true;
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (key != null && "mca".equals(key.getNamespace()) && key.getPath().contains("male") && !key.getPath().contains("female")) {
            return true;
        }
        return false;
    }

    public static boolean isPlayerSpouseOrChild(ServerLevel level, Entity villager) {
        if (level == null || villager == null) return false;
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (McaBridge.isSpouseOrChildOf(villager, player.getUUID())) {
                return true;
            }
        }
        return false;
    }

    public static boolean canLeaderKidnap(ServerLevel level, LivingEntity candidate) {
        if (candidate == null || !candidate.isAlive()) return false;
        // v0.6.3: captured villagers are adult female MCA villagers only.
        boolean isVillager = TensuraGoblinAccess.isFemaleMcaVillager(candidate) && !candidate.isBaby();
        boolean alreadyCaptive = isRestrainedCaptive(candidate);
        boolean isGuard = McaBridge.isGuard(candidate);
        boolean isFamily = isPlayerSpouseOrChild(level, candidate);
        return GoblinSocietyRules.canKidnapTarget(
            isKidnappingEnabled(),
            isVillager,
            alreadyCaptive,
            isFamily,
            isProtectPlayerFamilyEnabled(),
            isGuard
        );
    }

    /**
     * Restrains a villager in-place (zero entity replacement).
     */
    public static void restrainCaptive(LivingEntity villager, UUID captorUuid, boolean campCaptive) {
        if (villager == null) return;
        CompoundTag pd = villager.getPersistentData();
        pd.putBoolean(TAG_CAPTIVE, true);
        pd.putBoolean(TAG_CAMP_CAPTIVE, campCaptive);
        if (captorUuid != null) {
            pd.putUUID(TAG_CAPTOR_UUID, captorUuid);
        } else {
            pd.remove(TAG_CAPTOR_UUID);
        }
        villager.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 4, false, true));
        if (villager instanceof Mob mob) {
            mob.getNavigation().stop();
        }
    }

    /**
     * Frees a restrained villager in-place (zero entity replacement).
     */
    public static void releaseCaptiveInPlace(LivingEntity villager) {
        if (villager == null) return;
        CompoundTag pd = villager.getPersistentData();
        pd.remove(TAG_CAPTIVE);
        pd.remove(TAG_CAPTOR_UUID);
        pd.remove(TAG_CAMP_CAPTIVE);
        villager.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    /**
     * Snapshots a villager's identity & serialized NBT for a Missing Person Poster.
     */
    public static MissingPersonData snapshotVillager(LivingEntity villager) {
        String uuidStr = villager.getUUID().toString();
        String name = villager.hasCustomName()
            ? villager.getCustomName().getString()
            : villager.getDisplayName().getString();
        ResourceLocation typeKey = BuiltInRegistries.ENTITY_TYPE.getKey(villager.getType());
        String typeId = typeKey != null ? typeKey.toString() : "minecraft:villager";

        String gender = "Unknown";
        if (typeKey != null && "mca".equals(typeKey.getNamespace())) {
            if (typeKey.getPath().contains("female")) gender = "Female";
            else if (typeKey.getPath().contains("male")) gender = "Male";
        } else if (villager.getPersistentData().contains("Gender")) {
            gender = villager.getPersistentData().getString("Gender");
        }

        String profession = "villager";
        Optional<ResourceLocation> mcaProf = McaBridge.getProfessionId(villager);
        if (mcaProf.isPresent()) {
            profession = mcaProf.get().getPath();
        } else if (villager instanceof Villager v && v.getVillagerData() != null) {
            profession = v.getVillagerData().getProfession().name();
        }

        String originalRace = "tensura:human";
        DescendantTensuraData desc = villager.getData(ModAttachments.DESCENDANT_TENSURA);
        if (desc != null && desc.appearance() != null && desc.appearance().raceId() != null
            && !desc.appearance().raceId().isBlank()) {
            originalRace = desc.appearance().raceId();
        }

        CompoundTag savedNbt = new CompoundTag();
        villager.saveWithoutId(savedNbt);
        // Strip temporary restraint tags from the saved snapshot so recovery spawns cleanly
        if (savedNbt.contains("NeoForgeData")) {
            CompoundTag nfd = savedNbt.getCompound("NeoForgeData");
            nfd.remove(TAG_CAPTIVE);
            nfd.remove(TAG_CAPTOR_UUID);
            nfd.remove(TAG_CAMP_CAPTIVE);
        }

        BlockPos pos = villager.blockPosition();
        return new MissingPersonData(
            uuidStr, name, gender, profession, originalRace, typeId,
            savedNbt, pos.getX(), pos.getY(), pos.getZ(), false
        );
    }

    public static ItemStack createPosterItem(MissingPersonData data) {
        ItemStack stack = new ItemStack(GoblinSocietyRegistry.MISSING_PERSON_POSTER_ITEM.get());
        stack.set(ModDataComponents.MISSING_PERSON.get(), data);
        return stack;
    }

    /**
     * Executes a Rescue Order against a Missing Person Poster snapshot:
     * recovers the original villager without duplication, awards reputation standing + village gratitude reaction.
     */
    public static GoblinSocietyRules.RescueOrderOutcome executeRescueOrder(
        ServerLevel level,
        ServerPlayer player,
        BlockPos spawnPos,
        MissingPersonData data
    ) {
        GoblinSocietySavedData saved = GoblinSocietySavedData.get(level);
        boolean alreadyRescued = data != null && saved.isAlreadyRescued(data.villagerUuid());
        GoblinSocietyRules.RescueOrderOutcome check = GoblinSocietyRules.evaluateRescueOrder(data, alreadyRescued);
        if (check != GoblinSocietyRules.RescueOrderOutcome.RESCUED) {
            if (player != null) {
                player.displayClientMessage(
                    Component.literal(check == GoblinSocietyRules.RescueOrderOutcome.ALREADY_RESCUED
                        ? "This villager has already been rescued."
                        : "Invalid Missing Person Poster.").withStyle(ChatFormatting.YELLOW),
                    true
                );
            }
            return check;
        }

        // Prevent duplication if entity somehow still exists in level
        if (level.getEntity(data.parsedUuid()) != null) {
            saved.markRescued(data.villagerUuid());
            return GoblinSocietyRules.RescueOrderOutcome.ALREADY_RESCUED;
        }

        LivingEntity living = recreate(level, data);
        living.moveTo(spawnPos.getX() + 0.5, spawnPos.getY() + 0.2, spawnPos.getZ() + 0.5, 0.0f, 0.0f);
        level.addFreshEntity(living);

        saved.markRescued(data.villagerUuid());
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, living.getX(), living.getY() + 1.2, living.getZ(), 16, 0.5, 0.6, 0.5, 0.08);
        living.playSound(SoundEvents.VILLAGER_CELEBRATE, 1.0f, 1.0f);

        if (player != null) {
            awardRescueReputationAndGratitude(level, player, living, false);
        }
        return GoblinSocietyRules.RescueOrderOutcome.RESCUED;
    }

    /** The missing villager as they were when they were taken, same UUID, free, and not in the world yet. */
    public static LivingEntity recreate(ServerLevel level, MissingPersonData data) {
        ResourceLocation typeRl = ResourceLocation.tryParse(data.entityTypeId());
        EntityType<?> type = typeRl != null && BuiltInRegistries.ENTITY_TYPE.containsKey(typeRl)
            ? BuiltInRegistries.ENTITY_TYPE.get(typeRl)
            : EntityType.VILLAGER;

        Entity restored = type.create(level);
        LivingEntity living = restored instanceof LivingEntity le ? le : EntityType.VILLAGER.create(level);

        if (data.entityNbt() != null && !data.entityNbt().isEmpty()) {
            CompoundTag copy = data.entityNbt().copy();
            copy.remove("Pos");
            copy.remove("Motion");
            copy.remove("UUID");
            living.load(copy);
        }
        living.setUUID(data.parsedUuid());
        if (data.name() != null && !data.name().isBlank()) {
            living.setCustomName(Component.literal(data.name()));
        }
        releaseCaptiveInPlace(living);
        return living;
    }

    /**
     * Awards Hearthwright reputation standing (SavedData + MCA hearts if installed)
     * and triggers a village gratitude reaction via ReputationReactionHandler.
     */
    public static int awardRescueReputationAndGratitude(
        ServerLevel level,
        ServerPlayer savior,
        LivingEntity rescued,
        boolean rescuedEarly
    ) {
        int bonus = GoblinSocietyRules.computeRescueReputationBonus(getConfiguredRescueBonus(), rescuedEarly);
        GoblinSocietySavedData saved = GoblinSocietySavedData.get(level);
        int totalStanding = saved.addPlayerRescueStanding(savior.getUUID(), bonus);

        // Award MCA hearts to rescued villager and nearby villagers (reflection-safe, zero static link)
        McaBridge.modHearts(rescued, savior, bonus);
        List<AbstractVillager> nearbyVillagers = level.getEntitiesOfClass(
            AbstractVillager.class,
            new AABB(rescued.blockPosition()).inflate(24.0),
            LivingEntity::isAlive
        );
        for (AbstractVillager neighbor : nearbyVillagers) {
            if (neighbor != rescued) {
                McaBridge.modHearts(neighbor, savior, Math.max(5, bonus / 3));
            }
            ReputationReactionType reaction = McaBridge.isGuard(neighbor)
                ? ReputationReactionType.SALUTE_GUARD
                : ReputationReactionType.BOW_DEEP;
            ReputationReactionHandler.triggerReaction(level, neighbor, savior, reaction, false);
        }
        if (!(rescued instanceof AbstractVillager)) {
            ReputationReactionHandler.triggerReaction(level, rescued, savior, ReputationReactionType.BOW_DEEP, false);
        }

        savior.displayClientMessage(
            Component.literal("Rescued " + rescued.getDisplayName().getString()
                + "! +" + bonus + " Hearthwright Standing (Total: " + totalStanding + ")")
                .withStyle(ChatFormatting.GREEN),
            false
        );
        return bonus;
    }
}
