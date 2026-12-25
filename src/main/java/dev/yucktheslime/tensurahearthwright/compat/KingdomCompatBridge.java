package dev.yucktheslime.tensurahearthwright.compat;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.scores.Team;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Phase 4 Module G: Zero-static-link soft compatibility bridge for the Akashic Records pack ecosystem:
 * - MCA: Kingdoms (mca_kingdoms)
 * - MineColonies: War 'n Nobility (warnnobility)
 * - PoliticsMod (politicsmod)
 * - City Builder for MineColonies (citybuilder)
 * - ColonyAutopilot (colonyautopilot)
 * - Stylecolonies (stylecolonies)
 * - Saint's Dragons (saintsdragons)
 * - Dragon Survival (dragonsurvival)
 *
 * Caches ModList.get().isLoaded(...) booleans once during setup instead of querying ModList per tick.
 */
public final class KingdomCompatBridge {
    private static volatile boolean initialized = false;
    private static boolean mcaKingdomsLoaded;
    private static boolean warNNobilityLoaded;
    private static boolean politicsModLoaded;
    private static boolean cityBuilderLoaded;
    private static boolean colonyAutopilotLoaded;
    private static boolean styleColoniesLoaded;
    private static boolean saintsDragonsLoaded;
    private static boolean dragonSurvivalLoaded;
    private static List<String> detectedEcosystemMods = List.of();

    private KingdomCompatBridge() {}

    /**
     * Caches all optional ecosystem ModList flags once during FMLCommonSetupEvent.
     */
    public static synchronized void init() {
        if (initialized) return;
        mcaKingdomsLoaded = ModCompat.isMcaKingdomsLoaded();
        warNNobilityLoaded = ModCompat.isWarNNobilityLoaded();
        politicsModLoaded = ModCompat.isPoliticsModLoaded();
        cityBuilderLoaded = ModCompat.isCityBuilderLoaded();
        colonyAutopilotLoaded = ModCompat.isColonyAutopilotLoaded();
        styleColoniesLoaded = ModCompat.isStyleColoniesLoaded();
        saintsDragonsLoaded = ModCompat.isSaintsDragonsLoaded();
        dragonSurvivalLoaded = ModCompat.isDragonSurvivalLoaded();

        List<String> detected = new ArrayList<>();
        if (mcaKingdomsLoaded) detected.add("mca_kingdoms");
        if (warNNobilityLoaded) detected.add("warnnobility");
        if (politicsModLoaded) detected.add("politicsmod");
        if (cityBuilderLoaded) detected.add("citybuilder");
        if (colonyAutopilotLoaded) detected.add("colonyautopilot");
        if (styleColoniesLoaded) detected.add("stylecolonies");
        if (saintsDragonsLoaded) detected.add("saintsdragons");
        if (dragonSurvivalLoaded) detected.add("dragonsurvival");
        detectedEcosystemMods = Collections.unmodifiableList(detected);
        initialized = true;
    }

    private static void ensureInit() {
        if (!initialized) {
            init();
        }
    }

    public static boolean isMcaKingdomsLoaded() { ensureInit(); return mcaKingdomsLoaded; }
    public static boolean isWarNNobilityLoaded() { ensureInit(); return warNNobilityLoaded; }
    public static boolean isPoliticsModLoaded() { ensureInit(); return politicsModLoaded; }
    public static boolean isCityBuilderLoaded() { ensureInit(); return cityBuilderLoaded; }
    public static boolean isColonyAutopilotLoaded() { ensureInit(); return colonyAutopilotLoaded; }
    public static boolean isStyleColoniesLoaded() { ensureInit(); return styleColoniesLoaded; }
    public static boolean isSaintsDragonsLoaded() { ensureInit(); return saintsDragonsLoaded; }
    public static boolean isDragonSurvivalLoaded() { ensureInit(); return dragonSurvivalLoaded; }

    public static List<String> getDetectedEcosystemMods() {
        ensureInit();
        return detectedEcosystemMods;
    }

    public static void logEcosystemSummary() {
        ensureInit();
        if (detectedEcosystemMods.isEmpty()) {
            TensuraHearthwrightMod.LOGGER.info("[KingdomCompatBridge] Optional kingdom/colony/dragon ecosystem mods: none detected (soft hooks idle).");
        } else {
            TensuraHearthwrightMod.LOGGER.info("[KingdomCompatBridge] Detected optional ecosystem mods: {} (soft alliance & compat guards active).", String.join(", ", detectedEcosystemMods));
        }
    }

    /**
     * Checks whether two entities should be treated as allies across vanilla teams,
     * MCA family links, MineColonies peaceful citizens, and optional kingdom/faction mods.
     */
    public static boolean areAllied(LivingEntity a, LivingEntity b) {
        if (a == null || b == null) return false;
        if (a == b || a.getUUID().equals(b.getUUID())) return true;
        if (a.isAlliedTo(b) || b.isAlliedTo(a)) return true;

        Team teamA = a.getTeam();
        Team teamB = b.getTeam();
        if (teamA != null && teamA.equals(teamB)) {
            return true;
        }

        // Respect MCA family bonds
        if (McaBridge.isMcaVillager(a) && McaBridge.isRelativeOf(a, b.getUUID())) {
            return true;
        }
        if (McaBridge.isMcaVillager(b) && McaBridge.isRelativeOf(b, a.getUUID())) {
            return true;
        }

        // Never treat peaceful MineColonies citizens as hostile targets unless kingdom soft hooks are off
        if (SuperPatchConfig.KINGDOM_SOFT_HOOKS_ENABLED.get()) {
            if (MineColoniesBridge.isColonyCitizen(a) && MineColoniesBridge.isColonyCitizen(b)) {
                return true;
            }
        }
        return false;
    }
}
