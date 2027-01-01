package dev.yucktheslime.tensurahearthwright.modules.weapons;

import java.util.UUID;

/** Canonical generation and custody decisions; no inventory absence is evidence of loss. */
public final class LegendRecoveryPolicy {
    private LegendRecoveryPolicy() {}
    public static final UUID LEGACY = new UUID(0,0);
    public static boolean current(UUID expected,UUID actual,boolean lost) {
        return !lost && expected.equals(actual);
    }
    public static boolean mayRecall(UUID custody,UUID claimant,boolean legacyOwnerMatch,boolean operatorLegacy,boolean held,boolean ownerBound) {
        if(!held||ownerBound||claimant==null||LEGACY.equals(claimant))return false;
        // Null means legacy metadata absent. ZERO is explicitly NPC-held, not legacy.
        return custody==null ? legacyOwnerMatch||operatorLegacy : custody.equals(claimant);
    }
    public static boolean nameMatch(String profile,String original,String last) {
        return profile!=null&&!profile.isBlank()&&profile.equalsIgnoreCase(original)&&profile.equalsIgnoreCase(last);
    }
}
