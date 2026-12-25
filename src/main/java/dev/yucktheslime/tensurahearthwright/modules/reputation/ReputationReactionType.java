package dev.yucktheslime.tensurahearthwright.modules.reputation;

import java.util.Locale;
import java.util.Optional;

/**
 * v0.5.0 Canonical Reputation Reaction types & their 7 staged GeckoLib clips
 * (exact durations, loop flags, and asset IDs from REPUTATION_REACTIONS_ADAPTER.json).
 */
public enum ReputationReactionType {
    KNEEL("kneel", ClipId.KNEEL_ENTER, ClipId.KNEEL_LOOP, ClipId.KNEEL_EXIT, 64),
    BOW_DEEP("bow_deep", ClipId.BOW_DEEP, null, null, 0),
    SALUTE_GUARD("salute_guard", ClipId.SALUTE_GUARD, null, null, 0),
    COWER_FEAR("cower_fear", ClipId.COWER_FEAR, null, null, 0),
    WEAPON_PRESENT_LEGEND("weapon_present_legend", ClipId.WEAPON_PRESENT_LEGEND, null, null, 0);

    public static final String ANIMATION_PREFIX = "animation.humanoid_mca.reputation.";
    public static final int IDLE_TO_REACTION_TICKS = 3;
    public static final int REACTION_TO_IDLE_TICKS = 4;

    public enum ClipId {
        KNEEL_ENTER("kneel_enter", 1.20f, 24, false),
        KNEEL_LOOP("kneel_loop", 3.20f, 64, true),
        KNEEL_EXIT("kneel_exit", 1.25f, 25, false),
        BOW_DEEP("bow_deep", 2.00f, 40, false),
        SALUTE_GUARD("salute_guard", 1.65f, 33, false),
        COWER_FEAR("cower_fear", 2.40f, 48, false),
        WEAPON_PRESENT_LEGEND("weapon_present_legend", 2.80f, 56, false);

        private final String key;
        private final float seconds;
        private final int ticks;
        private final boolean loop;

        ClipId(String key, float seconds, int ticks, boolean loop) {
            this.key = key;
            this.seconds = seconds;
            this.ticks = ticks;
            this.loop = loop;
        }

        public String key() { return key; }
        public String assetId() { return ANIMATION_PREFIX + key; }
        public float seconds() { return seconds; }
        public int ticks() { return ticks; }
        public boolean loop() { return loop; }
    }

    private final String id;
    private final ClipId enterClip;
    private final ClipId loopClip;
    private final ClipId exitClip;
    private final int defaultHoldTicks;

    ReputationReactionType(String id, ClipId enterClip, ClipId loopClip, ClipId exitClip, int defaultHoldTicks) {
        this.id = id;
        this.enterClip = enterClip;
        this.loopClip = loopClip;
        this.exitClip = exitClip;
        this.defaultHoldTicks = defaultHoldTicks;
    }

    public String id() { return id; }
    public ClipId enterClip() { return enterClip; }
    public ClipId loopClip() { return loopClip; }
    public ClipId exitClip() { return exitClip; }
    public boolean isSequencedHold() { return loopClip != null && exitClip != null; }
    public int defaultHoldTicks() { return defaultHoldTicks; }

    public int totalDurationTicks(int holdTicks) {
        if (!isSequencedHold()) {
            return enterClip.ticks();
        }
        int effectiveHold = Math.max(0, holdTicks);
        return enterClip.ticks() + effectiveHold + exitClip.ticks();
    }

    public static Optional<ReputationReactionType> byId(String raw) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        return switch (norm) {
            case "kneel", "kneel_enter", "kneel_loop", "sovereign" -> Optional.of(KNEEL);
            case "bow", "bow_deep", "deep_bow", "hero" -> Optional.of(BOW_DEEP);
            case "salute", "salute_guard", "guard" -> Optional.of(SALUTE_GUARD);
            case "cower", "cower_fear", "fear", "dread" -> Optional.of(COWER_FEAR);
            case "weapon", "legend", "weapon_present", "weapon_present_legend", "legendary_weapon_present" ->
                Optional.of(WEAPON_PRESENT_LEGEND);
            default -> Optional.empty();
        };
    }
}
