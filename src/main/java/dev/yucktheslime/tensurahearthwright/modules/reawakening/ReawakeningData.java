package dev.yucktheslime.tensurahearthwright.modules.reawakening;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Module I attachment data: tracks Near-Death NPC Reawakening progression (tier 0 -> 1 -> 2, strictly capped).
 * Backward-compatible via optionalFieldOf on every field.
 */
public record ReawakeningData(
    int tier,
    String reawakenedTitle,
    long lastTriggerTick
) {
    public static final int MAX_TIER = 2;
    public static final ReawakeningData EMPTY = new ReawakeningData(0, "", 0L);

    public static final Codec<ReawakeningData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.INT.optionalFieldOf("tier", 0).forGetter(ReawakeningData::tier),
        Codec.STRING.optionalFieldOf("reawakened_title", "").forGetter(ReawakeningData::reawakenedTitle),
        Codec.LONG.optionalFieldOf("last_trigger_tick", 0L).forGetter(ReawakeningData::lastTriggerTick)
    ).apply(instance, ReawakeningData::new));

    public ReawakeningData {
        tier = Math.max(0, Math.min(MAX_TIER, tier));
        reawakenedTitle = reawakenedTitle == null ? "" : reawakenedTitle;
        lastTriggerTick = Math.max(0L, lastTriggerTick);
    }

    public boolean canTriggerTier1() {
        return tier == 0;
    }

    public boolean canTriggerTier2(long gameTime, long cooldownTicks) {
        if (tier != 1) return false;
        if (cooldownTicks <= 0L) return true;
        return (gameTime - lastTriggerTick) >= cooldownTicks;
    }

    public boolean isMaxTier() {
        return tier >= MAX_TIER;
    }

    public ReawakeningData withTier1(long tick) {
        return new ReawakeningData(1, reawakenedTitle, tick);
    }

    public ReawakeningData withTier2(String title, long tick) {
        return new ReawakeningData(MAX_TIER, title == null ? "" : title, tick);
    }
}
