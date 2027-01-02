package dev.yucktheslime.tensurahearthwright.modules.appearance;

import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import dev.yucktheslime.tensurahearthwright.data.AppearanceGenetics;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearance;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearanceData;
import dev.yucktheslime.tensurahearthwright.data.RaceHeightLock;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Server-side canonical Tensura height lock for MCA villagers.
 *
 * MCA renders villagers with getRawVerticalScaleFactor() = genetics SIZE (random 0.75..1.25) * traits
 * (DWARFISM 0.65) * age dimensions * gender (male 0.9 / female 0.85), and its hitbox follows the same
 * factors. Minecraft 1.21.1 Attributes.SCALE multiplies both the rendered model (LivingEntityRenderer)
 * and the hitbox (LivingEntity#getDimensions), and is synced to clients automatically.
 *
 * For every MCA villager with a seeded Tensura race this handler sets one transient SCALE modifier so
 *   rawVertical * SCALE = targetRelative * HUMAN_BASELINE_RAW * ageFactor
 * which cancels the random SIZE gene / gender / trait factors while keeping MCA's baby/toddler/child/teen
 * growth curve. Because the current trait factors (including DWARFISM) are measured and divided out,
 * Dwarves are never double-shrunk. Unraced MCA villagers, players and non-MCA entities are never touched;
 * a villager that loses its race has the modifier removed.
 */
public final class RaceHeightLockHandler {
    private RaceHeightLockHandler() {}

    public static final ResourceLocation MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath("tensura_hearthwright", "race_height_lock");
    private static final int INTERVAL = 5;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % INTERVAL != 0) return;
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof LivingEntity living) || living instanceof Player) continue;
                try {
                    apply(living);
                } catch (Throwable ignored) {
                    // Never let height bookkeeping break the server tick.
                }
            }
        }
    }

    /** Applies (or clears) the race height lock on one living entity. Returns the applied SCALE, or 1 if none. */
    public static float apply(LivingEntity living) {
        if (!McaModularAppearanceBridge.isVillagerLike(living)) return 1.0f;
        AttributeInstance scale = living.getAttribute(Attributes.SCALE);
        if (scale == null) return 1.0f;
        if (living instanceof net.conczin.mca.entity.VillagerEntityMCA v && dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels.isAuthoredSkin(v.getSkin())) {
            if (scale.getModifier(MODIFIER_ID) != null) { scale.removeModifier(MODIFIER_ID); living.refreshDimensions(); }
            return 1.0f;
        }

        DescendantTensuraData desc = living.hasData(ModAttachments.DESCENDANT_TENSURA.get())
                ? living.getData(ModAttachments.DESCENDANT_TENSURA.get()) : null;
        AppearanceGenetics app = desc == null ? null : desc.appearance();
        boolean raced = desc != null && desc.seeded() && app != null
                && dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.acceptsForm(app.raceId(),app.humanoidForm());
        if (!raced) {
            if (scale.getModifier(MODIFIER_ID) != null) {
                scale.removeModifier(MODIFIER_ID);
                living.refreshDimensions();
            }
            return 1.0f;
        }

        String subtype = app.subtypeId();
        if (living.hasData(ModAttachments.MODULAR_APPEARANCE.get())) {
            // Dwarves use MCA's real DWARFISM (0.65 vertical / 0.85 horizontal) for the sturdy build;
            // leaving the dwarf lineage removes only race-owned dwarfism (same rules as the editor save).
            ModularAppearanceData md = living.getData(ModAttachments.MODULAR_APPEARANCE.get());
            String dwarfHint = ModularAppearance.dwarf(subtype) ? subtype : raceSubtypeHint(app);
            boolean nowOwned = McaModularAppearanceBridge.reconcileDwarfism(living,
                    ModularAppearance.dwarf(dwarfHint) ? dwarfHint : subtype, md.raceOwnedDwarfism());
            if (nowOwned != md.raceOwnedDwarfism()) {
                living.setData(ModAttachments.MODULAR_APPEARANCE.get(), md.withRaceOwnedDwarfism(nowOwned));
            }
        } else if (ModularAppearance.dwarf(subtype) || !raceSubtypeHint(app).isEmpty()) {
            McaModularAppearanceBridge.reconcileDwarfism(living, "dwarf:stout_humanoid", false);
        }

        boolean dwarfRace = ModularAppearance.dwarf(subtype) || !raceSubtypeHint(app).isEmpty();
        if (!dwarfRace && McaModularAppearanceBridge.hasDwarfism(living) && McaModularAppearanceBridge.clearNaturalDwarfism(living)) {
            LOGGER_INFO(living, app);
        }

        long seed = living.getUUID().getMostSignificantBits() ^ living.getUUID().getLeastSignificantBits();
        float target = RaceHeightLock.resolveRelative(app, desc.motherRaceId(), desc.fatherRaceId(), seed);
        float raw = McaModularAppearanceBridge.rawVerticalScale(living);
        float age = McaModularAppearanceBridge.ageHeightFactor(living);
        float genderBase = McaModularAppearanceBridge.genderScaleFactor(living);
            float s = RaceHeightLock.scaleAttribute(target, raw, age, genderBase);

        // v0.2.0 optional doorway cap (maxTownsfolkScale; 0.0 = uncapped default keeps canonical Giant heights).
        double cap = maxTownsfolkScale();
        float capped = RaceHeightLock.capScale(s, cap);
        if (capped != s) {
            s = capped;
        }

        // v0.2.0 double-scale guard: solve our modifier so the FINAL SCALE equals s even if another
        // mod (e.g. Tensura) added its own SCALE modifier, instead of assuming base 1.0 / no others.
        double amount = solveAmount(scale, s);

        AttributeModifier current = scale.getModifier(MODIFIER_ID);
        if (current == null || Math.abs(current.amount() - amount) > 1.0e-4) {
            if (current != null) scale.removeModifier(MODIFIER_ID);
            if (Math.abs(amount) > 1.0e-4) {
                scale.addTransientModifier(new AttributeModifier(MODIFIER_ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
            living.refreshDimensions();
            if (current == null) {
                dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.info(
                    "[Tensura Hearthwright] Race height lock on {} ({} {}): target {}x human, MCA raw {} age {} dwarfism {} -> SCALE {} (modifier {}, final SCALE {})",
                    living.getName().getString(), app.raceId(), subtype, fmt(target), fmt(raw), fmt(age),
                    McaModularAppearanceBridge.hasDwarfism(living), fmt(s), fmt((float) amount), fmt((float) scale.getValue()));
            }
        }
        return s;
    }

    /** Configured maxTownsfolkScale, or 0.0 (uncapped) when the server config is not loaded yet. */
    public static double maxTownsfolkScale() {
        try {
            var spec = dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.SPEC;
            if (spec != null && spec.isLoaded()) {
                return dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.MAX_TOWNSFOLK_SCALE.get();
            }
        } catch (Throwable ignored) {
        }
        return 0.0;
    }

    /** Modifier amount that makes the final SCALE equal desired, excluding our own modifier from the others. */
    static double solveAmount(AttributeInstance scale, double desired) {
        double sumAdd = 0.0, sumMulBase = 0.0, prodTotal = 1.0;
        for (AttributeModifier m : scale.getModifiers()) {
            if (MODIFIER_ID.equals(m.id())) continue;
            switch (m.operation()) {
                case ADD_VALUE -> sumAdd += m.amount();
                case ADD_MULTIPLIED_BASE -> sumMulBase += m.amount();
                case ADD_MULTIPLIED_TOTAL -> prodTotal *= 1.0 + m.amount();
            }
        }
        return RaceHeightLock.solveModifierAmount(desired, scale.getBaseValue(), sumAdd, sumMulBase, prodTotal);
    }

    private static void LOGGER_INFO(LivingEntity living, AppearanceGenetics app) {
        dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.info(
                "[Tensura Hearthwright] Cleared natural MCA dwarfism on {} ({}) so the race keeps normal proportions",
                living.getName().getString(), app.raceId());
    }

    private static String raceSubtypeHint(AppearanceGenetics app) {
        String r = app.raceId() == null ? "" : app.raceId().toLowerCase(java.util.Locale.ROOT);
        return r.contains("dwarf") ? "dwarf:stout_humanoid" : "";
    }

    private static String fmt(float f) {
        return String.format(java.util.Locale.ROOT, "%.3f", f);
    }
}
