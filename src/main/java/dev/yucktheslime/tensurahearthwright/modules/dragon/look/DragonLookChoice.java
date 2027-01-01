package dev.yucktheslime.tensurahearthwright.modules.dragon.look;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

/**
 * What a player may change on a dragon's human form: body, height, hairstyle, clothes, skin, eyes and horns.
 * Two things are deliberately not here, because they always come from the dragon: the color of the hair and the color of the tail.
 */
public record DragonLookChoice(boolean woman, String hair, String clothes, int skin, int eyes, int horns, int hornColor, int height, int width, int chest) {
    private static final String TAG = "tensura_hearthwright_human_look";
    /** -1 keeps the dragon's own skin tone. */
    public static final int OWN_SKIN = -1;
    public static final int[] SKINS = {0xFFEDE4, 0xFFE0CC, 0xF2C9A8, 0xDDAA82, 0xC08A62, 0x9A6844, 0x74492E, 0x523222};

    /** -1 is the dragon's own color for eyes and horns too. */
    public static final int OWN = -1, EYES = 11, SHORT = 85, TALL = 120, THIN = 80, WIDE = 125, OLD_CHEST = 40;
    /** Body types: width and chest, both in percent. The first four fit men, all of them women. */
    public static final List<String> BUILDS = List.of("Slim", "Average", "Athletic", "Broad", "Curvy");
    private static final int[][] BUILD = {{88, 25}, {100, 40}, {106, 30}, {117, 50}, {108, 80}};
    public static final List<String> HORNS = List.of("horns_dragon_swept", "horns_dragon_swept__tall", "horns_dragon_swept__wide", "horns_dragon_swept__compact",
        "horns_daemon_curved", "horns_daemon_curved__tall", "horns_ogre_dual", "horns_ogre_dual__tall", "horns_ogre_single", "");
    public static final int[] HORN_COLORS = {0xF2ECDC, 0x2A2630, 0xE2B040, 0xA8B4C0, 0xB8402C, 0x4C7FD0, 0x58A868, 0x9660B4};

    public static final List<String> WOMAN_CLOTHES = outfits("female", "archer:01234 baker:0 butcher:5 cleric:234 fletcher:1 guard:1234 leatherworker:024 librarian:24 shepherd:0 weaponsmith:24");
    public static final List<String> MAN_CLOTHES = outfits("male", "archer:01234 armorer:0124 baker:4 cartographer:01234 cleric:01234 farmer:02 fletcher:023 guard:012345 "
            + "leatherworker:0134 librarian:012 mason:01 miner:023 shepherd:134 toolsmith:3 weaponsmith:0134");
    public static final List<String> WOMAN_HAIR = styles("female"), MAN_HAIR = styles("male");

    public static List<String> clothes(boolean woman) { return woman ? WOMAN_CLOTHES : MAN_CLOTHES; }
    public static List<String> hair(boolean woman) { return woman ? WOMAN_HAIR : MAN_HAIR; }

    /** The server only accepts looks from the lists above. */
    public boolean valid() {
        return clothes(woman).contains(clothes) && hair(woman).contains(hair) && skin >= OWN_SKIN && skin < SKINS.length
            && eyes >= OWN && eyes < EYES && horns >= 0 && horns < HORNS.size() && hornColor >= OWN && hornColor < HORN_COLORS.length && height >= SHORT && height <= TALL
            && width >= THIN && width <= WIDE && chest >= 0 && chest <= 100;
    }

    /** Saved with the dragon. Null when nobody has changed it. */
    public static DragonLookChoice read(Entity dragon) {
        CompoundTag all = dragon.getPersistentData();
        if (!all.contains(TAG)) return null;
        CompoundTag t = all.getCompound(TAG);
        DragonLookChoice c = new DragonLookChoice(t.getBoolean("woman"), t.getString("hair"), t.getString("clothes"), t.getInt("skin"),
            t.contains("eyes") ? t.getInt("eyes") : OWN, t.getInt("horns"), t.contains("horn_color") ? t.getInt("horn_color") : OWN, t.contains("height") ? t.getInt("height") : 100,
            t.contains("width") ? t.getInt("width") : 100, t.contains("chest") ? t.getInt("chest") : OLD_CHEST);
        return c.valid() ? c : null;
    }

    /** The look a dragon is born with. It follows from its id, so it never changes by itself and no two are the same. */
    public static DragonLookChoice born(java.util.UUID id, Boolean sex) {
        java.util.Random r = new java.util.Random(id.getMostSignificantBits() * 31 ^ id.getLeastSignificantBits());
        boolean first = r.nextBoolean(), woman = sex != null ? sex : first;
        List<String> hair = hair(woman), clothes = clothes(woman);
        return new DragonLookChoice(woman, hair.get(r.nextInt(hair.size())), clothes.get(r.nextInt(clothes.size())), r.nextInt(3) == 0 ? OWN_SKIN : r.nextInt(SKINS.length),
            OWN, r.nextInt(HORNS.size() - 1), OWN, 94 + r.nextInt(17), 90 + r.nextInt(23), 15 + r.nextInt(61));
    }

    // one step of the menu each
    public DragonLookChoice hair(String v) { return new DragonLookChoice(woman, v, clothes, skin, eyes, horns, hornColor, height, width, chest); }
    public DragonLookChoice clothes(String v) { return new DragonLookChoice(woman, hair, v, skin, eyes, horns, hornColor, height, width, chest); }
    public DragonLookChoice skin(int v) { return new DragonLookChoice(woman, hair, clothes, v, eyes, horns, hornColor, height, width, chest); }
    public DragonLookChoice eyes(int v) { return new DragonLookChoice(woman, hair, clothes, skin, v, horns, hornColor, height, width, chest); }
    public DragonLookChoice horns(int v) { return new DragonLookChoice(woman, hair, clothes, skin, eyes, v, hornColor, height, width, chest); }
    public DragonLookChoice hornColor(int v) { return new DragonLookChoice(woman, hair, clothes, skin, eyes, horns, v, height, width, chest); }
    public DragonLookChoice height(int v) { return new DragonLookChoice(woman, hair, clothes, skin, eyes, horns, hornColor, v, width, chest); }

    public DragonLookChoice width(int v) { return new DragonLookChoice(woman, hair, clothes, skin, eyes, horns, hornColor, height, v, chest); }
    public DragonLookChoice chest(int v) { return new DragonLookChoice(woman, hair, clothes, skin, eyes, horns, hornColor, height, width, v); }

    /** Which body type this is, or -1 for a mix of one's own. */
    public int build() {
        for (int i = 0; i < builds(); i++) if (width == BUILD[i][0] && (!woman || chest == BUILD[i][1])) return i;
        return -1;
    }

    public int builds() { return woman ? BUILD.length : BUILD.length - 1; }
    public DragonLookChoice build(int i) { return width(BUILD[i][0]).chest(BUILD[i][1]); }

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
        t.putInt("eyes", c.eyes);
        t.putInt("horns", c.horns);
        t.putInt("horn_color", c.hornColor);
        t.putInt("height", c.height);
        t.putInt("width", c.width);
        t.putInt("chest", c.chest);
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
    private static List<String> styles(String body) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < 40; i++) if (i != 19) out.add(body + "/" + i);
        return List.copyOf(out);
    }
}
