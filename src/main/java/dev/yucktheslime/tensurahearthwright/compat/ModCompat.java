package dev.yucktheslime.tensurahearthwright.compat;

import net.neoforged.fml.ModList;

public final class ModCompat {
    private ModCompat() {}

    public static boolean isTensuraLoaded() { return ModList.get().isLoaded("tensura"); }
    public static boolean isMcaLoaded() { return ModList.get().isLoaded("mca"); }
    public static boolean isMineColoniesLoaded() { return ModList.get().isLoaded("minecolonies"); }
    public static boolean isIronsSpellbooksLoaded() { return ModList.get().isLoaded("irons_spellbooks"); }
    public static boolean isKubeJsLoaded() { return ModList.get().isLoaded("kubejs"); }
    public static boolean isToiLoaded() {
        return ModList.get().isLoaded("tradeofimmersion") || ModList.get().isLoaded("mcabodyshapes");
    }

    public static boolean isFtbQuestsLoaded() { return ModList.get().isLoaded("ftbquests"); }
    public static boolean isDragonSurvivalLoaded() { return ModList.get().isLoaded("dragonsurvival"); }
    public static boolean isMcaKingdomsLoaded() { return isAnyLoaded("mcakingdoms", "mca_kingdoms"); }
    public static boolean isWarNNobilityLoaded() { return ModList.get().isLoaded("warnnobility"); }
    public static boolean isPoliticsModLoaded() { return ModList.get().isLoaded("politicsmod"); }
    public static boolean isCityBuilderLoaded() { return ModList.get().isLoaded("citybuilder"); }
    public static boolean isColonyAutopilotLoaded() { return ModList.get().isLoaded("colonyautopilot"); }
    public static boolean isStyleColoniesLoaded() { return ModList.get().isLoaded("stylecolonies"); }
    public static boolean isSaintsDragonsLoaded() { return ModList.get().isLoaded("saintsdragons"); }
    public static boolean isGeckolibLoaded() { return ModList.get().isLoaded("geckolib"); }
    public static boolean isCataclysmLoaded() { return ModList.get().isLoaded("cataclysm"); }
    public static boolean isBomdLoaded() { return ModList.get().isLoaded("bosses_of_mass_destruction"); }
    public static boolean isMowziesLoaded() { return ModList.get().isLoaded("mowziesmobs"); }

    // v0.5.0 Soft Coexistence Add-ons (zero static links)
    public static boolean isMcaSocialExpansionLoaded() {
        return isAnyLoaded("mcasocial", "mca_social_expansion", "mca_se", "mcase");
    }

    public static boolean isIronsPocketsLoaded() {
        return isAnyLoaded("irons_pockets", "ironspockets");
    }

    public static boolean isSmallColoniesLoaded() {
        return isAnyLoaded("smallcolonies", "small_colonies");
    }

    private static volatile Boolean mcaColonyIntegration;

    /** The mod by BahaBlastMC that hires MCA villagers and returns citizens. */
    public static boolean isMcaColonyIntegrationLoaded() {
        Boolean known = mcaColonyIntegration;
        if (known != null) return known;
        ModList list = ModList.get();
        if (list == null) return false;
        // Its mod id isn't written on its page, so its display name counts as well. "MCA x Minecolonies Integration" is a different mod.
        boolean found = isAnyLoaded("mca_colony_compat", "mca_colony_integration", "mcacolonyintegration")
            || list.getMods().stream().anyMatch(m -> "mca colony integration".equalsIgnoreCase(m.getDisplayName().trim()));
        mcaColonyIntegration = found;
        return found;
    }

    public static boolean isApotheosisLoaded() {
        return isAnyLoaded("apotheosis", "apothic_attributes", "apothic_enchanting");
    }

    public static boolean isIceAndFireLoaded() {
        return isAnyLoaded("iceandfire");
    }

    public static boolean isAnyExternalMcaSocialModLoaded() {
        return isMcaSocialExpansionLoaded() || isToiLoaded();
    }

    // v0.6.1 Soft Coexistence Add-ons (zero static links)
    public static boolean isMcaAiExpansionLoaded() {
        return isAnyLoaded("mca_ai_expansion", "mcaaiexpansion");
    }

    public static boolean isIfcIntegrationsLoaded() {
        return isAnyLoaded("ifc_integrations", "ifcintegrations");
    }

    // v0.6.3 MCA: Female Gender Physics soft detection (ModList only, zero static link)
    public static boolean isMcaBodyPhysicsLoaded() {
        return isAnyLoaded("mcabp", "mca_body_physics", "mcafemalebodyphysics");
    }

    private static boolean isAnyLoaded(String... modIds) {
        ModList list = ModList.get();
        if (list == null) return false;
        for (String id : modIds) {
            if (list.isLoaded(id)) return true;
        }
        return false;
    }
}
