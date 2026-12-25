package dev.yucktheslime.tensurahearthwright.modules.combat;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.List;
import java.util.Optional;

/**
 * Attaches descendant Tensura casting AI and optional Iron's Spells companion AI
 * to existing VillagerEntityMCA instances on EntityJoinLevelEvent without replacing entities.
 */
public final class DescendantCombatHandler {
    private DescendantCombatHandler() {}

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!ModCompat.isMcaLoaded()) return;
        if (!(event.getEntity() instanceof Mob mob) || !McaBridge.isMcaVillager(mob)) return;
        attachGoals(mob);
    }

    /**
     * MCA's BabyItem#birthChild spawns the child (firing EntityJoinLevelEvent) BEFORE BabyItemMixin RETURN applies
     * the inherited DescendantTensuraData, so newborns never had inherited skills at join time and missed the
     * casting goal (live-client finding). Called again right after birth inheritance is applied.
     */
    public static void attachGoals(Mob mob) {
        if (mob == null || mob.level().isClientSide()) return;
        if (!ModCompat.isMcaLoaded() || !McaBridge.isMcaVillager(mob)) return;

        DescendantTensuraData data = mob.getData(ModAttachments.DESCENDANT_TENSURA.get());

        // Module B: Descendant Tensura Active Casting AI
        if (SuperPatchConfig.DESCENDANT_ACTIVE_CASTING_AI.get()
            && ModCompat.isTensuraLoaded()
            && !data.inheritedSkillIds().isEmpty()) {
            boolean hasGoal = mob.goalSelector.getAvailableGoals().stream()
                .anyMatch(g -> g.getGoal() instanceof DescendantTensuraCastGoal);
            if (!hasGoal) {
                mob.goalSelector.addGoal(2, new DescendantTensuraCastGoal(mob));
            }
        }

        // Module F: Optional Iron's Spells MCA Companion Bridge
        if (SuperPatchConfig.IRONS_SPELLS_MCA_BRIDGE_ENABLED.get()
            && ModCompat.isIronsSpellbooksLoaded()
            && isEligibleIronsSpellsMage(mob, data)) {
            boolean hasIronsGoal = mob.goalSelector.getAvailableGoals().stream()
                .anyMatch(g -> g.getGoal() instanceof McaIronsSpellsGoal);
            if (!hasIronsGoal) {
                mob.goalSelector.addGoal(3, new McaIronsSpellsGoal(mob));
            }
        }
    }

    private static boolean isEligibleIronsSpellsMage(Mob mob, DescendantTensuraData data) {
        if (data.seeded() && data.seededMagicules() > 0.0) {
            return true;
        }
        Optional<ResourceLocation> profId = McaBridge.getProfessionId(mob);
        if (profId.isPresent()) {
            String idStr = profId.get().toString();
            List<? extends String> mageProfs = SuperPatchConfig.IRONS_SPELLS_MAGE_PROFESSIONS.get();
            for (String allowed : mageProfs) {
                if (idStr.equals(allowed)) return true;
            }
        }
        return false;
    }
}
