package dev.yucktheslime.tensurahearthwright.client;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.data.AppearanceGenetics;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;

/**
 * Pure data snapshot of a player's or MCA descendant's racial visual state (no client-only class references).
 * Carries full AppearanceGenetics (subtypes, humanoidForm, parent-blended skin/hair/eye/accent RGB, heightScale)
 * plus a resolved Blockbench/GeckoLib .geo.json modelKey for high-detail humanoid rigs.
 */
public record RaceVisualState(
    String raceId,
    String subtypeId,
    String secondarySubtypeId,
    boolean humanoidForm,
    AppearanceGenetics appearance,
    ResourceLocation modelKey,
    boolean slimeForm,
    float slimeTranslucency,
    float bounceAmplitude,
    boolean hasElvenEars,
    boolean hasBeastTail,
    boolean hasDaemonHorns
) {
    public static final RaceVisualState DEFAULT = new RaceVisualState(
        AppearanceGenetics.DEFAULT_RACE_ID,
        AppearanceGenetics.DEFAULT_SUBTYPE_ID,
        "",
        true,
        AppearanceGenetics.DEFAULT,
        AppearanceGenetics.DEFAULT.resolveModelKey(),
        false,
        1.0f,
        0.0f,
        false,
        false,
        false
    );

    /** True when this entity is a Slime currently in its toggleable blob morph (humanoidForm == false). */
    public boolean isSlimeBlobForm() {
        return slimeForm && !humanoidForm;
    }

    /** True when this entity is a Slime in its default Rimuru-style humanoid form (humanoidForm == true). */
    public boolean isSlimeHumanoidForm() {
        return slimeForm && humanoidForm;
    }

    public static RaceVisualState resolveForPlayer(Player player) {
        if (player == null) return DEFAULT;
        String raceId = TensuraBridge.getRaceId(player).map(Object::toString).orElse("");
        long seed = player.getUUID().getMostSignificantBits() ^ player.getUUID().getLeastSignificantBits();
        AppearanceGenetics genetics = AppearanceGenetics.defaultForRace(raceId, seed);

        boolean slime = TensuraBridge.isSlimeRace(player) || raceId.toLowerCase(Locale.ROOT).contains("slime");
        boolean beast = TensuraBridge.hasRaceTag(player, "tensura:races/beastfolk")
            || raceId.toLowerCase(Locale.ROOT).contains("beast");
        boolean daemon = TensuraBridge.hasRaceTag(player, "tensura:races/daemon")
            || hasHornedRaceId(raceId);

        return fromAppearance(genetics, slime, beast, daemon);
    }

    public static RaceVisualState resolveForDescendant(LivingEntity descendant, DescendantTensuraData data) {
        if (descendant == null || data == null) return DEFAULT;
        AppearanceGenetics genetics = data.appearance();
        if (genetics == null || AppearanceGenetics.DEFAULT.equals(genetics)) {
            String fallbackRace = !data.motherRaceId().isBlank() ? data.motherRaceId() : data.fatherRaceId();
            long seed = descendant.getUUID().getMostSignificantBits() ^ descendant.getUUID().getLeastSignificantBits();
            genetics = AppearanceGenetics.defaultForRace(fallbackRace, seed);
        }
        String lower = genetics.raceId().toLowerCase(Locale.ROOT);
        boolean slime = lower.contains("slime") || genetics.subtypeId().startsWith("slime:");
        boolean beast = lower.contains("beast") || genetics.subtypeId().startsWith("beastfolk:")
            || genetics.secondarySubtypeId().startsWith("beastfolk:");
        boolean daemon = hasHornedRaceId(lower) || genetics.subtypeId().startsWith("daemon:")
            || genetics.subtypeId().startsWith("ogre:") || genetics.secondarySubtypeId().startsWith("daemon:");

        return fromAppearance(genetics, slime, beast, daemon);
    }

    public static RaceVisualState fromAppearance(AppearanceGenetics genetics, boolean slime, boolean beast, boolean daemon) {
        AppearanceGenetics safe = (genetics == null) ? AppearanceGenetics.DEFAULT : genetics;
        String lower = safe.raceId().toLowerCase(Locale.ROOT);
        boolean elf = lower.contains("elf") || lower.contains("dryad")
            || safe.subtypeId().startsWith("elf:") || safe.secondarySubtypeId().startsWith("elf:");

        return new RaceVisualState(
            safe.raceId(),
            safe.subtypeId(),
            safe.secondarySubtypeId(),
            safe.humanoidForm(),
            safe,
            safe.resolveModelKey(),
            slime,
            slime ? 0.72f : 1.0f,
            (slime && !safe.humanoidForm()) ? 0.06f : 0.0f,
            elf,
            beast,
            daemon
        );
    }

    private static boolean hasHornedRaceId(String raceId) {
        if (raceId == null) return false;
        String lower = raceId.toLowerCase(Locale.ROOT);
        return lower.contains("daemon") || lower.contains("devil") || lower.contains("demon")
            || lower.contains("ogre") || lower.contains("kijin") || lower.contains("oni");
    }
}
