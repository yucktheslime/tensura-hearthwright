package dev.yucktheslime.tensurahearthwright.client.dragon;

import dev.yucktheslime.tensurahearthwright.modules.dragon.look.DragonLookChoice;

/** The human look of each kind of dragon; every dragon then gets its own on top, see DragonLookChoice.born. MCA paths are read from the installed MCA mod; nothing is copied from it. */
record DragonHumanLook(String key, String skin, String clothes, String hairStyle, int skinRgb, int hairRgb, int hornRgb, int scaleRgb,
                       String eyes, String horns, float height, float width, float chest) {
    private DragonHumanLook(String key, String skin, String clothes, String hairStyle, int skinRgb, int hairRgb, int hornRgb, int scaleRgb) {
        this(key, skin, clothes, hairStyle, skinRgb, hairRgb, hornRgb, scaleRgb, key, "horns_dragon_swept", 1f, 1f, 0f);
    }

    static final DragonHumanLook STORM = new DragonHumanLook("storm", "male/2", "male/guard/0", "male/20", 0xECCEB8, 0x3A425C, 0x78CDE1, 0x343C54);
    static final DragonHumanLook FROST = new DragonHumanLook("frost", "female/2", "female/cleric/2", "female/4", 0xFFEAE2, 0xD6EAFC, 0xE4F4FF, 0xBEDAF4);
    static final DragonHumanLook SCORCH = new DragonHumanLook("scorch", "female/2", "female/guard/3", "female/6", 0xFFDEC8, 0xB82C2C, 0xE68C32, 0xA01E22);
    static final DragonHumanLook ELEMENTAL = new DragonHumanLook("elemental", "male/2", "male/archer/1", "male/1", 0xFFDEC8, 0xECDEBE, 0xE2B040, 0xE2D4B4);
    static final DragonHumanLook CHAOS = new DragonHumanLook("chaos", "male/2", "male/cleric/3", "male/18", 0xF0DCE2, 0x4A3068, 0x9660B4, 0x422C5C);
    static final DragonHumanLook WIND = new DragonHumanLook("elemental_wind", "female/2", "female/archer/0", "female/15", 0xFFE6D8, 0xA6E6CE, 0xEAF6EE, 0x86CDB6);
    static final DragonHumanLook EARTH = new DragonHumanLook("elemental_earth", "male/2", "male/miner/0", "male/12", 0xC98E66, 0x6B4226, 0xD2A85C, 0x7A5636);
    static final DragonHumanLook SKY = new DragonHumanLook("elemental_sky", "female/2", "female/archer/2", "female/16", 0xFFE4D2, 0x5B9CF0, 0xE8B848, 0x3F7FDC);
    static final DragonHumanLook WATER = new DragonHumanLook("elemental_water", "male/2", "male/cartographer/1", "male/16", 0xF2D6C4, 0x1F8E9C, 0xA8F4E8, 0x14687A);

    /** An ascended Ice and Fire dragon as a person. Colors follow its element; the body follows the dragon's own sex. */
    static DragonHumanLook wyvern(String affinity, boolean woman) {
        return switch (affinity) {
            case "scorch" -> person(SCORCH, woman, "female/guard/3", "female/9", "male/guard/3", "male/9");
            case "frost" -> person(FROST, woman, "female/cleric/3", "female/12", "male/cleric/2", "male/4");
            default -> person(STORM, woman, "female/guard/2", "female/11", "male/guard/4", "male/7");
        };
    }

    private static DragonHumanLook person(DragonHumanLook colors, boolean woman, String womanClothes, String womanHair, String manClothes, String manHair) {
        return new DragonHumanLook(colors.key, woman ? "female/2" : "male/2", woman ? womanClothes : manClothes, woman ? womanHair : manHair,
                colors.skinRgb, colors.hairRgb, colors.hornRgb, colors.scaleRgb);
    }

    /** Everything can change but the color of the hair and of the tail: those are the dragon's. */
    DragonHumanLook with(DragonLookChoice c) {
        if (c == null) return this;
        return new DragonHumanLook(key, c.woman() ? "female/2" : "male/2", c.clothes(), c.hair(),
                c.skin() == DragonLookChoice.OWN_SKIN ? skinRgb : DragonLookChoice.SKINS[c.skin()], hairRgb,
                c.hornColor() == DragonLookChoice.OWN ? hornRgb : DragonLookChoice.HORN_COLORS[c.hornColor()], scaleRgb,
                c.eyes() == DragonLookChoice.OWN ? key : "c" + c.eyes(), DragonLookChoice.HORNS.get(c.horns()), c.height() / 100f, c.width() / 100f, c.woman() ? c.chest() / 100f : 0f);
    }

    static DragonHumanLook of(String species) {
        if (species == null) return STORM;
        return switch (species) {
            case "frost" -> FROST;
            case "scorch" -> SCORCH;
            case "chaos" -> CHAOS;
            case "elemental_wind" -> WIND;
            case "elemental_earth" -> EARTH;
            case "elemental_sky" -> SKY;
            case "elemental_water" -> WATER;
            default -> species.startsWith("elemental") ? ELEMENTAL : STORM;
        };
    }
}
