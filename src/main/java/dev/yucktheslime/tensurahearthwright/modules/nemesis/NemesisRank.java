package dev.yucktheslime.tensurahearthwright.modules.nemesis;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * Module J: Hidden allegiance hierarchy rank for MCA villagers.
 */
public enum NemesisRank implements StringRepresentable {
    NONE("none", 1.0),
    FOLLOWER("follower", 1.1),
    SPY("spy", 1.25),
    ENFORCER("enforcer", 1.45),
    LIEUTENANT("lieutenant", 1.7),
    GENERAL("general", 2.0);

    public static final Codec<NemesisRank> CODEC = StringRepresentable.fromEnum(NemesisRank::values);

    private final String serializedName;
    private final double powerMultiplier;

    NemesisRank(String serializedName, double powerMultiplier) {
        this.serializedName = serializedName;
        this.powerMultiplier = powerMultiplier;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }

    public double powerMultiplier() {
        return powerMultiplier;
    }

    public static NemesisRank fromString(String raw) {
        if (raw == null || raw.isBlank()) return NONE;
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        for (NemesisRank r : values()) {
            if (r.serializedName.equals(norm) || r.name().equalsIgnoreCase(norm)) return r;
        }
        return NONE;
    }
}
