package dev.yucktheslime.tensurahearthwright.modules.weapons;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * Module L: Moral/reputation alignment of a Named Legendary Weapon.
 */
public enum WeaponAlignment implements StringRepresentable {
    NEUTRAL("neutral"),
    VALOR("valor"),
    MALICE("malice");

    public static final Codec<WeaponAlignment> CODEC = StringRepresentable.fromEnum(WeaponAlignment::values);

    private final String serializedName;

    WeaponAlignment(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }

    public static WeaponAlignment fromString(String raw) {
        if (raw == null || raw.isBlank()) return NEUTRAL;
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        for (WeaponAlignment a : values()) {
            if (a.serializedName.equals(norm) || a.name().equalsIgnoreCase(norm)) return a;
        }
        return NEUTRAL;
    }
}
