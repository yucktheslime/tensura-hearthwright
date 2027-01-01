package dev.yucktheslime.tensurahearthwright.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Pure common/server-safe appearance genetics & racial subtype carrier for players and MCA descendants.
 * Replaces reliance on MCA's flat static skins while keeping MCA's entity, family tree, and AI intact.
 *
 * Every Tensura race (including Slimes, Beastfolk subtypes, Goblins, Ogres, Lizardmen, Orcs, Harpies,
 * Giants, Merfolk, Vampires, Wights, and Daemons) defaults to humanoidForm = true.
 */
public record AppearanceGenetics(
    String raceId,
    String subtypeId,
    String secondarySubtypeId,
    boolean humanoidForm,
    int skinColorRgb,
    int hairColorRgb,
    int eyeColorRgb,
    int accentColorRgb,
    String hairStyleId,
    float heightScale
) {
    public static final String MOD_ID = "tensura_hearthwright";

    public static final float MIN_HEIGHT_SCALE = 0.55f;
    public static final float MAX_HEIGHT_SCALE = 1.65f;

    public static final String DEFAULT_RACE_ID = "tensura:human";
    public static final String DEFAULT_SUBTYPE_ID = "human:standard";
    public static final String DEFAULT_HAIR_STYLE = "anime_layered_medium";

    public static final List<String> BEASTFOLK_SUBTYPES = List.of(
        "beastfolk:wolf",
        "beastfolk:lion",
        "beastfolk:tiger",
        "beastfolk:panther",
        "beastfolk:fox",
        "beastfolk:snake",
        "beastfolk:bear",
        "beastfolk:rabbit",
        "beastfolk:bird",
        "beastfolk:cat"
    );

    public static final List<String> HAIR_STYLES = List.of(
        "anime_layered_medium",
        "anime_long_straight",
        "anime_spiky_wild",
        "anime_short_cropped",
        "anime_ponytail_high",
        "anime_twin_braids"
    );

    public static final AppearanceGenetics DEFAULT = new AppearanceGenetics(
        DEFAULT_RACE_ID,
        DEFAULT_SUBTYPE_ID,
        "",
        true,
        0xF2D3B8,
        0x3B2F2F,
        0x4A7C59,
        0x69B8F7,
        DEFAULT_HAIR_STYLE,
        1.0f
    );

    public AppearanceGenetics {
        raceId = (raceId == null || raceId.isBlank()) ? DEFAULT_RACE_ID : raceId;
        subtypeId = (subtypeId == null || subtypeId.isBlank()) ? DEFAULT_SUBTYPE_ID : subtypeId;
        secondarySubtypeId = (secondarySubtypeId == null) ? "" : secondarySubtypeId;
        skinColorRgb = skinColorRgb & 0xFFFFFF;
        hairColorRgb = hairColorRgb & 0xFFFFFF;
        eyeColorRgb = eyeColorRgb & 0xFFFFFF;
        accentColorRgb = accentColorRgb & 0xFFFFFF;
        hairStyleId = (hairStyleId == null || hairStyleId.isBlank()) ? DEFAULT_HAIR_STYLE : hairStyleId;
        heightScale = clampScale(heightScale);
    }

    public static final Codec<AppearanceGenetics> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.optionalFieldOf("race_id", DEFAULT_RACE_ID).forGetter(AppearanceGenetics::raceId),
        Codec.STRING.optionalFieldOf("subtype_id", DEFAULT_SUBTYPE_ID).forGetter(AppearanceGenetics::subtypeId),
        Codec.STRING.optionalFieldOf("secondary_subtype_id", "").forGetter(AppearanceGenetics::secondarySubtypeId),
        Codec.BOOL.optionalFieldOf("humanoid_form", true).forGetter(AppearanceGenetics::humanoidForm),
        Codec.INT.optionalFieldOf("skin_color_rgb", DEFAULT.skinColorRgb).forGetter(AppearanceGenetics::skinColorRgb),
        Codec.INT.optionalFieldOf("hair_color_rgb", DEFAULT.hairColorRgb).forGetter(AppearanceGenetics::hairColorRgb),
        Codec.INT.optionalFieldOf("eye_color_rgb", DEFAULT.eyeColorRgb).forGetter(AppearanceGenetics::eyeColorRgb),
        Codec.INT.optionalFieldOf("accent_color_rgb", DEFAULT.accentColorRgb).forGetter(AppearanceGenetics::accentColorRgb),
        Codec.STRING.optionalFieldOf("hair_style_id", DEFAULT_HAIR_STYLE).forGetter(AppearanceGenetics::hairStyleId),
        Codec.FLOAT.optionalFieldOf("height_scale", 1.0f).forGetter(AppearanceGenetics::heightScale)
    ).apply(instance, AppearanceGenetics::new));

    public static final StreamCodec<ByteBuf, AppearanceGenetics> STREAM_CODEC = StreamCodec.of(
        AppearanceGenetics::encode,
        AppearanceGenetics::decode
    );

    private static void encode(ByteBuf buf, AppearanceGenetics val) {
        ByteBufCodecs.STRING_UTF8.encode(buf, val.raceId);
        ByteBufCodecs.STRING_UTF8.encode(buf, val.subtypeId);
        ByteBufCodecs.STRING_UTF8.encode(buf, val.secondarySubtypeId);
        ByteBufCodecs.BOOL.encode(buf, val.humanoidForm);
        ByteBufCodecs.VAR_INT.encode(buf, val.skinColorRgb);
        ByteBufCodecs.VAR_INT.encode(buf, val.hairColorRgb);
        ByteBufCodecs.VAR_INT.encode(buf, val.eyeColorRgb);
        ByteBufCodecs.VAR_INT.encode(buf, val.accentColorRgb);
        ByteBufCodecs.STRING_UTF8.encode(buf, val.hairStyleId);
        ByteBufCodecs.FLOAT.encode(buf, val.heightScale);
    }

    private static AppearanceGenetics decode(ByteBuf buf) {
        String raceId = ByteBufCodecs.STRING_UTF8.decode(buf);
        String subtypeId = ByteBufCodecs.STRING_UTF8.decode(buf);
        String secondarySubtypeId = ByteBufCodecs.STRING_UTF8.decode(buf);
        boolean humanoidForm = ByteBufCodecs.BOOL.decode(buf);
        int skinColorRgb = ByteBufCodecs.VAR_INT.decode(buf);
        int hairColorRgb = ByteBufCodecs.VAR_INT.decode(buf);
        int eyeColorRgb = ByteBufCodecs.VAR_INT.decode(buf);
        int accentColorRgb = ByteBufCodecs.VAR_INT.decode(buf);
        String hairStyleId = ByteBufCodecs.STRING_UTF8.decode(buf);
        float heightScale = ByteBufCodecs.FLOAT.decode(buf);
        return new AppearanceGenetics(
            raceId, subtypeId, secondarySubtypeId, humanoidForm,
            skinColorRgb, hairColorRgb, eyeColorRgb, accentColorRgb,
            hairStyleId, heightScale
        );
    }

    public AppearanceGenetics withHumanoidForm(boolean humanoid) {
        return new AppearanceGenetics(
            raceId, subtypeId, secondarySubtypeId, humanoid,
            skinColorRgb, hairColorRgb, eyeColorRgb, accentColorRgb,
            hairStyleId, heightScale
        );
    }

    public boolean isHybrid() {
        return !secondarySubtypeId.isBlank() && !secondarySubtypeId.equals(subtypeId);
    }

    /**
     * Resolves the Blockbench/GeckoLib .geo.json model key for this appearance.
     * Example: "beastfolk:wolf" -> "tensura_hearthwright:geo/races/beastfolk_wolf.geo.json"
     *          "slime:humanoid" (humanoidForm=true)  -> "tensura_hearthwright:geo/races/slime_humanoid.geo.json"
     *          "slime:humanoid" (humanoidForm=false) -> "tensura_hearthwright:geo/races/slime_blob.geo.json"
     */
    public ResourceLocation resolveModelKey() {
        String normalizedSubtype = subtypeId.toLowerCase(Locale.ROOT);
        if (normalizedSubtype.startsWith("slime:") && !humanoidForm) {
            return ResourceLocation.fromNamespaceAndPath(MOD_ID, "geo/races/slime_blob.geo.json");
        }
        String slug = sanitizeSlug(normalizedSubtype);
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, "geo/races/" + slug + ".geo.json");
    }

    /**
     * Deterministic parent-to-child appearance blending.
     * Blends skin, hair, eye, and accent RGB with slight natural variation, inherits primary + secondary
     * subtype for cross-race/cross-subtype hybrids, and selects hair style from either parent.
     */
    public static AppearanceGenetics blend(AppearanceGenetics parentA, AppearanceGenetics parentB, long seed) {
        if (parentA == null && parentB == null) return DEFAULT;
        if (parentA == null) return parentB;
        if (parentB == null) return parentA;

        Random rng = new Random(seed);

        boolean pickA = rng.nextBoolean();
        AppearanceGenetics primary = pickA ? parentA : parentB;
        AppearanceGenetics secondary = pickA ? parentB : parentA;

        String childRace = primary.raceId();
        String childSubtype = primary.subtypeId();
        String childSecondarySubtype = secondary.subtypeId().equals(childSubtype) ? "" : secondary.subtypeId();

        boolean childHumanoid = parentA.humanoidForm() || parentB.humanoidForm();

        // Skin: smooth weighted blend between parents + slight natural variance
        float skinT = 0.25f + rng.nextFloat() * 0.50f;
        int childSkin = blendRgb(parentA.skinColorRgb(), parentB.skinColorRgb(), skinT, rng, 8);

        // Hair: 40% blended, 30% parentA-leaning, 30% parentB-leaning so distinct anime colors stay vibrant
        float hairRoll = rng.nextFloat();
        float hairT = hairRoll < 0.30f ? 0.15f : (hairRoll < 0.60f ? 0.85f : 0.35f + rng.nextFloat() * 0.30f);
        int childHair = blendRgb(parentA.hairColorRgb(), parentB.hairColorRgb(), hairT, rng, 8);

        // Eyes: 45% parentA dominant, 45% parentB dominant, 10% blended
        float eyeRoll = rng.nextFloat();
        float eyeT = eyeRoll < 0.45f ? 0.08f : (eyeRoll < 0.90f ? 0.92f : 0.50f);
        int childEye = blendRgb(parentA.eyeColorRgb(), parentB.eyeColorRgb(), eyeT, rng, 6);

        // Accent (horn/tail/scale/slime sheen): blended across both parents
        float accentT = 0.25f + rng.nextFloat() * 0.50f;
        int childAccent = blendRgb(parentA.accentColorRgb(), parentB.accentColorRgb(), accentT, rng, 8);

        // Hair style: inherited from either parent
        String childHairStyle = rng.nextBoolean() ? parentA.hairStyleId() : parentB.hairStyleId();

        // Height scale: average of parents + small natural variance
        float avgScale = (parentA.heightScale() + parentB.heightScale()) * 0.5f;
        float childScale = clampScale(avgScale + (rng.nextFloat() * 0.08f - 0.04f));

        return new AppearanceGenetics(
            childRace,
            childSubtype,
            childSecondarySubtype,
            childHumanoid,
            childSkin,
            childHair,
            childEye,
            childAccent,
            childHairStyle,
            childScale
        );
    }

    /**
     * Deterministic default appearance for any of the 68 Tensura 2.0.1.2 registered races.
     * Always defaults to humanoidForm = true (including Slimes, Beastfolk subtypes, Goblins, Ogres,
     * Lizardmen, Orcs, Harpies, Giants, Merfolk, Vampires, Wights, and Daemons).
     */
    public static AppearanceGenetics defaultForRace(String raceId, long seed) {
        String safeRace = (raceId == null || raceId.isBlank()) ? DEFAULT_RACE_ID : raceId;
        String lower = safeRace.toLowerCase(Locale.ROOT);
        Random rng = new Random(seed ^ safeRace.hashCode());
        String style = HAIR_STYLES.get(rng.nextInt(HAIR_STYLES.size()));

        AppearanceGenetics cultivation=CultivationAppearance.appearance(safeRace,style);
        if(cultivation!=null)return cultivation;
        AppearanceGenetics addon=AddonRaceAppearance.appearance(safeRace,style);
        if(addon!=null)return addon;
        AppearanceGenetics ascension=AscensionAppearance.appearance(safeRace,style);
        if(ascension!=null)return ascension;

        // 1. Slime lineage (slime, metal_slime, demon_slime, god_slime) -> Rimuru humanoid default
        if (lower.contains("slime")) {
            boolean metal = lower.contains("metal");
            int hair = metal ? 0xC7D6E8 : 0x8FD3FF;
            int accent = metal ? 0x9FB4CC : 0x69B8F7;
            float scale = (lower.contains("demon") || lower.contains("god")) ? 0.95f : 0.93f;
            return new AppearanceGenetics(safeRace, "slime:humanoid", "", true, 0xF6E6DC, hair, 0xF2C94C, accent, style, scale);
        }

        // 2. Beastfolk lineage (beastfolk, beast_lord, spirit_beast, divine_beast) -> 9 distinct subtypes
        if (lower.contains("beast")) {
            String subtype = BEASTFOLK_SUBTYPES.get(rng.nextInt(BEASTFOLK_SUBTYPES.size()));
            return defaultForBeastfolkSubtype(safeRace, subtype, style);
        }

        // 3. Harpy lineage (harpy, harpy_queen, spirit_bird, divine_bird) — Frey crimson/gold-white + sky-plume
        if (lower.contains("harpy") || lower.contains("bird")) {
            boolean freyPalette = rng.nextBoolean();
            int hair = freyPalette ? 0xA8324A : 0x4A7EC2;
            int eye = freyPalette ? 0xE8B944 : 0xF2C94C;
            int accent = freyPalette ? 0xF2E8DC : 0xA8D5F2;
            return new AppearanceGenetics(safeRace, "harpy:feathered", "", true, 0xF3DAC8, hair, eye, accent, style, 0.96f);
        }

        // 4. Ogre / Kijin / Oni lineage — all 5 canonical Tensura clans (Crimson/Benimaru, Indigo/Souei, Pink/Shuna, Purple/Shion, White/Hakurou)
        if (lower.contains("ogre") || lower.contains("kijin") || lower.contains("oni") || lower.contains("divine_fighter")) {
            boolean dual = rng.nextBoolean();
            String subtype = dual ? "ogre:dual_horn" : "ogre:single_horn";
            boolean baseOgre = lower.endsWith(":ogre") || lower.equals("ogre");
            int clan = rng.nextInt(5);
            int skin, hair, eye, accent;
            switch (clan) {
                case 0 -> { // Crimson clan (Benimaru)
                    skin = baseOgre ? 0xD97B6C : 0xF3DAD0;
                    hair = 0xC92A3E; eye = 0xE63946; accent = 0x26222B;
                }
                case 1 -> { // Indigo / Blue clan (Souei)
                    skin = baseOgre ? 0x8BA3C7 : 0xEFE2DC;
                    hair = 0x23396B; eye = 0x4A90D9; accent = 0xE8E2D5;
                }
                case 2 -> { // Pale / Pink clan (Shuna)
                    skin = baseOgre ? 0xF2C6CE : 0xF8E8E4;
                    hair = 0xF2A2B8; eye = 0xD95B82; accent = 0xF5EFE6;
                }
                case 3 -> { // Lavender / Purple clan (Shion)
                    skin = baseOgre ? 0xB89CC7 : 0xF0DFEA;
                    hair = 0x6A3FA0; eye = 0x9B5DE5; accent = 0x2A2334;
                }
                default -> { // Silver / White clan (Hakurou)
                    skin = 0xF2DFD3;
                    hair = 0xE6E8EE; eye = 0x8C9AA8; accent = 0xF4ECDC;
                }
            }
            if (lower.contains("death") || lower.contains("wicked")) eye = 0xE63946;
            if (lower.contains("divine") || lower.contains("spirit")) accent = 0xF5E6CA;
            return new AppearanceGenetics(safeRace, subtype, "", true, skin, hair, eye, accent, style, baseOgre ? 1.12f : 1.04f);
        }

        // 5. Goblin / Hobgoblin / Goblina lineage — canonical green / olive-green skin (Rigurd, Gobta, Haruna)
        if (lower.contains("goblin")) {
            boolean hob = lower.contains("hobgoblin");
            String subtype = hob ? "goblin:hobgoblin" : "goblin:classic";
            int skin = hob ? (rng.nextBoolean() ? 0x8BA870 : 0x9BB482) : 0x7A9B5E;
            return new AppearanceGenetics(safeRace, subtype, "", true, skin, 0x2C3028, 0xD9A441, 0x5E7A44, style, hob ? 0.98f : 0.78f);
        }

        // 6. Giant lineage (giant, ancient_giant, divine_giant) — Dagruel titan-humanoid
        if (lower.contains("giant")) {
            boolean high = lower.contains("ancient") || lower.contains("divine");
            return new AppearanceGenetics(safeRace, "giant:titan_humanoid", "", true, 0xD4A882, 0x6B4423, 0xE09F3E, 0xB07D4F, style, high ? 1.50f : 1.35f);
        }

        // 7. Orc / High Orc / Boar lineage — canonical Tensura porcine boar humanoids (Geld / High Orcs): NEVER green!
        //    Warm pinkish-tan, dusty rose-beige, warm terracotta-tan, or muted boar grey-brown skin.
        if (lower.contains("orc") || lower.contains("boar")) {
            boolean high = !lower.endsWith(":orc") && !lower.equals("orc");
            int[] boarSkins = {0xD9A794, 0xCDA08E, 0xC4927B, 0xA98F80};
            int[] boarHairs = {0x33241D, 0x262120, 0x4A3124, 0x5A3F32};
            int skin = boarSkins[rng.nextInt(boarSkins.length)];
            int hair = boarHairs[rng.nextInt(boarHairs.length)];
            int eye = (lower.contains("lord") || lower.contains("disaster")) ? 0xD62828 : 0xC87A28;
            return new AppearanceGenetics(safeRace, "orc:boar_humanoid", "", true, skin, hair, eye, 0xEFE2CA, style, high ? 1.22f : 1.14f);
        }

        // 8. Lizardman / Dragonewt / Dragon lineage — canonical multi-scale Lizardmen (Gabiru/Abil) & Dragonewts (winged + Souka humanoid)
        if (lower.contains("lizardman") || lower.contains("dragonewt") || lower.contains("dragon")) {
            if (lower.contains("lizardman")) {
                int[] lizSkins = {0x5C8F72, 0x4A7C86, 0x7D7E52, 0x526F8C};
                int[] lizAccents = {0x3E7A5B, 0x355F6B, 0x5F603B, 0x3B536E};
                int idx = rng.nextInt(lizSkins.length);
                return new AppearanceGenetics(safeRace, "lizardman:scaled", "", true, lizSkins[idx], 0x2C4C3B, 0xF2B705, lizAccents[idx], style, 1.06f);
            }
            String subtype = rng.nextBoolean() ? "dragonewt:winged" : "dragonewt:humanoid";
            int[] drakeHairs   = {0x2B4C7E, 0x8F2430, 0x2D6A4F, 0x2A2630};
            int[] drakeAccents = {0x3B7A9E, 0xB8323F, 0x40916C, 0x4A4458};
            int idx = rng.nextInt(drakeHairs.length);
            return new AppearanceGenetics(safeRace, subtype, "", true, 0xEBD4C0, drakeHairs[idx], 0xF2B705, drakeAccents[idx], style, 1.02f);
        }

        // 9. Merfolk / Fish lineage (merfolk, enlightened_merfolk, merfolk_saint, divine_fish)
        if (lower.contains("merfolk") || lower.contains("fish")) {
            return new AppearanceGenetics(safeRace, "merfolk:fin_humanoid", "", true, 0xDFECEC, 0x3FA7D6, 0x2EC4B6, 0x72EFDD, style, 1.00f);
        }

        // 10. Elf lineage — canonical High/Forest Elves + Dark Elves (bronze/dusky tan skin + silver-white hair)
        if (lower.contains("elf") || lower.contains("dryad")) {
            boolean darkElf = rng.nextInt(3) == 0;
            int skin = darkElf ? (rng.nextBoolean() ? 0xA67B5B : 0x8E6448) : 0xF7E4D4;
            int hair = darkElf ? 0xE8EAF0 : (rng.nextBoolean() ? 0xE8D48B : 0xDCE6D8);
            int eye  = darkElf ? 0xE0A84B : 0x4CAF7D;
            return new AppearanceGenetics(safeRace, "elf:high_humanoid", "", true, skin, hair, eye, 0xD9E8C5, style, 1.02f);
        }

        // 11. Dwarf lineage (dwarf, enlightened_dwarf, dwarf_saint, divine_dwarf) — Gazel/Kaijin sturdy stature
        if (lower.contains("dwarf")) {
            return new AppearanceGenetics(safeRace, "dwarf:stout_humanoid", "", true, 0xE8C3A4, 0x8C4A27, 0x6B8E9B, 0xC99A5B, style, 0.82f);
        }

        // 12. Ghoul / Vampire lineage — Luminous/Roy Valentine alabaster pale, silver-white or obsidian hair, crimson/gold eyes
        if (lower.contains("vampire") || lower.contains("ghoul")) {
            boolean ghoul = lower.contains("ghoul");
            int hair = rng.nextBoolean() ? 0xE6E6EE : 0x1D1A22;
            int eye = rng.nextInt(3) == 0 ? 0xE5B84B : 0xC9184A;
            return new AppearanceGenetics(safeRace, "vampire:noble_humanoid", "", true, ghoul ? 0xC9C5BF : 0xF4EEF2, hair, eye, 0x590D22, style, 1.00f);
        }

        // 13. Wight / Skeleton lineage (wight, wight_king, spirit_skeleton, divine_skeleton) — Adalmann
        if (lower.contains("wight") || lower.contains("skeleton")) {
            return new AppearanceGenetics(safeRace, "undead:wight_humanoid", "", true, 0xD8DCE2, 0xB8C4D4, 0x48CAE4, 0x7209B7, style, 1.02f);
        }

        // 14. Daemon lineage — all 7 canonical Tensura Primordial lineages (Noir, Blanc, Jaune, Violet, Rouge, Bleu, Vert)
        if (lower.contains("daemon") || lower.contains("devil") || lower.contains("demon")) {
            int lineage = rng.nextInt(7);
            int hair, eye, accent;
            switch (lineage) {
                case 0 -> { hair = 0x1B1821; eye = 0xE5B84B; accent = 0x9E1B32; } // Noir (Diablo)
                case 1 -> { hair = 0xF2F2F7; eye = 0xC9184A; accent = 0xD8D4E0; } // Blanc (Testarossa)
                case 2 -> { hair = 0xF2C94C; eye = 0x3B82F6; accent = 0xD99B2B; } // Jaune (Carrera)
                case 3 -> { hair = 0x7E4BB8; eye = 0xF2C94C; accent = 0x5B2C8E; } // Violet (Ultima)
                case 4 -> { hair = 0xB81D33; eye = 0xE63946; accent = 0x7A1020; } // Rouge (Guy)
                case 5 -> { hair = 0x4A8FE7; eye = 0x90E0EF; accent = 0x2B5EA8; } // Bleu (Misery)
                default -> { hair = 0x2E8B57; eye = 0xF4A261; accent = 0x1E6B42; } // Vert (Rain)
            }
            return new AppearanceGenetics(safeRace, "daemon:primordial_humanoid", "", true, 0xF0DFD8, hair, eye, accent, style, 1.04f);
        }

        // 15. Human lineage (human, enlightened_human, human_saint, divine_human) & fallback
        return new AppearanceGenetics(safeRace, DEFAULT_SUBTYPE_ID, "", true, 0xF2D3B8, 0x3B2F2F, 0x4A7C59, 0xC8A97E, style, 1.00f);
    }

    private static AppearanceGenetics defaultForBeastfolkSubtype(String raceId, String subtype, String style) {
        return switch (subtype) {
            case "beastfolk:wolf" -> new AppearanceGenetics(raceId, subtype, "", true, 0xEED4BE, 0x5B6472, 0xF2C14E, 0xC9D1DC, style, 1.03f);
            case "beastfolk:lion" -> new AppearanceGenetics(raceId, subtype, "", true, 0xE9C79E, 0xD99B2B, 0xE08A1E, 0x8C5214, style, 1.06f);
            case "beastfolk:tiger" -> new AppearanceGenetics(raceId, subtype, "", true, 0xF0CFAF, 0xE07A22, 0xF2B705, 0x231F20, style, 1.05f);
            case "beastfolk:cat" -> new AppearanceGenetics(raceId, subtype, "", true, 0xE9C7AD, 0xA46B3A, 0x87B46A, 0xE2C8A8, style, 0.97f);
            case "beastfolk:panther" -> new AppearanceGenetics(raceId, subtype, "", true, 0xDFC2AC, 0x1F2028, 0x4EE2B8, 0x3B2D52, style, 1.01f);
            case "beastfolk:fox" -> new AppearanceGenetics(raceId, subtype, "", true, 0xF5DDD0, 0xD95D24, 0xF4B942, 0xFFF4E6, style, 0.96f);
            case "beastfolk:snake" -> new AppearanceGenetics(raceId, subtype, "", true, 0xE6DEC8, 0x2E5E4E, 0xD4AF37, 0x4FA872, style, 1.02f);
            case "beastfolk:bear" -> new AppearanceGenetics(raceId, subtype, "", true, 0xD9B69A, 0x5C3A21, 0x7A4A24, 0x3B2414, style, 1.12f);
            case "beastfolk:rabbit" -> new AppearanceGenetics(raceId, subtype, "", true, 0xF7E3D7, 0xECE8E1, 0xE05A7A, 0xF4B8C5, style, 0.94f);
            case "beastfolk:bird" -> new AppearanceGenetics(raceId, subtype, "", true, 0xF0D8C4, 0x3A6EA5, 0xF2C94C, 0x8CC0DE, style, 0.98f);
            default -> new AppearanceGenetics(raceId, "beastfolk:wolf", "", true, 0xEED4BE, 0x5B6472, 0xF2C14E, 0xC9D1DC, style, 1.02f);
        };
    }

    private static int blendRgb(int rgbA, int rgbB, float t, Random rng, int jitter) {
        int rA = (rgbA >> 16) & 0xFF, gA = (rgbA >> 8) & 0xFF, bA = rgbA & 0xFF;
        int rB = (rgbB >> 16) & 0xFF, gB = (rgbB >> 8) & 0xFF, bB = rgbB & 0xFF;
        int r = clampByte(Math.round(rA * (1.0f - t) + rB * t) + nextJitter(rng, jitter));
        int g = clampByte(Math.round(gA * (1.0f - t) + gB * t) + nextJitter(rng, jitter));
        int b = clampByte(Math.round(bA * (1.0f - t) + bB * t) + nextJitter(rng, jitter));
        return (r << 16) | (g << 8) | b;
    }

    private static int nextJitter(Random rng, int maxAbs) {
        if (maxAbs <= 0) return 0;
        return rng.nextInt(maxAbs * 2 + 1) - maxAbs;
    }

    private static int clampByte(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static float clampScale(float v) {
        if (Float.isNaN(v) || Float.isInfinite(v)) return 1.0f;
        return Math.max(MIN_HEIGHT_SCALE, Math.min(MAX_HEIGHT_SCALE, v));
    }

    private static String sanitizeSlug(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.isEmpty() ? "human_standard" : sb.toString();
    }
}
