package dev.yucktheslime.tensurahearthwright.compat;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * v0.6.3 common-safe, reflection-friendly interop contract for the unified spring-damper body physics.
 *
 * A Trade Of Immersion (or any add-on) can soft-detect Hearthwright at runtime without a compile dependency:
 * <pre>
 *   Class<?> c = Class.forName("dev.yucktheslime.tensurahearthwright.compat.UnifiedPhysicsCompat");
 *   boolean active = (Boolean) c.getMethod("isUnifiedPhysicsActive").invoke(null);
 *   boolean toiCovered = (Boolean) c.getMethod("isModeCovered", String.class).invoke(null, "toi");
 *   String provider = (String) c.getMethod("getPhysicsProviderId").invoke(null);
 * </pre>
 * If {@code isModeCovered("toi")} is true, TOI should defer its own body physics so it is never double-applied.
 * Contains no client-only types, so it is safe on a dedicated server.
 *
 * <p>v0.6.7 bridge alignment: also exposes the versioned API v1 contract that the staged
 * {@code ToiHearthwrightPhysicsLink} (v0.6.3 unified-physics handoff) reflects on:
 * {@code apiVersion()}, {@code registerToiAdapter(int)}, {@code shouldSuppressToiLegacy()},
 * {@code owner(Object)}, {@code bodyMode(Object)}, {@code sample(Object, String, float, float)},
 * {@code deformFitted(float, float, float, float[])}. All v1 signatures use JDK types only.
 * The three v0.6.6 probe methods above are unchanged.
 */
public final class UnifiedPhysicsCompat {
    public static final String PROVIDER_HEARTHWRIGHT = "tensura_hearthwright";
    public static final String PROVIDER_MCABP = "mcabp";
    public static final String PROVIDER_NONE = "none";

    /** Versioned TOI adapter contract implemented alongside the v0.6.6 probe API. */
    public static final int API_VERSION = 1;

    private static volatile boolean toiAdapterRegistered;

    private UnifiedPhysicsCompat() {}

    /** True when Hearthwright's unified physics is enabled and not deferred to an external physics mod. */
    public static boolean isUnifiedPhysicsActive() {
        return settings().enabled() && !(settings().defer() && ModCompat.isMcaBodyPhysicsLoaded())
                && (settings().og() || settings().toi() || settings().hw());
    }

    /**
     * True when unified physics is active AND the given body mode is covered.
     * Accepted names (case-insensitive): "og_mca"/"og mca"/"mca", "toi"/"trade_of_immersion", "hearthwright"/"hw".
     */
    public static boolean isModeCovered(String modeName) {
        if (!isUnifiedPhysicsActive() || modeName == null) return false;
        String m = modeName.trim().toLowerCase(java.util.Locale.ROOT).replace(' ', '_').replace('-', '_');
        S s = settings();
        return switch (m) {
            case "og_mca", "ogmca", "og", "mca", "original_mca" -> s.og();
            case "toi", "trade_of_immersion", "tradeofimmersion", "mcabodyshapes" -> s.toi();
            case "hearthwright", "hw" -> s.hw();
            default -> false;
        };
    }

    /** "tensura_hearthwright" when Hearthwright owns unified physics, "mcabp" when deferred to mcabp, otherwise "none". */
    public static String getPhysicsProviderId() {
        if (isUnifiedPhysicsActive()) return PROVIDER_HEARTHWRIGHT;
        if (settings().enabled() && settings().defer() && ModCompat.isMcaBodyPhysicsLoaded()) return PROVIDER_MCABP;
        return PROVIDER_NONE;
    }

    // ------------------------------------------------------------------
    // API v1 (staged ToiHearthwrightPhysicsLink contract), added in v0.6.7
    // ------------------------------------------------------------------

    public static int apiVersion() {
        return API_VERSION;
    }

    /**
     * Handshake from a patched TOI client. Accepted only for contract version 1, on the physical client,
     * and only when TOI is installed. Registration never changes how Hearthwright renders; it only lets
     * {@link #shouldSuppressToiLegacy()} report that the patched TOI agreed to skip its own legacy jiggle.
     */
    public static boolean registerToiAdapter(int version) {
        if (version != API_VERSION || !FMLEnvironment.dist.isClient() || !ModCompat.isToiLoaded()) return false;
        toiAdapterRegistered = true;
        return true;
    }

    /** True once a patched TOI registered. A patched TOI must then skip its legacy physics, even when samples are zero. */
    public static boolean shouldSuppressToiLegacy() {
        return toiAdapterRegistered;
    }

    /** NONE / HEARTHWRIGHT / MCABP / LEGACY_TOI. Querying never transfers ownership. */
    public static String owner(Object entity) {
        if (!FMLEnvironment.dist.isClient()) return "NONE";
        try {
            return Client.owner(entity);
        } catch (Throwable t) {
            return "NONE";
        }
    }

    /** Raw selected body mode: OG_MCA / TRADE_OF_IMMERSION / HEARTHWRIGHT, or NONE when unknown. */
    public static String bodyMode(Object entity) {
        if (!FMLEnvironment.dist.isClient()) return "NONE";
        try {
            return Client.bodyMode(entity);
        } catch (Throwable t) {
            return "NONE";
        }
    }

    /**
     * Independent array in model pixels/degrees: chest x,y,pitch,roll, hip x,y,pitch,roll.
     * Zeros for non-adults, wrong/unknown modes, disabled or uncovered modes, and on a dedicated server.
     * Shares the unified solver's per-frame cached sample, so it never advances a second spring.
     */
    public static float[] sample(Object entity, String mode, float partialTick, float strength) {
        if (!FMLEnvironment.dist.isClient()) return new float[8];
        try {
            return Client.sample(entity, mode, partialTick, strength);
        } catch (Throwable t) {
            return new float[8];
        }
    }

    /**
     * Optional shared vertex deformation for a fitted, covered TOI torso in model pixels
     * (y=0 neck .. y=12 hips, negative z front, positive z rear). Uses offsets from {@link #sample};
     * applies no simulation. Pure math, safe anywhere.
     */
    public static float[] deformFitted(float x, float y, float z, float[] motion) {
        if (motion == null || motion.length != 8) return new float[]{x, y, z};
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)) return new float[]{x, y, z};
        for (float f : motion) if (!Float.isFinite(f)) return new float[]{x, y, z};
        float chest = z < 0 ? bell(y, 0, 3.8f, 8) : 0;
        float hip = z > 0 ? bell(y, 8, 10.5f, 12) : 0;
        float[] p = {x, y, z};
        shift(p, motion, 0, chest, 3.8f);
        shift(p, motion, 4, hip, 10.5f);
        return p;
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    private static float smooth(float x) { x = clamp(x, 0, 1); return x * x * (3 - 2 * x); }

    private static float bell(float y, float a, float m, float b) {
        if (y <= a || y >= b) return 0;
        return smooth(y < m ? (y - a) / (m - a) : (b - y) / (b - m));
    }

    private static void shift(float[] p, float[] m, int i, float w, float pivotY) {
        if (w == 0) return;
        float ox = clamp(m[i], -.75f, .75f), oy = clamp(m[i + 1], -.75f, .75f);
        float pitch = (float) Math.toRadians(clamp(m[i + 2], -3f, 3f));
        float roll = (float) Math.toRadians(clamp(m[i + 3], -3f, 3f));
        float lim = Math.max(Math.abs(ox), Math.abs(oy));
        float x = p[0], y = p[1];
        p[0] += clamp((ox - roll * (y - pivotY) * .18f) * w, -lim, lim);
        p[1] += clamp((oy + roll * x * .12f) * w, -lim, lim);
        p[2] += clamp(pitch * (y - pivotY) * w * .25f, -lim, lim);
    }

    /** Client-only delegate: references client physics classes, so it is only touched after a dist check. */
    private static final class Client {
        private static net.minecraft.world.entity.LivingEntity living(Object o) {
            if (!(o instanceof net.minecraft.world.entity.LivingEntity e) || !e.level().isClientSide) return null;
            if (!net.minecraft.client.Minecraft.getInstance().isSameThread()) return null;
            return e;
        }

        static String bodyMode(Object o) {
            net.minecraft.world.entity.LivingEntity e = living(o);
            if (e == null) return "NONE";
            String m = dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedBodyPhysicsClient.modeOf(e);
            return switch (m) {
                case "og_mca" -> "OG_MCA";
                case "toi" -> "TRADE_OF_IMMERSION";
                case "hearthwright" -> "HEARTHWRIGHT";
                default -> "NONE";
            };
        }

        static String owner(Object o) {
            net.minecraft.world.entity.LivingEntity e = living(o);
            if (e == null) return "NONE";
            if (settings().enabled() && settings().defer() && ModCompat.isMcaBodyPhysicsLoaded()) return "MCABP";
            String mode = dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedBodyPhysicsClient.modeOf(e);
            if ("toi".equals(mode) && ModCompat.isToiLoaded() && !toiAdapterRegistered) return "LEGACY_TOI";
            if (isUnifiedPhysicsActive() && isModeCovered(mode)) return "HEARTHWRIGHT";
            return "NONE";
        }

        static float[] sample(Object o, String mode, float partialTick, float strength) {
            net.minecraft.world.entity.LivingEntity e = living(o);
            if (e == null || mode == null) return new float[8];
            String requested = switch (mode.trim().toUpperCase(java.util.Locale.ROOT)) {
                case "OG_MCA" -> "og_mca";
                case "TRADE_OF_IMMERSION" -> "toi";
                case "HEARTHWRIGHT" -> "hearthwright";
                default -> null;
            };
            if (requested == null) return new float[8];
            if (!requested.equals(dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedBodyPhysicsClient.modeOf(e))) {
                return new float[8];
            }
            if ("toi".equals(requested) && ModCompat.isToiLoaded() && !toiAdapterRegistered) return new float[8];
            float s = Float.isFinite(strength) ? clamp(strength, 0f, 1f) : 0f;
            if (s <= 0f) return new float[8];
            float pt = Float.isFinite(partialTick) ? clamp(partialTick, 0f, 1f) : 0f;
            var out = dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedBodyPhysicsClient.sample(e, s, pt);
            if (out == null || out.isZero()) return new float[8];
            // Same sign convention as the v0.6.6 native draw: chest drops with +vertical (model y grows downward),
            // hip rear flex follows -lowerVertical in depth. Pitch/roll follow the Hearthwright torso bridge ratios.
            float v = out.vertical(), lx = out.lateral(), lv = out.lowerVertical(), llx = out.lowerLateral();
            float[] r = {
                    lx * 0.35f, v * 0.45f, v * 4.5f, lx * 2.5f,
                    llx * 0.25f, -lv * 0.35f, lv * 3.0f, llx * 2.0f
            };
            for (int i = 0; i < 8; i++) {
                if (!Float.isFinite(r[i])) return new float[8];
                float cap = (i % 4) < 2 ? 0.75f : 3f;
                r[i] = clamp(r[i], -cap, cap);
            }
            return r;
        }
    }

    private record S(boolean enabled, boolean og, boolean toi, boolean hw, boolean defer) {}

    private static S settings() {
        try {
            return new S(
                    SuperPatchConfig.UNIFIED_PHYSICS_ENABLED.get(),
                    SuperPatchConfig.UNIFIED_PHYSICS_APPLY_OG_MCA.get(),
                    SuperPatchConfig.UNIFIED_PHYSICS_APPLY_TOI.get(),
                    SuperPatchConfig.UNIFIED_PHYSICS_APPLY_HEARTHWRIGHT.get(),
                    SuperPatchConfig.UNIFIED_PHYSICS_DEFER_IF_EXTERNAL.get());
        } catch (Throwable notLoaded) {
            // Config not loaded (e.g. unit test / early bootstrap): defaults.
            return new S(true, true, true, true, false);
        }
    }
}
