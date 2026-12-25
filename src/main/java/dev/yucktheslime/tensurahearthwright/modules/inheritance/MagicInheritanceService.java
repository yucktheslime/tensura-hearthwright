package dev.yucktheslime.tensurahearthwright.modules.inheritance;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.data.AppearanceGenetics;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.data.PendingInheritanceData;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Phase 2 Core Service — Descendant Tensura EP, Magicule, and Non-Unique Skill Inheritance.
 * Builds PendingInheritanceData (with unique pendingId) at actual conception/acceptance time
 * and applies it strictly once (guarded by DescendantTensuraData#seeded) onto spawned VillagerEntityMCA.
 */
public final class MagicInheritanceService {
    private MagicInheritanceService() {}

    public static List<ResourceLocation> filterInheritableSkills(ServerPlayer parent, Collection<ResourceLocation> parentSkills) {
        List<ResourceLocation> eligible = new ArrayList<>();
        if (!SuperPatchConfig.MAGIC_INHERITANCE_ENABLED.get() || parent == null || parentSkills == null) {
            return eligible;
        }
        boolean skipUnique = SuperPatchConfig.SKIP_WORLD_UNIQUE_SKILLS.get();
        boolean skipIntrinsic = SuperPatchConfig.SKIP_INTRINSIC_SKILLS.get();
        Set<ResourceLocation> raceIntrinsics = skipIntrinsic ? TensuraBridge.getRaceIntrinsicSkillIds(parent) : Set.of();

        for (ResourceLocation skillId : parentSkills) {
            if (skipUnique && TensuraBridge.isWorldUniqueSkill(parent.level(), skillId)) {
                continue;
            }
            if (skipIntrinsic && raceIntrinsics.contains(skillId)) {
                continue;
            }
            eligible.add(skillId);
        }
        return eligible;
    }

    public static PendingInheritanceData buildPendingData(
        Entity mother,
        Entity father,
        String outcome,
        ResourceLocation motherRace,
        ResourceLocation fatherRace
    ) {
        UUID pendingId = UUID.randomUUID();
        UUID motherId = mother != null ? mother.getUUID() : PendingInheritanceData.ZERO_UUID;
        UUID fatherId = father != null ? father.getUUID() : PendingInheritanceData.ZERO_UUID;
        String motherRaceStr = motherRace != null ? motherRace.toString() : "";
        String fatherRaceStr = fatherRace != null ? fatherRace.toString() : "";

        if (!SuperPatchConfig.MAGIC_INHERITANCE_ENABLED.get() || !TensuraBridge.isAvailable()) {
            return new PendingInheritanceData(pendingId, motherId, fatherId, outcome, motherRaceStr, fatherRaceStr, 0.0, 0.0, List.of());
        }

        boolean skipIntrinsic = SuperPatchConfig.SKIP_INTRINSIC_SKILLS.get();
        double maxEp = 0.0;
        double maxMagicules = 0.0;
        Set<String> skillIds = new LinkedHashSet<>();

        for (Entity parent : new Entity[]{mother, father}) {
            if (parent instanceof ServerPlayer sp) {
                maxEp = Math.max(maxEp, TensuraBridge.getEp(sp).orElse(0.0));
                maxMagicules = Math.max(maxMagicules, TensuraBridge.getMagicules(sp).orElse(0.0));
                List<ResourceLocation> learned = TensuraBridge.getPermanentLearnedSkillIds(sp, skipIntrinsic);
                for (ResourceLocation rl : filterInheritableSkills(sp, learned)) {
                    skillIds.add(rl.toString());
                }
            }
        }

        double seededEp = maxEp * SuperPatchConfig.CHILD_EP_INHERIT_RATIO.get();
        double seededMagicules = maxMagicules * SuperPatchConfig.CHILD_MAGICULE_INHERIT_RATIO.get();

        return new PendingInheritanceData(
            pendingId, motherId, fatherId, outcome, motherRaceStr, fatherRaceStr,
            seededEp, seededMagicules, List.copyOf(skillIds)
        );
    }

    public static void applyOnChildBirth(ServerLevel level, LivingEntity child, PendingInheritanceData pending) {
        // v0.6.1 coexistence: never seed race/appearance inheritance onto IFC-Integrations hybrids or
        // custom non-standard MCA villager subclasses.
        if (child != null && dev.yucktheslime.tensurahearthwright.compat.IfcHybridGuard.shouldLeaveUntouched(child)) {
            return;
        }
        if (child == null || pending == null) return;

        // One-time seeding guard: never re-seed EP/Magicules or re-copy skills on reload, dimension transfer, or zombie cure
        DescendantTensuraData existing = child.getData(ModAttachments.DESCENDANT_TENSURA);
        if (existing != null && existing.seeded()) {
            TensuraHearthwrightMod.LOGGER.debug(
                "[MagicInheritance] Skipping already-seeded descendant {}", child.getUUID()
            );
            return;
        }

        boolean canApplyTensura = SuperPatchConfig.MAGIC_INHERITANCE_ENABLED.get() && TensuraBridge.isAvailable();
        int totalCopied = 0;

        if (canApplyTensura) {
            // 1. Seed live Tensura EP & Magicules via TensuraStorages#getExistenceFrom(LivingEntity)
            TensuraBridge.seedChildExistence(child, pending.seededEp(), pending.seededMagicules());

            // 2. Live-copy eligible non-unique, non-intrinsic skills onto the spawned VillagerEntityMCA
            boolean skipUnique = SuperPatchConfig.SKIP_WORLD_UNIQUE_SKILLS.get();
            boolean skipIntrinsic = SuperPatchConfig.SKIP_INTRINSIC_SKILLS.get();

            List<ResourceLocation> skillIds = new ArrayList<>();
            for (String raw : pending.inheritedSkillIds()) {
                ResourceLocation rl = ResourceLocation.tryParse(raw);
                if (rl != null && (!skipUnique || !TensuraBridge.isWorldUniqueSkill(level, rl))) {
                    skillIds.add(rl);
                }
            }

            for (UUID parentUuid : new UUID[]{pending.motherUuid(), pending.fatherUuid()}) {
                if (parentUuid == null || parentUuid.equals(PendingInheritanceData.ZERO_UUID)) continue;
                Entity parentEntity = level.getServer().getPlayerList().getPlayer(parentUuid);
                if (parentEntity instanceof LivingEntity livingParent) {
                    totalCopied += TensuraBridge.copySkillsToChild(livingParent, child, skillIds, skipIntrinsic);
                }
            }
        }

        // 3. Compute deterministic parent-blended AppearanceGenetics for custom humanoid rigs & layered anime skins
        long childSeed = child.getUUID().getMostSignificantBits() ^ child.getUUID().getLeastSignificantBits();
        var goblinInherit = dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinInheritanceService.resolveConfigured(
            pending.motherRaceId(), pending.fatherRaceId(), AppearanceGenetics.DEFAULT_RACE_ID, childSeed
        );
        AppearanceGenetics childAppearance = goblinInherit.goblinRuleApplied()
            ? AppearanceGenetics.defaultForRace(goblinInherit.resolvedRaceId(), childSeed)
            : computeBlendedAppearance(pending, childSeed);
        if (goblinInherit.goblinRuleApplied()) {
            child.getPersistentData().putString("hearthwright_goblin_gender", goblinInherit.gender().name());
            child.getPersistentData().putString("hearthwright_goblin_race", goblinInherit.resolvedRaceId());
        }

        // 4. Persist onto our defensive NeoForge AttachmentType with seeded=true
        DescendantTensuraData attachment = new DescendantTensuraData(
            true,
            pending.isAdoption(),
            pending.motherRaceId(),
            pending.fatherRaceId(),
            pending.seededEp(),
            pending.seededMagicules(),
            pending.inheritedSkillIds(),
            false,
            DescendantTensuraData.LINEAGE_NONE,
            childAppearance
        );
        child.setData(ModAttachments.DESCENDANT_TENSURA, attachment);
        dev.yucktheslime.tensurahearthwright.network.SyncDescendantTensuraPayload.broadcast(child);
        if (child instanceof net.minecraft.world.entity.Mob childMob) {
            dev.yucktheslime.tensurahearthwright.modules.combat.DescendantCombatHandler.attachGoals(childMob);
        }
        dev.yucktheslime.tensurahearthwright.modules.family.FamilyDramaHandler.applyChildBirthResentment(level, child, pending);

        TensuraHearthwrightMod.LOGGER.debug(
            "[MagicInheritance] Applied one-time birth inheritance to {} (adopted={}, ep={}, magicules={}, copiedSkills={}/{})",
            child.getUUID(), pending.isAdoption(), pending.seededEp(), pending.seededMagicules(), totalCopied, pending.inheritedSkillIds().size()
        );
    }
    private static AppearanceGenetics computeBlendedAppearance(PendingInheritanceData pending, long childSeed) {
        String motherRace = pending.motherRaceId() == null ? "" : pending.motherRaceId();
        String fatherRace = pending.fatherRaceId() == null ? "" : pending.fatherRaceId();

        if (motherRace.isBlank() && fatherRace.isBlank()) {
            return AppearanceGenetics.defaultForRace(AppearanceGenetics.DEFAULT_RACE_ID, childSeed);
        }
        long motherSeed = seedFrom(pending.motherUuid(), motherRace, childSeed ^ 0x9E3779B97F4A7C15L);
        long fatherSeed = seedFrom(pending.fatherUuid(), fatherRace, childSeed ^ 0xC2B2AE3D27D4EB4FL);

        if (motherRace.isBlank()) {
            return AppearanceGenetics.defaultForRace(fatherRace, childSeed);
        }
        if (fatherRace.isBlank()) {
            return AppearanceGenetics.defaultForRace(motherRace, childSeed);
        }

        AppearanceGenetics motherApp = AppearanceGenetics.defaultForRace(motherRace, motherSeed);
        AppearanceGenetics fatherApp = AppearanceGenetics.defaultForRace(fatherRace, fatherSeed);
        return AppearanceGenetics.blend(motherApp, fatherApp, childSeed);
    }

    private static long seedFrom(UUID uuid, String raceId, long fallback) {
        long base = (uuid != null && !uuid.equals(PendingInheritanceData.ZERO_UUID))
            ? (uuid.getMostSignificantBits() ^ uuid.getLeastSignificantBits())
            : fallback;
        return base ^ (raceId == null ? 0L : raceId.hashCode() * 31L);
    }
}
