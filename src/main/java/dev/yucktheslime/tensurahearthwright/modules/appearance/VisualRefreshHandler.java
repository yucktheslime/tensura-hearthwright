package dev.yucktheslime.tensurahearthwright.modules.appearance;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyData;
import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.data.AppearanceGenetics;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearance;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearanceData;
import dev.yucktheslime.tensurahearthwright.data.ModularTraitCatalog;
import dev.yucktheslime.tensurahearthwright.network.SyncDescendantTensuraPayload;
import dev.yucktheslime.tensurahearthwright.network.SyncHearthwrightBodyPayload;
import dev.yucktheslime.tensurahearthwright.network.SyncModularAppearancePayload;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * v0.2.0 hardening:
 * <ul>
 *   <li>Child/teen -&gt; adult transition broadcast: when a raced MCA villager becomes ADULT, re-run the race
 *       colour lock, height lock and adult-male Dwarf beard gate, then immediately resend
 *       DescendantTensuraData, ModularAppearanceData and HearthwrightBodyData (V18 sliders) to every tracking
 *       client, so nobody keeps stale colours, sliders or a missing adult beard until relog.</li>
 *   <li>One-time coming-of-age moment (subtle happy-villager puff + sparkle + gentle chime) the first time a
 *       raced MCA villager reaches adulthood and unlocks an adult-only trait. Guarded by the persistent
 *       {@code comingOfAgePlayed} flag on DescendantTensuraData.</li>
 *   <li>Upgrade-safe schema migration of legacy DescendantTensuraData on first sight.</li>
 *   <li>{@code /hearthwright refresh-visuals} support ({@link #refreshLevel(ServerLevel)}).</li>
 * </ul>
 * Only touches our own attachments, MCA dye overrides and the SCALE attribute; never MCA family trees or relationships.
 */
public final class VisualRefreshHandler {
    private VisualRefreshHandler() {}

    private static final int INTERVAL = 5;
    private static final Map<UUID, Boolean> LAST_ADULT = new HashMap<>();

    public record RefreshReport(int villagers, int migrated, int resynced) {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % INTERVAL != 0) return;
        if (LAST_ADULT.size() > 20000) LAST_ADULT.clear();
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof LivingEntity living) || living instanceof Player) continue;
                if (!McaModularAppearanceBridge.isVillagerLike(living)) continue;
                try {
                    tickVillager(level, living);
                } catch (Throwable ignored) {
                    // Never let visual bookkeeping break the server tick.
                }
            }
        }
    }

    private static void tickVillager(ServerLevel level, LivingEntity living) {
        if (!living.hasData(ModAttachments.DESCENDANT_TENSURA.get())) {
            LAST_ADULT.remove(living.getUUID());
            return;
        }
        DescendantTensuraData desc = living.getData(ModAttachments.DESCENDANT_TENSURA.get());
        if (desc.needsMigration()) {
            desc = desc.migrateIfNeeded();
            living.setData(ModAttachments.DESCENDANT_TENSURA.get(), desc);
        }
        boolean adult = McaModularAppearanceBridge.adult(living);
        Boolean prev = LAST_ADULT.put(living.getUUID(), adult);
        if (prev != null && !prev && adult) {
            onBecameAdult(level, living);
        }
    }

    /** Runs on the tick a raced MCA villager transitions from baby/toddler/child/teen to ADULT. */
    static void onBecameAdult(ServerLevel level, LivingEntity living) {
        DescendantTensuraData desc = living.getData(ModAttachments.DESCENDANT_TENSURA.get());
        if (!desc.seeded()) return;

        // Re-apply locks so adult values are authoritative before the resync.
        RaceColorLockHandler.refreshOne(living);
        RaceHeightLockHandler.apply(living);
        enforceBeard(living);

        broadcastAll(living);
        TensuraHearthwrightMod.LOGGER.info(
                "[Tensura Hearthwright] Adult transition on {} ({} {}): re-applied colour/height/beard locks and resynced descendant, modular appearance and body data to tracking clients",
                living.getName().getString(), desc.appearance().raceId(), desc.appearance().subtypeId());

        maybeComingOfAge(level, living);
    }

    static void enforceBeard(LivingEntity living) {
        if (!living.hasData(ModAttachments.MODULAR_APPEARANCE.get())) return;
        ModularAppearanceData md = living.getData(ModAttachments.MODULAR_APPEARANCE.get());
        ModularAppearanceData gated = ModularAppearanceData.enforceBeardGender(living, md);
        if (gated != md) living.setData(ModAttachments.MODULAR_APPEARANCE.get(), gated);
    }

    /** Sends DescendantTensuraData, ModularAppearanceData and HearthwrightBodyData to tracking players (and self). */
    public static void broadcastAll(LivingEntity living) {
        if (living == null || living.level().isClientSide) return;
        try {
            if (living.hasData(ModAttachments.DESCENDANT_TENSURA.get())) {
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(living, new SyncDescendantTensuraPayload(
                        living.getId(), living.getData(ModAttachments.DESCENDANT_TENSURA.get())));
            }
            if (living.hasData(ModAttachments.MODULAR_APPEARANCE.get())) {
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(living, new SyncModularAppearancePayload(
                        living.getId(), living.getData(ModAttachments.MODULAR_APPEARANCE.get())));
            }
            if (living.hasData(ModAttachments.HEARTHWRIGHT_BODY.get())) {
                HearthwrightBodyData body = living.getData(ModAttachments.HEARTHWRIGHT_BODY.get());
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(living, new SyncHearthwrightBodyPayload(living.getId(), body));
            }
        } catch (Throwable ignored) {
            // No client able to receive (e.g. worldgen); StartTracking covers later viewers.
        }
    }

    // ------------------------------------------------------------------ coming of age

    static void maybeComingOfAge(ServerLevel level, LivingEntity living) {
        DescendantTensuraData desc = living.getData(ModAttachments.DESCENDANT_TENSURA.get());
        List<String> unlocked = adultOnlyTraitsUnlocked(living, desc);
        if (!shouldPlayComingOfAge(desc.seeded(), true, desc.comingOfAgePlayed(), !unlocked.isEmpty())) return;
        // Persist the one-time flag BEFORE playing so a reload can never replay it.
        living.setData(ModAttachments.DESCENDANT_TENSURA.get(), desc.withComingOfAgePlayed(true));
        boolean enabled = true;
        try {
            if (SuperPatchConfig.SPEC.isLoaded()) enabled = SuperPatchConfig.COMING_OF_AGE_EFFECT_ENABLED.get();
        } catch (Throwable ignored) {
        }
        if (enabled) playComingOfAgeEffect(level, living);
        TensuraHearthwrightMod.LOGGER.info(
                "[Tensura Hearthwright] Coming-of-age moment for {} ({} {}): unlocked adult trait(s) {} effectPlayed={} (one-time flag saved)",
                living.getName().getString(), desc.appearance().raceId(), desc.appearance().subtypeId(), unlocked, enabled);
    }

    /** Pure decision rule (unit-testable): raced, just became adult, not played before, and an adult-only trait unlocked. */
    public static boolean shouldPlayComingOfAge(boolean raced, boolean becameAdult, boolean alreadyPlayed, boolean unlocksAdultTrait) {
        return raced && becameAdult && !alreadyPlayed && unlocksAdultTrait;
    }

    /** Adult-only traits this villager shows as an adult: adult-male beard, horns, wings. */
    public static List<String> adultOnlyTraitsUnlocked(LivingEntity living, DescendantTensuraData desc) {
        AppearanceGenetics app = desc.appearance();
        ModularAppearance modular;
        if (living.hasData(ModAttachments.MODULAR_APPEARANCE.get())
                && living.getData(ModAttachments.MODULAR_APPEARANCE.get()).seeded()) {
            modular = living.getData(ModAttachments.MODULAR_APPEARANCE.get()).appearance();
        } else {
            long seed = living.getUUID().getMostSignificantBits() ^ living.getUUID().getLeastSignificantBits();
            modular = ModularAppearance.defaults(app.raceId(), app.subtypeId(), app.secondarySubtypeId(),
                    app.humanoidForm(), seed, app.hairColorRgb(), app.accentColorRgb());
        }
        List<String> adultIds = ModularTraitCatalog.resolve(app.raceId(), app.subtypeId(), app.secondarySubtypeId(),
                app.humanoidForm(), true, modular.selected(), modular.nativeHair(), modular.nativeHairId());
        return adultOnlyTraits(adultIds, McaModularAppearanceBridge.allowsBeard(living));
    }

    /** Pure filter (unit-testable) over resolved adult trait ids. */
    public static List<String> adultOnlyTraits(List<String> adultResolvedIds, boolean allowBeard) {
        List<String> out = new ArrayList<>();
        for (String id : adultResolvedIds) {
            if (id == null || id.equals("none")) continue;
            String slot = ModularTraitCatalog.slot(id);
            String low = id.toLowerCase(Locale.ROOT);
            if (slot.equals("beard") || low.startsWith("beard")) {
                if (allowBeard) out.add(id);
            } else if (slot.equals("horns") || slot.equals("wings") || low.startsWith("horns_") || low.startsWith("wings_")) {
                out.add(id);
            }
        }
        return out;
    }

    static void playComingOfAgeEffect(ServerLevel level, LivingEntity living) {
        double x = living.getX(), y = living.getY() + living.getBbHeight() * 0.6, z = living.getZ();
        double r = Math.max(0.3, living.getBbWidth() * 0.6);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z, 12, r, living.getBbHeight() * 0.3, r, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, x, y + living.getBbHeight() * 0.3, z, 6, r * 0.6, 0.25, r * 0.6, 0.01);
        level.playSound(null, living.getX(), living.getY(), living.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.6f, 1.3f);
    }

    // ------------------------------------------------------------------ /hearthwright refresh-visuals

    /** Re-applies colour lock, height lock, beard gate, schema migration and client resync to loaded MCA villagers. */
    public static RefreshReport refreshLevel(ServerLevel level) {
        int villagers = 0, migrated = 0, resynced = 0;
        for (Entity entity : level.getAllEntities()) {
            if (!(entity instanceof LivingEntity living) || living instanceof Player) continue;
            if (!McaModularAppearanceBridge.isVillagerLike(living)) continue;
            boolean ours = living.hasData(ModAttachments.DESCENDANT_TENSURA.get())
                    || living.hasData(ModAttachments.MODULAR_APPEARANCE.get())
                    || living.hasData(ModAttachments.HEARTHWRIGHT_BODY.get());
            if (!ours) continue;
            try {
                villagers++;
                if (living.hasData(ModAttachments.DESCENDANT_TENSURA.get())) {
                    DescendantTensuraData d = living.getData(ModAttachments.DESCENDANT_TENSURA.get());
                    if (d.needsMigration()) {
                        living.setData(ModAttachments.DESCENDANT_TENSURA.get(), d.migrateIfNeeded());
                        migrated++;
                    }
                }
                RaceColorLockHandler.refreshOne(living);
                RaceHeightLockHandler.apply(living);
                enforceBeard(living);
                broadcastAll(living);
                LAST_ADULT.put(living.getUUID(), McaModularAppearanceBridge.adult(living));
                resynced++;
            } catch (Throwable t) {
                TensuraHearthwrightMod.LOGGER.warn("[Tensura Hearthwright] refresh-visuals failed on {}: {}", living, t.toString());
            }
        }
        return new RefreshReport(villagers, migrated, resynced);
    }
}
