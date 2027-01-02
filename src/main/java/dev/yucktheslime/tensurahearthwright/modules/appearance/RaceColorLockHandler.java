package dev.yucktheslime.tensurahearthwright.modules.appearance;

import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyData;
import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import dev.yucktheslime.tensurahearthwright.data.AppearanceGenetics;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearance;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearanceData;
import dev.yucktheslime.tensurahearthwright.data.RaceColorLock;
import dev.yucktheslime.tensurahearthwright.network.SyncDescendantTensuraPayload;
import dev.yucktheslime.tensurahearthwright.network.SyncHearthwrightBodyPayload;
import dev.yucktheslime.tensurahearthwright.network.SyncModularAppearancePayload;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side canonical Tensura color lock + live sync polish.
 *
 * Every few ticks, for each loaded living entity carrying descendant_tensura data:
 *  1. Snap AppearanceGenetics skin/hair/eye/accent (and modular fur/horn/feather/scale colors)
 *     into the race's canonical lore palette (union of both lineages for hybrids).
 *  2. For MCA villagers, write MCA's own synced skin/hair/eye dye overrides so MCA's rendered base
 *     skin, hair and eyes match the race palette and the 3D skin-tinted traits. MCA genetics,
 *     hair models, faces, clothing and wardrobe are untouched (ClothingLayer ignores dyes).
 *  3. If descendant, modular appearance or Hearthwright body data changed server-side by any path
 *     (commands, other mods, direct attachment writes), broadcast it to tracking clients right away
 *     so nobody has to walk out of range and back.
 */
public final class RaceColorLockHandler {
    private RaceColorLockHandler() {}

    private static final String SLIME_COLORED = "tensura_hearthwright_slime_colored";
    private static final int INTERVAL = 5;
    private static final Map<UUID, Snapshot> LAST = new HashMap<>();

    private record Snapshot(DescendantTensuraData descendant, ModularAppearanceData modular, HearthwrightBodyData body) {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % INTERVAL != 0) return;
        if (LAST.size() > 20000) LAST.clear();
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof LivingEntity living) || living instanceof Player) continue;
                try {
                    process(living);
                } catch (Throwable ignored) {
                    // Never let appearance bookkeeping break the server tick.
                }
            }
        }
    }

    /** v0.2.0: public single-entity refresh used by adult transitions and /hearthwright refresh-visuals. */
    public static void refreshOne(LivingEntity living) {
        process(living);
    }

    private static void process(LivingEntity living) {
        // v0.6.1 coexistence: IFC-Integrations hybrids / custom MCA villager subclasses stay untouched.
        if (dev.yucktheslime.tensurahearthwright.compat.IfcHybridGuard.shouldLeaveUntouched(living)) return;
        if (living instanceof net.conczin.mca.entity.VillagerEntityMCA v && dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels.isAuthoredSkin(v.getSkin())) return;
        boolean hasDesc = living.hasData(ModAttachments.DESCENDANT_TENSURA.get());
        boolean hasMod = living.hasData(ModAttachments.MODULAR_APPEARANCE.get());
        boolean hasBody = living.hasData(ModAttachments.HEARTHWRIGHT_BODY.get());
        if (!hasDesc && !hasMod && !hasBody) return;

        DescendantTensuraData desc = hasDesc ? living.getData(ModAttachments.DESCENDANT_TENSURA.get()) : null;
        AppearanceGenetics app = desc == null ? null : desc.appearance();
        boolean raced = desc != null && desc.seeded() && app != null
                && dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.acceptsForm(app.raceId(),app.humanoidForm());

        if (raced) {
            AppearanceGenetics locked = RaceColorLock.lock(app);
            if (locked != app) {
                desc = desc.withAppearance(locked);
                living.setData(ModAttachments.DESCENDANT_TENSURA.get(), desc);
                app = locked;
            }
            if (hasMod) {
                ModularAppearanceData md = living.getData(ModAttachments.MODULAR_APPEARANCE.get());
                ModularAppearance lm = RaceColorLock.lockModular(md.appearance(), app);
                if (lm != md.appearance()) {
                    living.setData(ModAttachments.MODULAR_APPEARANCE.get(), md.withAppearance(lm));
                }
            }
            if (McaModularAppearanceBridge.isVillagerLike(living)) {
                int skin = compensateSkin(app.skinColorRgb(), McaModularAppearanceBridge.skinPath(living));
                boolean ownHair = RaceColorLock.keepsMcaHair(app);
                if (ownHair && RaceColorLock.isOldSlimeHair(c -> compensate(c, HAIR_BASE), McaModularAppearanceBridge.hairDye(living))) {
                    McaModularAppearanceBridge.clearHairDye(living); // undo the blue/silver dye older versions forced on slimes
                }
                Integer hair = ownHair ? null : Integer.valueOf(compensate(app.hairColorRgb(), HAIR_BASE));
                if (ownHair && !living.getPersistentData().getBoolean(SLIME_COLORED)) {
                    // Once per slime: a color from Tensura, unless someone already dyed it. After that the MCA editor and dyes decide.
                    living.getPersistentData().putBoolean(SLIME_COLORED, true);
                    if ((McaModularAppearanceBridge.hairDye(living) & 0xFFFFFF) == 0) hair = compensate(RaceColorLock.tensuraSlime(living.getUUID()), HAIR_BASE);
                }
                // Cultivation eye styles/colors are freely editable using MCA's native dye and brightness controls.
                Integer eye = dev.yucktheslime.tensurahearthwright.data.CultivationEyeEffects.supports(app.raceId(),app.humanoidForm())
                    ? null : Integer.valueOf(app.eyeColorRgb());
                if (McaModularAppearanceBridge.applyRaceLockDyes(living, skin, hair, eye)) {
                    dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.info(
                        "[Tensura Hearthwright] Race color lock on {} ({} {}): skin #{} hair #{} eyes #{} -> MCA dyes skin #{} hair #{} eyes #{}",
                        living.getName().getString(), app.raceId(), app.subtypeId(),
                        String.format("%06X", app.skinColorRgb()), String.format("%06X", app.hairColorRgb()), String.format("%06X", app.eyeColorRgb()),
                        String.format("%06X", skin), hair == null ? "own" : String.format("%06X", hair), String.format("%06X", app.eyeColorRgb()));
                }
            }
        }

        if (hasMod) {
            // Gender beard gate: female / neutral MCA villagers never keep a beard trait.
            ModularAppearanceData md = living.getData(ModAttachments.MODULAR_APPEARANCE.get());
            ModularAppearanceData gated = ModularAppearanceData.enforceBeardGender(living, md);
            if (gated != md) {
                living.setData(ModAttachments.MODULAR_APPEARANCE.get(), gated);
            }
        }

        // Live sync polish: broadcast any server-side change to tracking clients immediately.
        Snapshot now = new Snapshot(
                hasDesc ? living.getData(ModAttachments.DESCENDANT_TENSURA.get()) : null,
                living.hasData(ModAttachments.MODULAR_APPEARANCE.get()) ? living.getData(ModAttachments.MODULAR_APPEARANCE.get()) : null,
                living.hasData(ModAttachments.HEARTHWRIGHT_BODY.get()) ? living.getData(ModAttachments.HEARTHWRIGHT_BODY.get()) : null);
        Snapshot prev = LAST.put(living.getUUID(), now);
        if (prev == null) {
            // First sight: tracking sync already covers viewers; still push descendants so late writes show.
            if (now.descendant() != null) SyncDescendantTensuraPayload.broadcast(living);
            return;
        }
        if (now.descendant() != null && !now.descendant().equals(prev.descendant())) {
            SyncDescendantTensuraPayload.broadcast(living);
        }
        if (now.modular() != null && !now.modular().equals(prev.modular())) {
            send(living, new SyncModularAppearancePayload(living.getId(), now.modular()));
        }
        if (now.body() != null && !now.body().equals(prev.body())) {
            send(living, new SyncHearthwrightBodyPayload(living.getId(), now.body()));
        }
    }

    private static void send(LivingEntity living, net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        try {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(living, payload);
        } catch (Throwable ignored) {
        }
    }

    // MCA multiplies its light base skin/hair textures by the dye color. Divide the target by the
    // average base texel so the rendered result lands on the canonical color instead of darker.
    private static final int[] SKIN_BASE_DEFAULT = {238, 215, 201};
    private static final int[] SKIN_BASE_CLASSIC = {230, 230, 230};
    private static final int[] HAIR_BASE = {215, 215, 215};

    static int compensateSkin(int target, String skinPath) {
        int[] base = skinPath != null && skinPath.contains("classic") ? SKIN_BASE_CLASSIC : SKIN_BASE_DEFAULT;
        return compensate(target, base);
    }

    static int compensate(int target, int[] base) {
        int out = 0;
        for (int i = 0; i < 3; i++) {
            int shift = 16 - 8 * i;
            int t = (target >> shift) & 255;
            int v = Math.min(255, Math.round(t * 255f / base[i]));
            out |= v << shift;
        }
        return out;
    }
}
