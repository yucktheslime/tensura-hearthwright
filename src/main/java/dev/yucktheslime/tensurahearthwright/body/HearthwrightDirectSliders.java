package dev.yucktheslime.tensurahearthwright.body;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Direct saved per-character controls (1..500 integer range for every shape axis).
 * Proportional multiplier scale:
 *   1   = 0.0x (baseline)
 *   100 = 1.0x (default)
 *   200 = 2.0x
 *   250 = 2.5x
 *   500 = 5.0x
 *
 * Thigh/leg link defaults to 100%; global proportion link defaults to 0%.
 * No named preset selector.
 */
public final class HearthwrightDirectSliders {
    public static final int MIN = 1, DEFAULT_VALUE = 100, MAX = 500, VERSION = 4;

    public enum Axis {
        BUILD, CURVES, WAIST, HIP_WIDTH, UPPER_VOLUME, UPPER_ANGLE,
        CHEST_SIZE, EXTENDED_FIT, HIP_DEPTH, THIGH_FULLNESS, UPPER_FRONT_WIDTH, LEG_FULLNESS
    }

    private final EnumMap<Axis, Integer> values;
    private final int linkPercent;
    private final int legLinkPercent;

    private HearthwrightDirectSliders(Map<Axis, Integer> inputs, int linkPercent, int legLinkPercent) {
        values = new EnumMap<>(Axis.class);
        for (var axis : Axis.values()) {
            int fallback = (axis == Axis.EXTENDED_FIT) ? MIN : DEFAULT_VALUE;
            values.put(axis, clamp(inputs.getOrDefault(axis, fallback)));
        }
        this.linkPercent = Math.max(0, Math.min(100, linkPercent));
        this.legLinkPercent = Math.max(0, Math.min(100, legLinkPercent));
    }

    public static int clamp(int x) {
        return Math.max(MIN, Math.min(MAX, x));
    }

    /**
     * Exact proportional multiplier:
     *   1   -> 0.0f
     *   100 -> 1.0f
     *   200 -> 2.0f
     *   250 -> 2.5f
     *   500 -> 5.0f
     */
    public static float multiplier(int x) {
        int c = clamp(x);
        if (c <= MIN) return 0f;
        if (c <= DEFAULT_VALUE) return (c - MIN) / (float) (DEFAULT_VALUE - MIN);
        return c / 100f;
    }

    /** Retained alias for callers expecting normalized; returns the proportional multiplier 0.0..5.0. */
    public static float normalized(int x) {
        return multiplier(x);
    }

    public static int quantize(float mult) {
        if (!Float.isFinite(mult) || mult <= 0f) return MIN;
        if (mult <= 1f) return clamp(MIN + Math.round(mult * (DEFAULT_VALUE - MIN)));
        return clamp(Math.round(mult * 100f));
    }

    public int get(Axis axis) {
        return values.get(axis);
    }

    public int linkPercent() {
        return linkPercent;
    }

    public int legLinkPercent() {
        return legLinkPercent;
    }

    public HearthwrightDirectSliders withLink(int percent) {
        return new HearthwrightDirectSliders(values, percent, legLinkPercent);
    }

    public HearthwrightDirectSliders withLegLink(int percent) {
        return new HearthwrightDirectSliders(values, linkPercent, percent);
    }

    public static HearthwrightDirectSliders fromProfile(HearthwrightBodyProfile p, int linkPercent) {
        return fromProfile(p, linkPercent, 100);
    }

    public static HearthwrightDirectSliders fromProfile(HearthwrightBodyProfile p, int linkPercent, int legLinkPercent) {
        var a = new EnumMap<Axis, Integer>(Axis.class);
        float[] v = {
                p.build(), p.curves(), p.waist(), p.hips(), p.upperVolume(), p.upperAngle(),
                p.chestSize(), p.extendedUpperVolume(), p.hipDepth(), p.thighFullness(),
                p.upperFrontWidth(), p.legFullness()
        };
        for (var axis : Axis.values()) {
            a.put(axis, quantize(v[axis.ordinal()]));
        }
        return new HearthwrightDirectSliders(a, linkPercent, legLinkPercent);
    }

    public static HearthwrightDirectSliders initial() {
        return fromProfile(HearthwrightBodyProfile.DEFAULT, 0, 100);
    }

    public static HearthwrightDirectSliders ofRaw(int[] raw12, int linkPercent, int legLinkPercent) {
        var a = new EnumMap<Axis, Integer>(Axis.class);
        Axis[] axes = Axis.values();
        for (int i = 0; i < axes.length; i++) {
            int fallback = (axes[i] == Axis.EXTENDED_FIT) ? MIN : DEFAULT_VALUE;
            int val = (raw12 != null && i < raw12.length) ? raw12[i] : fallback;
            a.put(axes[i], clamp(val));
        }
        return new HearthwrightDirectSliders(a, linkPercent, legLinkPercent);
    }

    public int[] toRawArray() {
        Axis[] axes = Axis.values();
        int[] out = new int[axes.length];
        for (int i = 0; i < axes.length; i++) {
            out[i] = get(axes[i]);
        }
        return out;
    }

    private static boolean linked(Axis a) {
        return switch (a) {
            case BUILD, CURVES, HIP_WIDTH, UPPER_VOLUME, HIP_DEPTH, THIGH_FULLNESS, LEG_FULLNESS -> true;
            default -> false;
        };
    }

    public HearthwrightDirectSliders set(Axis axis, int value) {
        if (axis == null) return this;
        var a = new EnumMap<>(values);
        int requested = clamp(value);
        int d = requested - get(axis);
        a.put(axis, requested);
        for (var other : Axis.values()) {
            if (other != axis) {
                int coupling = linkPercent != 0 && linked(axis) && linked(other) ? linkPercent : 0;
                if ((axis == Axis.THIGH_FULLNESS && other == Axis.LEG_FULLNESS)
                        || (axis == Axis.LEG_FULLNESS && other == Axis.THIGH_FULLNESS)) {
                    coupling = Math.max(coupling, legLinkPercent);
                }
                if (coupling != 0) {
                    a.put(other, clamp(get(other) + Math.round(d * coupling / 100f)));
                }
            }
        }
        return new HearthwrightDirectSliders(a, linkPercent, legLinkPercent);
    }

    public HearthwrightBodyProfile profile() {
        return new HearthwrightBodyProfile(
                multiplier(get(Axis.BUILD)),
                multiplier(get(Axis.CURVES)),
                multiplier(get(Axis.WAIST)),
                multiplier(get(Axis.HIP_WIDTH)),
                multiplier(get(Axis.UPPER_VOLUME)),
                multiplier(get(Axis.UPPER_ANGLE)),
                multiplier(get(Axis.CHEST_SIZE)),
                multiplier(get(Axis.EXTENDED_FIT)),
                multiplier(get(Axis.HIP_DEPTH)),
                multiplier(get(Axis.THIGH_FULLNESS)),
                multiplier(get(Axis.UPPER_FRONT_WIDTH)),
                multiplier(get(Axis.LEG_FULLNESS))
        );
    }

    public HearthwrightMorphState.Resolved build(float motion, HearthwrightMorphState.OutfitFit outfit) {
        var p = profile();
        return new HearthwrightMorphState(p, p, .5f, motion, outfit).build();
    }

    public Map<String, Object> encode() {
        var m = new LinkedHashMap<String, Object>();
        m.put("schema", VERSION);
        m.put("linkPercent", linkPercent);
        m.put("legLinkPercent", legLinkPercent);
        for (var axis : Axis.values()) {
            m.put(axis.name(), get(axis));
        }
        return Map.copyOf(m);
    }

    public static HearthwrightDirectSliders decode(Map<?, ?> m) {
        if (m == null || m.isEmpty()) return initial();
        if (!(m.get("schema") instanceof Number n)) {
            throw new IllegalArgumentException("Unsupported direct slider schema");
        }
        int schema = n.intValue();
        if (schema < 1 || schema > VERSION) {
            throw new IllegalArgumentException("Unsupported direct slider schema: " + schema);
        }
        var v = new EnumMap<Axis, Integer>(Axis.class);
        for (var a : Axis.values()) {
            Object x = m.get(a.name());
            if (x instanceof Number t && Double.isFinite(t.doubleValue())) {
                double raw = t.doubleValue();
                if (schema == 1) {
                    // Legacy v1 (1..250) maps proportionally into 1..250 (1x..2.5x)
                    raw = Math.max(1.0, Math.min(250.0, raw));
                }
                v.put(a, clamp((int) Math.max(MIN, Math.min(MAX, Math.rint(raw)))));
            } else if (a == Axis.LEG_FULLNESS && v.containsKey(Axis.THIGH_FULLNESS)) {
                v.put(a, v.get(Axis.THIGH_FULLNESS));
            } else {
                v.put(a, initial().get(a));
            }
        }
        int l = m.get("linkPercent") instanceof Number p && Double.isFinite(p.doubleValue())
                ? (int) Math.max(0, Math.min(100, p.doubleValue())) : 0;
        int leg = m.get("legLinkPercent") instanceof Number d && Double.isFinite(d.doubleValue())
                ? (int) Math.max(0, Math.min(100, d.doubleValue())) : 100;
        return new HearthwrightDirectSliders(v, l, leg);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HearthwrightDirectSliders other)) return false;
        return linkPercent == other.linkPercent
                && legLinkPercent == other.legLinkPercent
                && values.equals(other.values);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(values, linkPercent, legLinkPercent);
    }
}
