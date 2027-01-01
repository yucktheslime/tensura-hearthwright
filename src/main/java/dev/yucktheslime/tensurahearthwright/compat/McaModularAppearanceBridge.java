package dev.yucktheslime.tensurahearthwright.compat;

import dev.yucktheslime.tensurahearthwright.data.ModularAppearance;
import net.minecraft.world.entity.LivingEntity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Reflection-safe bridge into MCA 1.21.1 VillagerLike / Traits.DWARFISM / AgeState / Dye APIs.
 * Zero static links to net.conczin.mca so dedicated servers and non-MCA environments load cleanly.
 */
public final class McaModularAppearanceBridge {
    private static boolean probed = false;
    private static Class<?> villagerLikeCls;
    private static Object traitDwarfism;
    private static Method getTraitsMethod;
    private static Method hasTraitMethod;
    private static Method addTraitMethod;
    private static Method removeTraitMethod;
    private static Method setSkinDyeMethod;
    private static Method setHairDyeMethod;
    private static Method setEyeDyeMethod;
    private static Method getAgeStateMethod;
    private static Method getSkinDyeMethod;
    private static Method getHairDyeMethod;
    private static Method getEyeDyeMethod;
    private static Method getSkinMethod;
    private static Method setEyeLeftDyeMethod;
    private static Method getRawVerticalMethod;
    private static Method getVillagerDimensionsMethod;
    private static Method getGeneticsMethod;
    private static Method getGenderMethod;
    private static Method genderScaleMethod;
    private static Method dimensionHeightMethod;

    private McaModularAppearanceBridge() {}

    private static void probe() {
        if (probed) return;
        probed = true;
        if (!ModCompat.isMcaLoaded()) return;
        try {
            villagerLikeCls = Class.forName("net.conczin.mca.entity.VillagerLike");
            Class<?> traitsCls = Class.forName("net.conczin.mca.entity.ai.Traits");
            Class<?> traitCls = Class.forName("net.conczin.mca.entity.ai.Traits$Trait");
            Field dwarfField = traitsCls.getField("DWARFISM");
            traitDwarfism = dwarfField.get(null);

            getTraitsMethod = villagerLikeCls.getMethod("getTraits");
            hasTraitMethod = traitsCls.getMethod("hasTrait", traitCls);
            addTraitMethod = traitsCls.getMethod("addTrait", traitCls);
            removeTraitMethod = traitsCls.getMethod("removeTrait", traitCls);

            setSkinDyeMethod = villagerLikeCls.getMethod("setSkinDye", int.class);
            setHairDyeMethod = villagerLikeCls.getMethod("setHairDye", int.class);
            setEyeDyeMethod = villagerLikeCls.getMethod("setEyeDye", int.class);
            getAgeStateMethod = villagerLikeCls.getMethod("getAgeState");
            getSkinDyeMethod = optionalMethod("getSkinDye");
            getHairDyeMethod = optionalMethod("getHairDye");
            getEyeDyeMethod = optionalMethod("getEyeDye");
            getSkinMethod = optionalMethod("getSkin");
            setEyeLeftDyeMethod = optionalMethod("setEyeLeftDye", int.class);
            getRawVerticalMethod = optionalMethod("getRawVerticalScaleFactor");
            getVillagerDimensionsMethod = optionalMethod("getVillagerDimensions");
            getGeneticsMethod = optionalMethod("getGenetics");
        } catch (Throwable ignored) {
            villagerLikeCls = null;
        }
    }

    private static Method optionalMethod(String name, Class<?>... params) {
        try {
            return villagerLikeCls.getMethod(name, params);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Current MCA skin path ("" when MCA picks by genetics). Used only to compensate dye multiplication. */
    public static String skinPath(LivingEntity entity) {
        if (!isVillagerLike(entity) || getSkinMethod == null) return "";
        try {
            Object v = getSkinMethod.invoke(entity);
            return v == null ? "" : v.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static int skinDye(LivingEntity entity) { return readDye(entity, getSkinDyeMethod, 0xFF000000); }
    public static int hairDye(LivingEntity entity) { return readDye(entity, getHairDyeMethod, 0xFF000000); }
    public static int eyeDye(LivingEntity entity) { return readDye(entity, getEyeDyeMethod, -1); }

    private static int readDye(LivingEntity entity, Method getter, int fallback) {
        if (getter == null || !isVillagerLike(entity)) return fallback;
        try {
            return (Integer) getter.invoke(entity);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    /**
     * Race color lock: writes MCA's own synced skin/hair/eye dye overrides so MCA's SkinLayer, HairLayer,
     * FaceLayer and DynamicSkinCache stitched skin (used by the Hearthwright morphed body) all render the
     * canonical race color. ClothingLayer never reads these dyes, so outfits stay untouched. MCA genetics
     * are not modified. A null hairDye leaves the hair color alone. Returns true if anything changed.
     */
    public static boolean applyRaceLockDyes(LivingEntity entity, int skinDye, Integer hairDye, Integer eyeDye) {
        if (entity == null || entity.level().isClientSide || !isVillagerLike(entity)) return false;
        boolean changed = false;
        try {
            int s = explicitDye(skinDye), h = hairDye == null ? 0 : explicitDye(hairDye);
            Integer e = eyeDye == null ? null : 0xff000000 | (eyeDye & 0xffffff);
            if (setSkinDyeMethod != null && skinDye(entity) != s) { setSkinDyeMethod.invoke(entity, s); changed = true; }
            if (hairDye != null && setHairDyeMethod != null && hairDye(entity) != h) { setHairDyeMethod.invoke(entity, h); changed = true; }
            if (e != null && setEyeDyeMethod != null && eyeDye(entity) != e) { setEyeDyeMethod.invoke(entity, e); changed = true; }
            if (e != null && setEyeLeftDyeMethod != null) {
                try { setEyeLeftDyeMethod.invoke(entity, e); } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {
        }
        return changed;
    }

    /** Removes the MCA hair dye so the villager's own genetic hair color shows again. */
    public static void clearHairDye(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide || !isVillagerLike(entity) || setHairDyeMethod == null) return;
        try { setHairDyeMethod.invoke(entity, 0xFF000000); } catch (Throwable ignored) {}
    }

    /** Raw MCA VillagerLike check without the v0.6.1 hybrid-preservation filter. */
    public static boolean isVillagerLikeRaw(LivingEntity entity) {
        probe();
        return entity != null && villagerLikeCls != null && villagerLikeCls.isInstance(entity);
    }

    /**
     * MCA villager check used by every Hearthwright appearance/race hook. v0.6.1: custom non-standard MCA
     * villager classes and IFC-Integrations hybrids (mermaid/siren etc.) are reported as not managed, so
     * Hearthwright leaves their appearance untouched.
     */
    public static boolean isVillagerLike(LivingEntity entity) {
        if (!isVillagerLikeRaw(entity)) return false;
        return !IfcHybridGuard.shouldLeaveUntouched(entity);
    }

    /**
     * Reconciles MCA's real Traits.DWARFISM (0.65 vertical / 0.85 horizontal) for dwarven lineage.
     * Tracks race ownership so unrelated natural dwarfism is never removed on race switch.
     */
    public static boolean reconcileDwarfism(LivingEntity entity, String subtype, boolean previouslyRaceOwned) {
        if (entity == null || entity.level().isClientSide || !isVillagerLike(entity) || traitDwarfism == null) {
            return previouslyRaceOwned;
        }
        try {
            boolean dwarf = ModularAppearance.dwarf(subtype);
            Object traits = getTraitsMethod.invoke(entity);
            if (traits == null) return previouslyRaceOwned;
            boolean present = (Boolean) hasTraitMethod.invoke(traits, traitDwarfism);
            if (dwarf && !present) {
                addTraitMethod.invoke(traits, traitDwarfism);
                entity.refreshDimensions();
                return true;
            }
            if (!dwarf && previouslyRaceOwned && present) {
                removeTraitMethod.invoke(traits, traitDwarfism);
                entity.refreshDimensions();
                return false;
            }
            return dwarf && previouslyRaceOwned;
        } catch (Throwable ignored) {
            return previouslyRaceOwned;
        }
    }

    /** Only explicit owner edits should set MCA dye overrides. Keeps natural genetics otherwise. */
    public static void dyeMca(LivingEntity entity, Integer skinRgb, Integer hairRgb, Integer eyeRgb) {
        if (entity == null || entity.level().isClientSide || !isVillagerLike(entity)) return;
        try {
            if (skinRgb != null && setSkinDyeMethod != null) setSkinDyeMethod.invoke(entity, explicitDye(skinRgb));
            if (hairRgb != null && setHairDyeMethod != null) setHairDyeMethod.invoke(entity, explicitDye(hairRgb));
            if (eyeRgb != null && setEyeDyeMethod != null) setEyeDyeMethod.invoke(entity, 0xff000000 | (eyeRgb & 0xffffff));
        } catch (Throwable ignored) {
        }
    }

    private static int explicitDye(int rgb) {
        return 0xff000000 | Math.max(1, rgb & 0xffffff);
    }

    /**
     * Remove MCA's random natural DWARFISM from a villager whose Tensura race is not a Dwarf, so the
     * race keeps natural body proportions (a natural dwarf scaled back up to its race height would be
     * ~1.3x too wide). Returns true if the trait was removed.
     */
    public static boolean clearNaturalDwarfism(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide || !isVillagerLike(entity) || traitDwarfism == null) return false;
        try {
            Object traits = getTraitsMethod.invoke(entity);
            if (traits == null) return false;
            if ((Boolean) hasTraitMethod.invoke(traits, traitDwarfism)) {
                removeTraitMethod.invoke(traits, traitDwarfism);
                entity.refreshDimensions();
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** MCA raw vertical scale (genetics SIZE * traits * age dimensions * gender); NaN if unavailable. */
    public static float rawVerticalScale(LivingEntity entity) {
        if (!isVillagerLike(entity) || getRawVerticalMethod == null) return Float.NaN;
        try {
            return (Float) getRawVerticalMethod.invoke(entity);
        } catch (Throwable ignored) {
            return Float.NaN;
        }
    }

    /** MCA current age-state height factor (adult 1.0, teen 0.85, child 0.65, toddler 0.55, baby 0.4); 1 if unavailable. */
    public static float ageHeightFactor(LivingEntity entity) {
        if (!isVillagerLike(entity) || getVillagerDimensionsMethod == null) return 1.0f;
        try {
            Object dims = getVillagerDimensionsMethod.invoke(entity);
            if (dims == null) return 1.0f;
            if (dimensionHeightMethod == null || !dimensionHeightMethod.getDeclaringClass().isInstance(dims)) {
                dimensionHeightMethod = dims.getClass().getMethod("getHeight");
                dimensionHeightMethod.setAccessible(true);
            }
            return (Float) dimensionHeightMethod.invoke(dims);
        } catch (Throwable ignored) {
            return 1.0f;
        }
    }

    /** MCA gender height factor (male 0.9, female 0.85 by default, averaged for neutral); NaN if unavailable. */
    public static float genderScaleFactor(LivingEntity entity) {
        if (!isVillagerLike(entity) || getGeneticsMethod == null) return Float.NaN;
        try {
            Object g = getGeneticsMethod.invoke(entity);
            if (g == null) return Float.NaN;
            if (getGenderMethod == null || !getGenderMethod.getDeclaringClass().isInstance(g)) {
                getGenderMethod = g.getClass().getMethod("getGender");
                getGenderMethod.setAccessible(true);
            }
            Object gender = getGenderMethod.invoke(g);
            if (gender == null) return Float.NaN;
            if (genderScaleMethod == null) {
                genderScaleMethod = gender.getClass().getMethod("getScaleFactor");
                genderScaleMethod.setAccessible(true);
            }
            return (Float) genderScaleMethod.invoke(gender);
        } catch (Throwable ignored) {
            return Float.NaN;
        }
    }

    public static boolean hasDwarfism(LivingEntity entity) {
        if (!isVillagerLike(entity) || traitDwarfism == null) return false;
        try {
            Object traits = getTraitsMethod.invoke(entity);
            return traits != null && (Boolean) hasTraitMethod.invoke(traits, traitDwarfism);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * MCA gender name of an MCA villager ("MALE", "FEMALE", "NEUTRAL", "UNASSIGNED") via
     * getGenetics().getGender(); "" if the entity is not an MCA villager or it cannot be read.
     */
    public static String genderName(LivingEntity entity) {
        if (!isVillagerLike(entity) || getGeneticsMethod == null) return "";
        try {
            Object g = getGeneticsMethod.invoke(entity);
            if (g == null) return "";
            if (getGenderMethod == null || !getGenderMethod.getDeclaringClass().isInstance(g)) {
                getGenderMethod = g.getClass().getMethod("getGender");
                getGenderMethod.setAccessible(true);
            }
            Object gender = getGenderMethod.invoke(g);
            return gender == null ? "" : gender.toString().toUpperCase(java.util.Locale.ROOT);
        } catch (Throwable ignored) {
            return "";
        }
    }

    /** True only for MCA villagers whose MCA gender is MALE (any age). */
    public static boolean isMale(LivingEntity entity) {
        return "MALE".equals(genderName(entity));
    }

    /**
     * Beard gate: beard-slot traits (beard_dwarf_braided and every other "beard" trait) may only be
     * assigned to or rendered on adult MALE MCA villagers. Female, neutral, non-adult, and non-MCA
     * entities never get a beard.
     */
    public static boolean allowsBeard(LivingEntity entity) {
        return entity != null && isVillagerLike(entity) && adult(entity) && isMale(entity);
    }

    /**
     * True when the entity is an MCA villager that must not carry a beard (female, neutral or
     * unassigned gender). Male children return false so an inherited beard stays stored until
     * adulthood (it is never rendered before adulthood). Non-MCA entities return false.
     */
    public static boolean beardForbiddenByGender(LivingEntity entity) {
        String g = genderName(entity);
        return !g.isEmpty() && !"MALE".equals(g);
    }

    public static boolean adult(LivingEntity entity) {
        if (entity == null || entity.isBaby()) return false;
        if (!isVillagerLike(entity) || getAgeStateMethod == null) return true;
        try {
            Object ageState = getAgeStateMethod.invoke(entity);
            return ageState != null && "ADULT".equalsIgnoreCase(ageState.toString());
        } catch (Throwable ignored) {
            return false;
        }
    }
}
