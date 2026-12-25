package dev.yucktheslime.tensurahearthwright.modules.dragon.look;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

/**
 * What a player may change on a True Dragon's human form: body, hairstyle, clothes and skin tone.
 * Hair, horn, tail and eye colors are deliberately not here: they always come from the dragon.
 */
public record DragonLookChoice(boolean woman, String hair, String clothes, int skin) {
    private static final String TAG = "tensura_hearthwright_human_look";
    /** -1 keeps the dragon's own skin tone. */
    public static final int OWN_SKIN = -1;
    public static final int[] SKINS = {0xFFEDE4, 0xFFE0CC, 0xF2C9A8, 0xDDAA82, 0xC08A62, 0x9A6844, 0x74492E, 0x523222};

    public static final List<String> WOMAN_CLOTHES = outfits("female", "archer:01234 baker:0 butcher:5 cleric:234 fletcher:1 guard:1234 leatherworker:024 librarian:24 shepherd:0 weaponsmith:24");
    public static final List<String> MAN_CLOTHES = outfits("male", "archer:01234 armorer:0124 baker:4 cartographer:01234 cleric:01234 farmer:02 fletcher:023 guard:012345 "
            + "leatherworker:0134 librarian:012 mason:01 miner:023 shepherd:134 toolsmith:3 weaponsmith:0134");
    public static final List<String> WOMAN_HAIR = hair("female"), MAN_HAIR = hair("male");

    public static List<String> clothes(boolean woman) { return woman ? WOMAN_CLOTHES : MAN_CLOTHES; }
    public static List<String> hair(boolean woman) { return woman ? WOMAN_HAIR : MAN_HAIR; }

    /** The server only accepts looks from the lists above. */
    public boolean valid() {
        return clothes(woman).contains(clothes) && hair(woman).contains(hair) && skin >= OWN_SKIN && skin < SKINS.length;
    }

    /** Saved with the dragon. Null when nobody has changed it. */
    public static DragonLookChoice read(Entity dragon) {
        CompoundTag all = dragon.getPersistentData();
        if (!all.contains(TAG)) return null;
        CompoundTag t = all.getCompound(TAG);
        DragonLookChoice c = new DragonLookChoice(t.getBoolean("woman"), t.getString("hair"), t.getString("clothes"), t.getInt("skin"));
        return c.valid() ? c : null;
    }

    /** Null puts the dragon's own look back. */
    public static void write(Entity dragon, DragonLookChoice c) {
        if (c == null) {
            dragon.getPersistentData().remove(TAG);
            return;
        }
        CompoundTag t = new CompoundTag();
        t.putBoolean("woman", c.woman);
        t.putString("hair", c.hair);
        t.putString("clothes", c.clothes);
        t.putInt("skin", c.skin);
        dragon.getPersistentData().put(TAG, t);
    }

    private static List<String> outfits(String body, String spec) {
        List<String> out = new ArrayList<>();
        for (String job : spec.split(" ")) {
            String[] p = job.split(":");
            for (char n : p[1].toCharArray()) out.add(body + "/" + p[0] + "/" + n);
        }
        return List.copyOf(out);
    }

    /** MCA has styles 0 to 39. 19 is bald, which would hide the dragon's hair color. */
    private static List<String> hair(String body) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < 40; i++) if (i != 19) out.add(body + "/" + i);
        return List.copyOf(out);
    }
}
