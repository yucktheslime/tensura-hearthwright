package dev.yucktheslime.tensurahearthwright.mcaeditor;

import net.minecraft.world.entity.LivingEntity;

/**
 * The only door from the race page into Hearthwright's own race and appearance classes.
 * Loaded on dedicated servers too, so implementations must not touch client classes.
 */
public interface TensuraEditorBackend {
    /** False for villagers Hearthwright leaves alone, such as IFC hybrids. They get no tab and no edits. */
    boolean manages(LivingEntity villager);

    /** Adult male MCA villagers only. */
    boolean allowsBeard(LivingEntity villager);

    /** What this villager can be given. A hybrid also has its second lineage's parts while it keeps its race. */
    RaceCatalog catalog(LivingEntity villager);

    /** The villager's race and parts, on either side. {@link RaceSelection#NONE}: a plain MCA villager. */
    RaceSelection read(LivingEntity villager);

    /**
     * CLIENT ONLY CALL. Puts the selection on MCA's preview villager, which is never added to the world.
     * {@code source} is the real villager, for its colours and lineage. Writes attachments only, never MCA genes, dyes,
     * age or size: MCA saves those from the preview villager when the player presses Done.
     */
    void preview(LivingEntity previewVillager, LivingEntity source, RaceSelection selection);

    /**
     * SERVER THREAD ONLY. Saves an already validated selection on the genuine MCA villager, re-applies the race's
     * colour and height locks, and syncs to every tracking client. {@link RaceSelection#NONE} removes the race.
     */
    void apply(LivingEntity villager, RaceSelection selection);
}

