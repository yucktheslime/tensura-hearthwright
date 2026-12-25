package dev.yucktheslime.tensurahearthwright.compat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.Locale;

/**
 * v0.6.1 coexistence: decides whether an MCA-like villager is a custom hybrid owned by another mod
 * (e.g. IFC-Integrations mermaid/siren hybrids) or a non-standard MCA villager subclass, which
 * Hearthwright's race appearance hooks must leave untouched.
 *
 * Pure string rules are separated from entity inspection so they are unit-testable.
 * Zero static links to MCA or IFC-Integrations.
 */
public final class IfcHybridGuard {
    /** Standard MCA Reborn villager classes Hearthwright is allowed to manage. */
    public static final String MCA_VILLAGER = "net.conczin.mca.entity.VillagerEntityMCA";
    public static final String MCA_ZOMBIE_VILLAGER = "net.conczin.mca.entity.ZombieVillagerEntityMCA";

    private IfcHybridGuard() {}

    public static boolean isIfcNamespace(String namespace) {
        if (namespace == null) return false;
        String ns = namespace.toLowerCase(Locale.ROOT);
        return ns.equals("ifc_integrations") || ns.equals("ifcintegrations") || ns.startsWith("ifc_");
    }

    public static boolean isIfcTagOrOwner(String value) {
        if (value == null) return false;
        String v = value.toLowerCase(Locale.ROOT);
        return v.contains("ifc_integrations") || v.contains("ifcintegrations") || v.startsWith("ifc:");
    }

    /** Non-standard MCA villager class: implements VillagerLike but is not one of MCA's own classes. */
    public static boolean isNonStandardMcaVillagerClass(String className, boolean villagerLike) {
        if (!villagerLike || className == null) return false;
        if (className.equals(MCA_VILLAGER) || className.equals(MCA_ZOMBIE_VILLAGER)) return false;
        return !className.startsWith("net.conczin.mca.");
    }

    public static boolean shouldLeaveUntouched(String entityNamespace, String className, boolean villagerLike,
                                               Iterable<String> tags, boolean ifcLoaded) {
        if (isIfcNamespace(entityNamespace)) return true;
        if (tags != null) {
            for (String t : tags) if (isIfcTagOrOwner(t)) return true;
        }
        if (isIfcTagOrOwner(className)) return true;
        // Custom villager subclasses from other mods (hybrids) are preserved regardless of which mod added them.
        return isNonStandardMcaVillagerClass(className, villagerLike);
    }

    public static boolean shouldLeaveUntouched(Entity entity) {
        if (entity == null) return false;
        try {
            ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            String ns = key == null ? "" : key.getNamespace();
            boolean villagerLike = McaModularAppearanceBridge.isVillagerLikeRaw(entity instanceof net.minecraft.world.entity.LivingEntity l ? l : null);
            java.util.List<String> tags = new java.util.ArrayList<>(entity.getTags());
            var pd = entity.getPersistentData();
            for (String k : pd.getAllKeys()) tags.add(k);
            return shouldLeaveUntouched(ns, entity.getClass().getName(), villagerLike, tags, ModCompat.isIfcIntegrationsLoaded());
        } catch (Throwable t) {
            return false;
        }
    }
}
