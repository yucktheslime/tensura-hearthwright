package dev.yucktheslime.tensurahearthwright.modules.boss;

import net.minecraft.nbt.CompoundTag;

/**
 * Spendable internal magicule reserve and mastery/control state for True Dragon breath attacks.
 *
 * Canon vs. Original Mod Mechanics:
 * - Canon (Vol. 15 / Vol. 20): True Dragons have immense magical reserves, yet destructive output
 *   is not merely raw magicule count; intrinsic nature, skill amplification, and control matter.
 *   There is NO canonical numerical willpower-to-compression equation, and Existence Points (EP) are
 *   NOT equivalent to spendable combat mana. Stardust (Drago Nova) is a distinct high-tier material
 *   surpassing spiritrons, NOT compressed magicules, NOT universal to all dragons, and does NOT
 *   require Satanael to be active for every Drago Nova.
 * - Original Hearthwright Mechanics: This class tracks a separate spendable internal magicule pool
 *   (strictly decoupled from read-only Tensura EP reference), along with will, control, mastery,
 *   affinity, skillAmplification, exhaustion/recovery ticks, and an opt-in rare stardust lineage flag.
 *
 * Pure common/server class: zero client imports, zero static optional-mod links.
 */
public final class DragonBreathResource {
    public static final String NBT_KEY = "HwDragonBreath";

    private double internalMagicules;
    private double maxInternalMagicules;
    private double tensuraEpReference;
    private double regenPerTick;
    private int exhaustionTicks;

    private double will;
    private double control;
    private double mastery;
    private ElementalAffinity affinity;
    private double skillAmplification;
    private boolean stardustLineageUnlocked;

    public DragonBreathResource() {
        this(150.0, 0.35, ElementalAffinity.ELEMENTAL);
    }

    public DragonBreathResource(double maxInternalMagicules, double regenPerTick, ElementalAffinity affinity) {
        this.maxInternalMagicules = Math.max(20.0, maxInternalMagicules);
        this.internalMagicules = this.maxInternalMagicules;
        this.tensuraEpReference = 0.0;
        this.regenPerTick = Math.max(0.01, regenPerTick);
        this.exhaustionTicks = 0;
        this.will = 1.0;
        this.control = 1.0;
        this.mastery = 1.0;
        this.affinity = affinity == null ? ElementalAffinity.ELEMENTAL : affinity;
        this.skillAmplification = 1.0;
        this.stardustLineageUnlocked = false;
    }

    // --- Accessors ---
    public double getInternalMagicules() { return internalMagicules; }
    public double getMaxInternalMagicules() { return maxInternalMagicules; }
    public double getMagiculeRatio() { return maxInternalMagicules <= 0.0 ? 0.0 : internalMagicules / maxInternalMagicules; }
    /** Read-only reference to Tensura EP when installed; NEVER equated to spendable magicules. */
    public double getTensuraEpReference() { return tensuraEpReference; }
    public double getRegenPerTick() { return regenPerTick; }
    public int getExhaustionTicks() { return exhaustionTicks; }
    public boolean isExhausted() { return exhaustionTicks > 0; }
    public double getWill() { return will; }
    public double getControl() { return control; }
    public double getMastery() { return mastery; }
    public ElementalAffinity getAffinity() { return affinity; }
    public double getSkillAmplification() { return skillAmplification; }
    public boolean isStardustLineageUnlocked() { return stardustLineageUnlocked; }

    public void setInternalMagicules(double v) {
        this.internalMagicules = clamp(v, 0.0, this.maxInternalMagicules);
    }

    public void setMaxInternalMagicules(double v) {
        this.maxInternalMagicules = Math.max(20.0, v);
        if (this.internalMagicules > this.maxInternalMagicules) {
            this.internalMagicules = this.maxInternalMagicules;
        }
    }

    /**
     * Records Tensura EP as a read-only reference. Intentionally does NOT overwrite or equate
     * spendable internalMagicules to EP.
     */
    public void syncTensuraEpReference(double ep) {
        this.tensuraEpReference = Math.max(0.0, ep);
    }

    public void setRegenPerTick(double regenPerTick) {
        this.regenPerTick = Math.max(0.0, regenPerTick);
    }

    public void setExhaustionTicks(int ticks) {
        this.exhaustionTicks = Math.max(0, ticks);
    }

    public void setWill(double will) { this.will = clamp(will, 0.1, 3.0); }
    public void setControl(double control) { this.control = clamp(control, 0.1, 3.0); }
    public void setMastery(double mastery) { this.mastery = clamp(mastery, 0.1, 3.0); }
    public void setAffinity(ElementalAffinity affinity) {
        this.affinity = affinity == null ? ElementalAffinity.ELEMENTAL : affinity;
    }
    public void setSkillAmplification(double skillAmplification) {
        this.skillAmplification = clamp(skillAmplification, 0.5, 3.0);
    }
    public void setStardustLineageUnlocked(boolean unlocked) {
        this.stardustLineageUnlocked = unlocked;
    }

    // --- Original Hearthwright gameplay shaping (explicitly NOT claimed as a canon equation) ---

    /** Mastery & control improve magicule efficiency (bounded 0.65x..1.25x). */
    public double effectiveMagiculeCost(BreathAttackMode mode) {
        if (mode == null) return 0.0;
        double efficiency = clamp(1.18 - 0.14 * mastery - 0.08 * control, 0.65, 1.25);
        return Math.round(mode.baseMagiculeCost() * efficiency * 100.0) / 100.0;
    }

    /** Will & control improve beam coherence (higher coherence -> tighter aim & better pierce). */
    public double effectiveCoherence(BreathAttackMode mode) {
        double base = (mode == BreathAttackMode.FOCUSED_DISCHARGE) ? 0.72
                    : (mode == BreathAttackMode.STARDUST_NOVA) ? 0.85
                    : 0.52;
        return clamp(base + 0.12 * (will - 1.0) + 0.14 * (control - 1.0), 0.25, 1.35);
    }

    /** Control & skill amplification modestly extend effective range. */
    public double effectiveBeamRange(BreathAttackMode mode) {
        if (mode == null) return 12.0;
        double scale = clamp(1.0 + 0.12 * (control - 1.0) + 0.08 * (skillAmplification - 1.0), 0.75, 1.45);
        return mode.baseRangeBlocks() * scale;
    }

    /** Higher control tightens FOCUSED_DISCHARGE into a crisper ray, while widening WIDE_SUSTAINED_BREATH cleanly. */
    public double effectiveBeamHalfWidth(BreathAttackMode mode) {
        if (mode == null) return 2.0;
        if (mode == BreathAttackMode.FOCUSED_DISCHARGE) {
            double tighten = clamp(1.0 - 0.14 * (control - 1.0), 0.68, 1.25);
            return mode.baseHalfWidthBlocks() * tighten;
        }
        double widen = clamp(1.0 + 0.10 * (will - 1.0), 0.80, 1.30);
        return mode.baseHalfWidthBlocks() * widen;
    }

    /** Effective damage multiplier from skill amplification and will (bounded). */
    public double effectiveDamageMultiplier() {
        return clamp(skillAmplification * (0.88 + 0.12 * will), 0.50, 2.50);
    }

    /** Checks lineage gate, exhaustion recovery, and spendable magicule reserve. */
    public boolean canCast(BreathAttackMode mode, boolean stardustConfigEnabled) {
        if (mode == null) return false;
        if (isExhausted()) return false;
        if (mode.requiresStardustLineage()) {
            if (!stardustConfigEnabled || !stardustLineageUnlocked) return false;
        }
        return internalMagicules >= effectiveMagiculeCost(mode);
    }

    /**
     * Spends internal magicules and enters recovery/exhaustion window.
     * Never modifies tensuraEpReference.
     */
    public boolean consumeForCast(BreathAttackMode mode, boolean stardustConfigEnabled) {
        if (!canCast(mode, stardustConfigEnabled)) return false;
        double cost = effectiveMagiculeCost(mode);
        this.internalMagicules = Math.max(0.0, this.internalMagicules - cost);
        int reducedRecovery = (int) Math.max(10, Math.round(mode.recoveryTicks() * clamp(1.10 - 0.12 * mastery, 0.65, 1.15)));
        this.exhaustionTicks = reducedRecovery;
        return true;
    }

    /** Ticks exhaustion countdown and regenerates spendable magicules once recovered. */
    public void tickRegen() {
        if (exhaustionTicks > 0) {
            exhaustionTicks--;
            return;
        }
        if (internalMagicules < maxInternalMagicules) {
            double rate = regenPerTick * clamp(0.85 + 0.15 * mastery, 0.7, 1.5);
            internalMagicules = Math.min(maxInternalMagicules, internalMagicules + rate);
        }
    }

    public CompoundTag saveToTag() {
        CompoundTag t = new CompoundTag();
        t.putDouble("InternalMagicules", internalMagicules);
        t.putDouble("MaxInternalMagicules", maxInternalMagicules);
        t.putDouble("TensuraEpRef", tensuraEpReference);
        t.putDouble("RegenPerTick", regenPerTick);
        t.putInt("ExhaustionTicks", exhaustionTicks);
        t.putDouble("Will", will);
        t.putDouble("Control", control);
        t.putDouble("Mastery", mastery);
        t.putString("Affinity", affinity.id());
        t.putDouble("SkillAmp", skillAmplification);
        t.putBoolean("StardustLineage", stardustLineageUnlocked);
        return t;
    }

    public void loadFromTag(CompoundTag t) {
        if (t == null) return;
        if (t.contains("MaxInternalMagicules")) setMaxInternalMagicules(t.getDouble("MaxInternalMagicules"));
        if (t.contains("InternalMagicules")) setInternalMagicules(t.getDouble("InternalMagicules"));
        if (t.contains("TensuraEpRef")) syncTensuraEpReference(t.getDouble("TensuraEpRef"));
        if (t.contains("RegenPerTick")) setRegenPerTick(t.getDouble("RegenPerTick"));
        if (t.contains("ExhaustionTicks")) setExhaustionTicks(t.getInt("ExhaustionTicks"));
        if (t.contains("Will")) setWill(t.getDouble("Will"));
        if (t.contains("Control")) setControl(t.getDouble("Control"));
        if (t.contains("Mastery")) setMastery(t.getDouble("Mastery"));
        if (t.contains("Affinity")) setAffinity(ElementalAffinity.fromId(t.getString("Affinity")));
        if (t.contains("SkillAmp")) setSkillAmplification(t.getDouble("SkillAmp"));
        if (t.contains("StardustLineage")) setStardustLineageUnlocked(t.getBoolean("StardustLineage"));
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
