package dev.yucktheslime.tensurahearthwright.modules.boss;

/**
 * Tactical boss actions mapped 1:1 to approved v0.4.0 GeckoLib animation clips and spell-circle modes.
 */
public enum BossAction {
    BITE_LUNGE("bite_lunge", 30, 0, 20, false, false, null),
    CLAW_SWIPE("claw_swipe_left", 28, 0, 18, false, false, null),
    TAIL_WHIP_GUARD_BREAK("tail_whip", 55, 8, 24, false, false, null),
    WING_BUFFET("wing_buffet", 65, 12, 26, false, false, null),
    AIR_VORTEX_DOWNDRAFT("wing_buffet", 80, 22, 34, false, false, "BODY_ULTIMATE"),
    SEISMIC_SLAM("magic_cast_aoe", 90, 20, 34, false, false, "GROUND_TRANSFORM"),
    FEINT_BITE_TO_BREATH("breath_charge", 85, 22, 38, false, false, "MOUTH_BREATH"),
    BREATH_SWEEP("breath_loop", 95, 25, 45, false, false, "MOUTH_BREATH"),
    TAKEOFF_REPOSITION("takeoff", 100, 15, 28, true, false, null),
    AERIAL_DIVE_SWOOP("dive_swoop", 85, 18, 36, true, true, "MOUTH_BREATH"),
    BANKED_STRAFE("bank_left", 75, 20, 34, true, true, "MOUTH_BREATH"),
    MAGIC_CIRCLE_BARRAGE("magic_cast_aoe", 110, 35, 44, false, false, "BODY_ULTIMATE"),
    ULTIMATE_ROAR_CAST("ultimate_roar_cast", 180, 55, 60, false, false, "BODY_ULTIMATE"),
    FOCUSED_BREATH_RAY("breath_charge", 80, 28, 34, false, false, "MOUTH_BREATH"),
    STARDUST_NOVA_CAST("ultimate_roar_cast", 240, 85, 52, true, false, "BODY_ULTIMATE");

    private final String clipSuffix;
    private final int cooldownTicks;
    private final double manaCost;
    private final int durationTicks;
    private final boolean requiresPhase2OrHigher;
    private final boolean aerialPreferred;
    private final String spellCircleAnchor;

    BossAction(String clipSuffix, int cooldownTicks, double manaCost, int durationTicks,
               boolean requiresPhase2OrHigher, boolean aerialPreferred, String spellCircleAnchor) {
        this.clipSuffix = clipSuffix;
        this.cooldownTicks = cooldownTicks;
        this.manaCost = manaCost;
        this.durationTicks = durationTicks;
        this.requiresPhase2OrHigher = requiresPhase2OrHigher;
        this.aerialPreferred = aerialPreferred;
        this.spellCircleAnchor = spellCircleAnchor;
    }

    public String clipSuffix() { return clipSuffix; }
    public int cooldownTicks() { return cooldownTicks; }
    public double manaCost() { return manaCost; }
    public int durationTicks() { return durationTicks; }
    public boolean requiresPhase2OrHigher() { return requiresPhase2OrHigher; }
    public boolean aerialPreferred() { return aerialPreferred; }
    public String spellCircleAnchor() { return spellCircleAnchor; }

    /** Heavy spell-circle actions that require a 20-tick (1-second) visual telegraph before damage resolves. */
    public boolean usesTelegraphedLeadTime() {
        return spellCircleAnchor != null && (
            this == BREATH_SWEEP
            || this == FEINT_BITE_TO_BREATH
            || this == MAGIC_CIRCLE_BARRAGE
            || this == ULTIMATE_ROAR_CAST
            || this == SEISMIC_SLAM
            || this == AIR_VORTEX_DOWNDRAFT
            || this == FOCUSED_BREATH_RAY
            || this == STARDUST_NOVA_CAST
        );
    }
}
