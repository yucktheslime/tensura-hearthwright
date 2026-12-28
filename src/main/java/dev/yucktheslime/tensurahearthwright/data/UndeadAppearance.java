package dev.yucktheslime.tensurahearthwright.data;

import java.util.Set;

/** Explicit race ids: no substring match that could accidentally turn an unrelated race undead. */
public final class UndeadAppearance {
    private UndeadAppearance() {}

    public enum Kind { NOT_UNDEAD, SKELETON, HEADLESS, ZOMBIE }

    private static final Set<String> SKELETAL = Set.of(
        "tensura:wight", "tensura:wight_king", "tensura:spirit_skeleton", "tensura:divine_skeleton",
        "ascension:undead_skeleton", "ascension:skeleton_warrior", "ascension:death_knight",
        "ascension:mage_skeleton"
    );
    private static final Set<String> HEADLESS = Set.of("ascension:dullahan", "ascension:dark_lord_dullahan");

    public static Kind kind(String raceId) {
        if (raceId == null) return Kind.NOT_UNDEAD;
        if (SKELETAL.contains(raceId)) return Kind.SKELETON;
        if (HEADLESS.contains(raceId)) return Kind.HEADLESS;
        if ("ascension:zombie".equals(raceId) || "tensura:zombie".equals(raceId)) return Kind.ZOMBIE;
        return Kind.NOT_UNDEAD;
    }

    public static boolean skeletal(Kind kind) { return kind == Kind.SKELETON || kind == Kind.HEADLESS; }

    private static final Set<String> HUMAN_LICHES = Set.of(
        "ascension:elder_lich", "ascension:lich", "ascension:lich_king"
    );
    public static boolean lich(String raceId) {
        return raceId != null && HUMAN_LICHES.contains(raceId);
    }
    public static boolean nativeAnatomy(String raceId) {
        return kind(raceId) != Kind.NOT_UNDEAD || lich(raceId);
    }

    /** Only visual layers, never inventory/real armor. Preserve the choice in saved MCA data. */
    public static boolean hideCosmeticClothes(Kind kind) { return skeletal(kind); }

    /** Bare bones should not have opaque cosmetic shells; liches must retain a plain human face.
     * Native MCA skin, face, hair, clothing and actual equipment render separately. */
    public static boolean visibleModularSlot(String raceId, String slot) {
        if (skeletal(kind(raceId))) return false;
        if (lich(raceId)) return "hair".equals(slot);
        return true;
    }

    /** Retain a subtle inherited color undertone without turning the bones into human-colored flesh. */
    public static int boneTint(int skinRgb) {
        int color = 0xff000000;
        int base = 0xe6dfcb;
        for (int shift : new int[]{16, 8, 0}) {
            int ivory = (base >>> shift) & 255;
            int gene = (skinRgb >>> shift) & 255;
            color |= ((ivory * 4 + gene + 2) / 5) << shift;
        }
        return color;
    }
}
