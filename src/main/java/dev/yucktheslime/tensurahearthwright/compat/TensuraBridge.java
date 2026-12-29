package dev.yucktheslime.tensurahearthwright.compat;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;

/**
 * Verified reflection-safe bridge into tensura-neoforge-2.0.1.2.jar & ManasCore:
 * - TensuraStorages#getExistenceFrom(LivingEntity) -> IExistence
 * - TensuraStorages#getUniqueStorageFrom(Level) -> ITrulyUnique#hasSkill(ResourceLocation)
 * - RaceAPI#getRaceFrom(LivingEntity) -> Races#getRace() -> Optional<ManasRaceInstance> (#getRace(), #is(TagKey))
 * - TensuraRace#getIntrinsicLearnable(ManasRaceInstance, LivingEntity) -> List<TensuraSkill>
 * - Skill#getType() -> Skill.SkillType (INTRINSIC filtered to prevent race-bound leaks onto hybrids)
 * - SkillAPI#getSkillsFrom(LivingEntity) -> SkillStorage (works on ANY LivingEntity, including VillagerEntityMCA)
 * - SkillHelper#learnSkill(LivingEntity, ManasSkillInstance, int, MutableComponent) -> boolean
 *   (Bytecode-verified: AbilityHandler's UNLOCK_SKILL listener guards ServerPlayer triggers with instanceof,
 *    and setting NoMagiculeCost=true on the instance tag + passing null message avoids magicule drain and chat spam.)
 */
public final class TensuraBridge {
    private static final List<String> KNOWN_RACE_TAGS = List.of(
        "tensura:races/human_like",
        "tensura:races/beastfolk",
        "tensura:races/daemon",
        "tensura:races/slime",
        "tensura:races/undead",
        "tensura:races/spiritual",
        "tensura:races/divine",
        "tensura:races/no_blood"
    );

    private static boolean initialized = false;
    private static boolean available = false;

    private static Method getExistenceFrom;
    private static Method getUniqueStorageFrom;
    private static Method existenceGetEp;
    private static Method existenceSetEp;
    private static Method existenceGetMagicule;
    private static Method existenceSetMagicule;
    private static Method existenceGetName;
    private static Method existenceGetPermanentOwner;
    private static Method existenceGetTemporaryOwner;
    private static Method existenceGetSummoner;
    private static Method uniqueHasSkill;

    // ManasCore Race API
    private static Method raceApiGetRaceFrom;
    private static Method racesGetRace;
    private static Method raceInstanceGetRace;
    private static Method raceInstanceIsTag;
    private static ResourceKey<Registry<Object>> raceRegistryKey;
    private static Class<?> tensuraRaceCls;
    private static Method tensuraRaceGetIntrinsicLearnable;

    // ManasCore Skill API & Tensura SkillType
    private static Method skillApiGetSkillsFrom;
    private static Method skillStorageGetLearnedSkills;
    private static Method skillInstanceGetSkill;
    private static Method skillInstanceIsTemporary;
    private static Method skillInstanceGetOrCreateTag;
    private static Method manasSkillCreateDefaultInstance;
    private static Method skillHelperLearnSkillInstance;
    private static Method skillHelperLearnSkillFallback;
    private static Class<?> tensuraSkillBaseCls;
    private static Method tensuraSkillGetType;
    private static Object skillTypeIntrinsic;

    // Phase 3 & 4: True Demon Lord / Hero, Aura, and Active Skill Casting on LivingEntity
    private static Method existenceIsTrueDemonLord;
    private static Method existenceIsDemonLordSeed;
    private static Method existenceIsTrueHero;
    private static Method existenceIsHeroEgg;
    private static Method existenceGetAura;
    private static Method existenceIsSpiritualForm;
    private static Method existenceSetSpiritualForm;
    private static Method existenceMarkDirty;
    private static Method energyGetMaxMagicule;
    private static Method energySetMaxMagicule;
    private static Method energyGetMaxEp;
    private static Method energyGainAura;
    private static Method energyGainMagicule;
    private static Object maxEnergyGain;
    private static Class<?> tensuraSkillCls;
    private static Class<?> tensuraMagicCls;
    private static Method tensuraSkillIsOutOfEnergy;
    private static Method tensuraMagicCanActivate;
    private static Method tensuraMagicIsInstantCast;
    private static Method manasSkillOnPressed;
    private static Method manasSkillOnRelease;
    private static Method skillInstanceIsOnCoolDown;

    private TensuraBridge() {}

    @SuppressWarnings("unchecked")
    private static void ensureInit() {
        if (initialized) return;
        initialized = true;
        if (!ModCompat.isTensuraLoaded()) return;

        try {
            Class<?> storagesCls = Class.forName("io.github.manasmods.tensura.storage.TensuraStorages");
            Class<?> existenceCls = Class.forName("io.github.manasmods.tensura.storage.ep.IExistence");
            Class<?> uniqueCls = Class.forName("io.github.manasmods.tensura.storage.unique.ITrulyUnique");

            getExistenceFrom = storagesCls.getMethod("getExistenceFrom", LivingEntity.class);
            getUniqueStorageFrom = storagesCls.getMethod("getUniqueStorageFrom", Level.class);

            existenceGetEp = existenceCls.getMethod("getEP");
            existenceSetEp = existenceCls.getMethod("setEP", double.class);
            existenceGetMagicule = existenceCls.getMethod("getMagicule");
            existenceSetMagicule = existenceCls.getMethod("setMagicule", double.class);
            // Cache reflective method lookup only; never cache a creature's name/owner.
            // Optional binding must not disable unrelated Tensura storage on a version without these hooks.
            try {
                existenceGetName = existenceCls.getMethod("getName");
                existenceGetPermanentOwner = existenceCls.getMethod("getPermanentOwner");
                existenceGetTemporaryOwner = existenceCls.getMethod("getTemporaryOwner");
                existenceGetSummoner = existenceCls.getMethod("getSummoner");
            } catch (Throwable ignored) {}
            existenceIsTrueDemonLord = existenceCls.getMethod("isTrueDemonLord");
            existenceIsDemonLordSeed = existenceCls.getMethod("isDemonLordSeed");
            existenceIsTrueHero = existenceCls.getMethod("isTrueHero");
            existenceIsHeroEgg = existenceCls.getMethod("isHeroEgg");
            existenceGetAura = existenceCls.getMethod("getAura");
            // Spiritual form (Tensura spawn_as_spiritual races such as Lesser Daemon). Optional bind.
            try {
                existenceIsSpiritualForm = existenceCls.getMethod("isSpiritualForm");
                existenceSetSpiritualForm = existenceCls.getMethod("setSpiritualForm", boolean.class);
                existenceMarkDirty = existenceCls.getMethod("markDirty");
            } catch (Throwable ignored) {}
            try {
                Class<?> energyCls = Class.forName("io.github.manasmods.tensura.util.EnergyHelper");
                energyGetMaxMagicule = energyCls.getMethod("getMaxMagicule", LivingEntity.class);
                energySetMaxMagicule = energyCls.getMethod("setMaxMagicule", LivingEntity.class, double.class);
            } catch (Throwable t) {
                TensuraHearthwrightMod.LOGGER.debug("[TensuraBridge] EnergyHelper max-magicule bind note: {}", t.getMessage());
            }
            // Native permanent work progression is optional independently of legacy current-EP readers.
            try {
                Class<?> energy = Class.forName("io.github.manasmods.tensura.util.EnergyHelper");
                Class<?> gain = Class.forName("io.github.manasmods.tensura.util.EnergyHelper$GainType");
                energyGetMaxEp = energy.getMethod("getMaxEP", LivingEntity.class);
                energyGainAura = energy.getMethod("gainAura", LivingEntity.class, double.class, gain);
                energyGainMagicule = energy.getMethod("gainMagicule", LivingEntity.class, double.class, gain);
                maxEnergyGain = gain.getField("MAX").get(null);
            } catch (Throwable t) {
                TensuraHearthwrightMod.LOGGER.debug("[TensuraBridge] Native work capacity bind note: {}", t.getMessage());
            }
            uniqueHasSkill = uniqueCls.getMethod("hasSkill", ResourceLocation.class);

            // Race API (optional soft bind)
            try {
                Class<?> raceApiCls = Class.forName("io.github.manasmods.manascore.race.api.RaceAPI");
                Class<?> racesCls = Class.forName("io.github.manasmods.manascore.race.api.Races");
                Class<?> raceInstCls = Class.forName("io.github.manasmods.manascore.race.api.ManasRaceInstance");
                raceApiGetRaceFrom = raceApiCls.getMethod("getRaceFrom", LivingEntity.class);
                racesGetRace = racesCls.getMethod("getRace");
                raceInstanceGetRace = raceInstCls.getMethod("getRace");
                raceInstanceIsTag = raceInstCls.getMethod("is", TagKey.class);
                // ManasCore 4.x registers the race registry as manascore_race:races (ModuleConstants.MOD_ID = "manascore_race").
                // The old "manascore:races" key made every TagKey lookup miss, so getRaceTags() was always empty and
                // every cross-race pair (e.g. Elf + Human) fell through to ADOPTION_ONLY.
                raceRegistryKey = ResourceKey.createRegistryKey(ResourceLocation.parse("manascore_race:races"));

                tensuraRaceCls = Class.forName("io.github.manasmods.tensura.race.TensuraRace");
                tensuraRaceGetIntrinsicLearnable = tensuraRaceCls.getMethod("getIntrinsicLearnable", raceInstCls, LivingEntity.class);
            } catch (Throwable t) {
                TensuraHearthwrightMod.LOGGER.debug("[TensuraBridge] RaceAPI bind note: {}", t.getMessage());
            }

            // Skill API (optional soft bind)
            try {
                Class<?> skillApiCls = Class.forName("io.github.manasmods.manascore.skill.api.SkillAPI");
                Class<?> skillStorageCls = Class.forName("io.github.manasmods.manascore.skill.impl.SkillStorage");
                Class<?> skillInstCls = Class.forName("io.github.manasmods.manascore.skill.api.ManasSkillInstance");
                Class<?> manasSkillCls = Class.forName("io.github.manasmods.manascore.skill.api.ManasSkill");
                Class<?> skillHelperCls = Class.forName("io.github.manasmods.tensura.ability.SkillHelper");

                skillApiGetSkillsFrom = skillApiCls.getMethod("getSkillsFrom", LivingEntity.class);
                skillStorageGetLearnedSkills = skillStorageCls.getMethod("getLearnedSkills");
                skillInstanceGetSkill = skillInstCls.getMethod("getSkill");
                skillInstanceIsTemporary = skillInstCls.getMethod("isTemporarySkill");
                skillInstanceGetOrCreateTag = skillInstCls.getMethod("getOrCreateTag");
                manasSkillCreateDefaultInstance = manasSkillCls.getMethod("createDefaultInstance");
                try {
                    manasSkillOnPressed = manasSkillCls.getMethod("onPressed", skillInstCls, LivingEntity.class, int.class, int.class);
                } catch (Throwable ignored) {}
                try {
                    manasSkillOnRelease = manasSkillCls.getMethod("onRelease", skillInstCls, LivingEntity.class, int.class, int.class, int.class);
                } catch (Throwable ignored) {}
                try {
                    skillInstanceIsOnCoolDown = skillInstCls.getMethod("isOnCoolDown");
                } catch (Throwable ignored) {}
                try {
                    tensuraSkillCls = Class.forName("io.github.manasmods.tensura.ability.TensuraSkill");
                    tensuraSkillIsOutOfEnergy = tensuraSkillCls.getMethod("isOutOfEnergy", LivingEntity.class, skillInstCls, int.class, float.class);
                    tensuraMagicCls = Class.forName("io.github.manasmods.tensura.ability.magic.Magic");
                    tensuraMagicCanActivate = tensuraMagicCls.getMethod("canActivateSkill", skillInstCls, LivingEntity.class, int.class);
                    tensuraMagicIsInstantCast = tensuraMagicCls.getMethod("isInstantCast", skillInstCls, LivingEntity.class);
                } catch (Throwable ignored) {}

                skillHelperLearnSkillFallback = skillHelperCls.getMethod("learnSkill", LivingEntity.class, manasSkillCls);
                try {
                    skillHelperLearnSkillInstance = skillHelperCls.getMethod(
                        "learnSkill", LivingEntity.class, skillInstCls, int.class, MutableComponent.class
                    );
                } catch (NoSuchMethodException ignored) {
                    skillHelperLearnSkillInstance = null;
                }

                // Intrinsic skill type detection (io.github.manasmods.tensura.ability.skill.Skill$SkillType.INTRINSIC)
                try {
                    tensuraSkillBaseCls = Class.forName("io.github.manasmods.tensura.ability.skill.Skill");
                    tensuraSkillGetType = tensuraSkillBaseCls.getMethod("getType");
                    Class<?> skillTypeEnum = Class.forName("io.github.manasmods.tensura.ability.skill.Skill$SkillType");
                    for (Object constant : skillTypeEnum.getEnumConstants()) {
                        if ("INTRINSIC".equals(((Enum<?>) constant).name())) {
                            skillTypeIntrinsic = constant;
                            break;
                        }
                    }
                } catch (Throwable ignored) {
                }
            } catch (Throwable t) {
                TensuraHearthwrightMod.LOGGER.debug("[TensuraBridge] SkillAPI bind note: {}", t.getMessage());
            }

            available = true;
        } catch (Throwable t) {
            TensuraHearthwrightMod.LOGGER.warn("[TensuraBridge] Failed to bind Tensura 2.0.1.2 storage hooks: {}", t.getMessage());
        }
    }

    public static boolean isAvailable() {
        ensureInit();
        return available;
    }

    public static OptionalDouble getEp(LivingEntity entity) {
        ensureInit();
        if (!available || entity == null) return OptionalDouble.empty();
        try {
            Object ex = getExistenceFrom.invoke(null, entity);
            if (ex == null) return OptionalDouble.empty();
            return OptionalDouble.of((double) existenceGetEp.invoke(ex));
        } catch (Throwable t) {
            return OptionalDouble.empty();
        }
    }

    public static OptionalDouble getMaxMagicules(LivingEntity entity) {
        ensureInit();
        if (!available || entity == null || energyGetMaxMagicule == null) return OptionalDouble.empty();
        try {
            return OptionalDouble.of((double) energyGetMaxMagicule.invoke(null, entity));
        } catch (Throwable t) {
            return OptionalDouble.empty();
        }
    }

    /** Takes magicules away. False, with nothing changed, if there aren't enough or Tensura isn't available. */
    public static boolean spendMagicules(LivingEntity entity, double amount) {
        ensureInit();
        if (!available || entity == null || entity.level().isClientSide || !Double.isFinite(amount) || amount < 0) return false;
        try {
            Object ex = getExistenceFrom.invoke(null, entity);
            if (ex == null) return false;
            double now = (double) existenceGetMagicule.invoke(ex);
            if (!Double.isFinite(now) || now < amount) return false;
            existenceSetMagicule.invoke(ex, now - amount);
            sync(ex);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Tensura keeps magicules in a ManasCore storage, which sends itself to the client once it is marked dirty. Harmless if it already was. */
    private static void sync(Object storage) {
        for (Class<?> c = storage.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod("markDirty");
                if (m.trySetAccessible()) m.invoke(storage);
                return;
            } catch (NoSuchMethodException next) {
                // look in the parent class
            } catch (ReflectiveOperationException | RuntimeException e) {
                return;
            }
        }
    }

    /** Native storage only; never creates another mana bar or changes maximum EP/magicules. */
    public static double restoreMagicules(LivingEntity entity, double amount) {
        ensureInit();
        if (!available || entity == null || entity.level().isClientSide || !Double.isFinite(amount) || amount <= 0) return 0;
        try {
            Object ex = getExistenceFrom.invoke(null, entity);
            if (ex == null) return 0;
            double now = ((Number) existenceGetMagicule.invoke(ex)).doubleValue();
            double max = getMaxMagicules(entity).orElse(0);
            if (!Double.isFinite(now) || !Double.isFinite(max) || now < 0 || now >= max) return 0;
            double gain = Math.min(amount, max-now);
            existenceSetMagicule.invoke(ex, now+gain);
            sync(ex);
            return gain;
        } catch (Throwable ignored) { return 0; }
    }

    /** Allows hot-path callers to skip spatial searches if the verified ownership API cannot bind. */
    public static boolean canCheckNativeNameOwner() {
        ensureInit();
        return available && existenceGetName != null && existenceGetPermanentOwner != null;
    }

    /** Only successful native magical naming qualifies, not a nametag or temporary owner. */
    public static boolean isNamedBy(LivingEntity actor, UUID owner) {
        ensureInit();
        if (!available || actor == null || owner == null || actor.level().isClientSide
                || existenceGetName == null || existenceGetPermanentOwner == null) return false;
        try {
            Object ex = getExistenceFrom.invoke(null, actor);
            if (ex == null) return false;
            Object name = existenceGetName.invoke(ex);
            Object id = existenceGetPermanentOwner.invoke(ex);
            return name instanceof String n && !n.isBlank() && owner.equals(id);
        } catch (Throwable ignored) { return false; }
    }

    /** Fail closed for a guard target if installed Tensura naming/ownership data cannot be checked. */
    public static boolean protectedGuardTarget(LivingEntity actor) {
        if(actor==null||actor.level().isClientSide)return true;
        if(!ModCompat.isTensuraLoaded())return false;
        ensureInit();
        if(!available||existenceGetName==null||existenceGetPermanentOwner==null
                ||existenceGetTemporaryOwner==null||existenceGetSummoner==null)return true;
        try {
            Object ex=getExistenceFrom.invoke(null,actor);
            if(ex==null)return false; // no native existence attached
            Object name=existenceGetName.invoke(ex);
            return name instanceof String n&&!n.isBlank()
                ||existenceGetPermanentOwner.invoke(ex) instanceof UUID
                ||existenceGetTemporaryOwner.invoke(ex) instanceof UUID
                ||existenceGetSummoner.invoke(ex) instanceof UUID;
        } catch(Throwable ignored){return true;}
    }

    public static OptionalDouble getMagicules(LivingEntity entity) {
        ensureInit();
        if (!available || entity == null) return OptionalDouble.empty();
        try {
            Object ex = getExistenceFrom.invoke(null, entity);
            if (ex == null) return OptionalDouble.empty();
            return OptionalDouble.of((double) existenceGetMagicule.invoke(ex));
        } catch (Throwable t) {
            return OptionalDouble.empty();
        }
    }


    /** Tensura appraisal's native capacity, not the current stored energy sum. */
    public static OptionalDouble getMaxEp(LivingEntity entity) {
        ensureInit();
        if (!available || entity == null || energyGetMaxEp == null) return OptionalDouble.empty();
        try {
            double value = ((Number) energyGetMaxEp.invoke(null, entity)).doubleValue();
            return Double.isFinite(value) ? OptionalDouble.of(value) : OptionalDouble.empty();
        } catch (Throwable t) { return OptionalDouble.empty(); }
    }

    /**
     * Only verified MCA work uses this permanent native reward. Tensura 2.0.1.5's
     * IExistence.setEP instead overwrites CURRENT aura and magicules with identical halves.
     * Native GainType.MAX increases each base capacity and adds its own amount to its
     * existing current balance, clamps to effective maximum (including spiritual limits),
     * and marks the native storage dirty. Do not reset the two balances or invent a pool.
     */
    public static boolean creditNativeWorkEp(LivingEntity entity, double total) {
        ensureInit();
        if (!available || entity == null || !entity.isAlive() || entity.level().isClientSide()
                || !McaBridge.isMcaVillager(entity) || !Double.isFinite(total) || total <= 0
                || energyGainAura == null || energyGainMagicule == null || maxEnergyGain == null) return false;
        try {
            if (getExistenceFrom.invoke(null, entity) == null) return false;
            double half = total * 0.5;
            // Both methods were resolved above before either is called.
            energyGainAura.invoke(null, entity, half, maxEnergyGain);
            energyGainMagicule.invoke(null, entity, half, maxEnergyGain);
            return true;
        } catch (Throwable t) { return false; }
    }

    public static boolean addEp(LivingEntity entity, double epDelta) {
        ensureInit();
        if (!available || entity == null || epDelta <= 0.0) return false;
        try {
            Object ex = getExistenceFrom.invoke(null, entity);
            if (ex == null) return false;
            double current = 0.0;
            if (existenceGetEp != null) {
                Object raw = existenceGetEp.invoke(ex);
                if (raw instanceof Number n) current = n.doubleValue();
            }
            existenceSetEp.invoke(ex, current + epDelta);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean seedChildExistence(LivingEntity child, double ep, double magicules) {
        ensureInit();
        if (!available || child == null) return false;
        try {
            Object ex = getExistenceFrom.invoke(null, child);
            if (ex == null) return false;
            if (ep > 0) existenceSetEp.invoke(ex, ep);
            if (magicules > 0) {
                // Tensura's magicule tick applies Magicule Poison to non-spiritual mobs whose magicules exceed
                // their max magicules by the configured multiplier; raising the child's max first keeps
                // inherited magicules from killing newborn descendants (live-client finding).
                if (energyGetMaxMagicule != null && energySetMaxMagicule != null) {
                    double maxMp = (double) energyGetMaxMagicule.invoke(null, child);
                    if (maxMp < magicules) energySetMaxMagicule.invoke(null, child, magicules);
                }
                existenceSetMagicule.invoke(ex, magicules);
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isWorldUniqueSkill(Level level, ResourceLocation skillId) {
        ensureInit();
        if (!available || level == null || skillId == null) return false;
        try {
            Object uniqueStorage = getUniqueStorageFrom.invoke(null, level);
            if (uniqueStorage == null) return false;
            return (boolean) uniqueHasSkill.invoke(uniqueStorage, skillId);
        } catch (Throwable t) {
            return false;
        }
    }

    public static Optional<ResourceLocation> getRaceId(LivingEntity entity) {
        ensureInit();
        if (!available || entity == null || raceApiGetRaceFrom == null) return Optional.empty();
        try {
            Object races = raceApiGetRaceFrom.invoke(null, entity);
            if (races == null) return Optional.empty();
            Optional<?> optInst = (Optional<?>) racesGetRace.invoke(races);
            if (optInst == null || optInst.isEmpty()) return Optional.empty();
            Object raceObj = raceInstanceGetRace.invoke(optInst.get());
            if (raceObj == null) return Optional.empty();
            try {
                Method getId = raceObj.getClass().getMethod("getRegistryName");
                Object id = getId.invoke(raceObj);
                if (id instanceof ResourceLocation rl) return Optional.of(rl);
            } catch (NoSuchMethodException ignored) {
                Method getId = raceObj.getClass().getMethod("getId");
                Object id = getId.invoke(raceObj);
                if (id instanceof ResourceLocation rl) return Optional.of(rl);
            }
        } catch (Throwable ignored) {
        }
        return Optional.empty();
    }

    public static Set<String> getRaceTags(LivingEntity entity) {
        ensureInit();
        Set<String> matched = new HashSet<>();
        if (!available || entity == null || raceApiGetRaceFrom == null || raceInstanceIsTag == null) return matched;
        try {
            Object races = raceApiGetRaceFrom.invoke(null, entity);
            if (races == null) return matched;
            Optional<?> optInst = (Optional<?>) racesGetRace.invoke(races);
            if (optInst == null || optInst.isEmpty()) return matched;
            Object inst = optInst.get();
            for (String tagStr : KNOWN_RACE_TAGS) {
                ResourceLocation rl = ResourceLocation.tryParse(tagStr);
                if (rl == null) continue;
                TagKey<?> tagKey = TagKey.create(raceRegistryKey, rl);
                if ((boolean) raceInstanceIsTag.invoke(inst, tagKey)) {
                    matched.add(tagStr);
                    continue;
                }
                // Tensura 2.0.1.2 ships these files under data/tensura/tags/manascore_race/races/, but the live
                // registry binds them as tensura:<name> (verified in-game: HumanRace holder tags = [tensura:human_like]).
                // Accept the short id too, reporting the canonical "tensura:races/<name>" string used by config.
                String path = rl.getPath();
                if (path.startsWith("races/")) {
                    ResourceLocation shortRl = ResourceLocation.fromNamespaceAndPath(rl.getNamespace(), path.substring("races/".length()));
                    TagKey<?> shortKey = TagKey.create(raceRegistryKey, shortRl);
                    if ((boolean) raceInstanceIsTag.invoke(inst, shortKey)) {
                        matched.add(tagStr);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return matched;
    }

    /**
     * Returns true if the given ManasSkill object is a Tensura Skill with SkillType.INTRINSIC.
     */
    public static boolean isIntrinsicSkill(Object skill) {
        ensureInit();
        if (skill == null || tensuraSkillBaseCls == null || tensuraSkillGetType == null || skillTypeIntrinsic == null) {
            return false;
        }
        try {
            if (tensuraSkillBaseCls.isInstance(skill)) {
                return skillTypeIntrinsic.equals(tensuraSkillGetType.invoke(skill));
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * Collects skill IDs that are race-bound intrinsic learnables on the entity's current TensuraRace.
     */
    public static Set<ResourceLocation> getRaceIntrinsicSkillIds(LivingEntity entity) {
        ensureInit();
        Set<ResourceLocation> ids = new HashSet<>();
        if (!available || entity == null || raceApiGetRaceFrom == null || tensuraRaceCls == null || tensuraRaceGetIntrinsicLearnable == null) {
            return ids;
        }
        try {
            Object races = raceApiGetRaceFrom.invoke(null, entity);
            if (races == null) return ids;
            Optional<?> optInst = (Optional<?>) racesGetRace.invoke(races);
            if (optInst == null || optInst.isEmpty()) return ids;
            Object raceInst = optInst.get();
            Object raceObj = raceInstanceGetRace.invoke(raceInst);
            if (raceObj != null && tensuraRaceCls.isInstance(raceObj)) {
                Collection<?> intrinsics = (Collection<?>) tensuraRaceGetIntrinsicLearnable.invoke(raceObj, raceInst, entity);
                if (intrinsics != null) {
                    for (Object skill : intrinsics) {
                        ResourceLocation rl = resolveSkillId(skill);
                        if (rl != null) ids.add(rl);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return ids;
    }

    /**
     * Reads permanent learned ManasSkill IDs from any LivingEntity via SkillAPI#getSkillsFrom,
     * optionally filtering out intrinsic / race-bound skills.
     */
    public static List<ResourceLocation> getPermanentLearnedSkillIds(LivingEntity entity, boolean skipIntrinsic) {
        ensureInit();
        List<ResourceLocation> ids = new ArrayList<>();
        if (!available || entity == null || skillApiGetSkillsFrom == null) return ids;
        Set<ResourceLocation> raceIntrinsics = skipIntrinsic ? getRaceIntrinsicSkillIds(entity) : Set.of();
        try {
            Object storage = skillApiGetSkillsFrom.invoke(null, entity);
            if (storage == null) return ids;
            Collection<?> learned = (Collection<?>) skillStorageGetLearnedSkills.invoke(storage);
            if (learned == null) return ids;
            for (Object inst : learned) {
                if (inst == null) continue;
                if ((boolean) skillInstanceIsTemporary.invoke(inst)) continue;
                Object skill = skillInstanceGetSkill.invoke(inst);
                if (skipIntrinsic && isIntrinsicSkill(skill)) continue;
                ResourceLocation id = resolveSkillId(skill);
                if (id == null) continue;
                if (skipIntrinsic && raceIntrinsics.contains(id)) continue;
                ids.add(id);
            }
        } catch (Throwable t) {
            TensuraHearthwrightMod.LOGGER.debug("[TensuraBridge] getPermanentLearnedSkillIds note: {}", t.getMessage());
        }
        return ids;
    }

    public static List<ResourceLocation> getPermanentLearnedSkillIds(LivingEntity entity) {
        return getPermanentLearnedSkillIds(entity, true);
    }

    /**
     * Copies eligible non-unique, non-intrinsic ManasSkills from parent onto child.
     * Bytecode-verified against tensura-neoforge-2.0.1.2.jar:
     * - Sets NoMagiculeCost=true on the fresh ManasSkillInstance tag so AbilityHandler's UNLOCK_SKILL listener
     *   neither drains the child's seeded magicules nor rejects learning.
     * - Passes null for acquiringMessage via SkillHelper#learnSkill(LivingEntity, ManasSkillInstance, int, MutableComponent)
     *   so no chat/toast spam is emitted.
     */
    public static int copySkillsToChild(LivingEntity parent, LivingEntity child, Collection<ResourceLocation> allowedIds, boolean skipIntrinsic) {
        ensureInit();
        if (!available || parent == null || child == null || allowedIds.isEmpty()
            || skillApiGetSkillsFrom == null || (skillHelperLearnSkillInstance == null && skillHelperLearnSkillFallback == null)) {
            return 0;
        }
        Set<ResourceLocation> allowedSet = new HashSet<>(allowedIds);
        Set<ResourceLocation> raceIntrinsics = skipIntrinsic ? getRaceIntrinsicSkillIds(parent) : Set.of();
        int copied = 0;
        try {
            Object storage = skillApiGetSkillsFrom.invoke(null, parent);
            if (storage == null) return 0;
            Collection<?> learned = (Collection<?>) skillStorageGetLearnedSkills.invoke(storage);
            if (learned == null) return 0;
            for (Object inst : learned) {
                if (inst == null || (boolean) skillInstanceIsTemporary.invoke(inst)) continue;
                Object skill = skillInstanceGetSkill.invoke(inst);
                if (skipIntrinsic && isIntrinsicSkill(skill)) continue;
                ResourceLocation id = resolveSkillId(skill);
                if (id == null || !allowedSet.contains(id)) continue;
                if (skipIntrinsic && raceIntrinsics.contains(id)) continue;

                boolean ok;
                if (skillHelperLearnSkillInstance != null && manasSkillCreateDefaultInstance != null && skillInstanceGetOrCreateTag != null) {
                    Object freshInst = manasSkillCreateDefaultInstance.invoke(skill);
                    CompoundTag tag = (CompoundTag) skillInstanceGetOrCreateTag.invoke(freshInst);
                    if (tag != null) {
                        tag.putBoolean("NoMagiculeCost", true);
                    }
                    ok = (boolean) skillHelperLearnSkillInstance.invoke(null, child, freshInst, -1, null);
                } else {
                    ok = (boolean) skillHelperLearnSkillFallback.invoke(null, child, skill);
                }
                if (ok) copied++;
            }
        } catch (Throwable t) {
            TensuraHearthwrightMod.LOGGER.warn("[TensuraBridge] copySkillsToChild failed: {}", t.getMessage());
        }
        return copied;
    }

    /** Teaches one skill the way Tensura teaches its own monsters: for free, and switched on when it can be. True when it was new. */
    public static boolean teach(LivingEntity who, String id) {
        ensureInit();
        if (!available || who == null || skillHelperLearnSkillInstance == null || manasSkillCreateDefaultInstance == null || skillInstanceGetOrCreateTag == null) return false;
        try {
            Object registry = Class.forName("io.github.manasmods.manascore.skill.api.SkillAPI").getMethod("getSkillRegistry").invoke(null);
            Object skill = Class.forName("dev.architectury.registry.registries.Registrar").getMethod("get", ResourceLocation.class).invoke(registry, ResourceLocation.fromNamespaceAndPath("tensura", id));
            if (skill == null) return false;
            Object fresh = manasSkillCreateDefaultInstance.invoke(skill);
            ((CompoundTag) skillInstanceGetOrCreateTag.invoke(fresh)).putBoolean("NoMagiculeCost", true);
            if (!(boolean) skillHelperLearnSkillInstance.invoke(null, who, fresh, -1, null)) return false;
            Class<?> shape = Class.forName("io.github.manasmods.manascore.skill.api.ManasSkillInstance");
            if ((boolean) shape.getMethod("canBeToggled", LivingEntity.class).invoke(fresh, who)) {
                shape.getMethod("setToggled", boolean.class).invoke(fresh, true);
                shape.getMethod("onToggleOn", LivingEntity.class).invoke(fresh, who);
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            TensuraHearthwrightMod.LOGGER.warn("[TensuraBridge] {} could not learn {}: {}", who.getType(), id, e.toString());
            return false;
        }
    }

    private static ResourceLocation resolveSkillId(Object skill) {
        if (skill == null) return null;
        for (String methodName : new String[]{"getRegistryName", "getId"}) {
            try {
                Method m = skill.getClass().getMethod(methodName);
                Object res = m.invoke(skill);
                if (res instanceof ResourceLocation rl) return rl;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static boolean isTrueDemonLord(LivingEntity entity) {
        ensureInit();
        if (!available || entity == null || existenceIsTrueDemonLord == null) return false;
        try {
            Object ex = getExistenceFrom.invoke(null, entity);
            return ex != null && (boolean) existenceIsTrueDemonLord.invoke(ex);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isDemonLordSeed(LivingEntity entity) {
        ensureInit();
        if (!available || entity == null || existenceIsDemonLordSeed == null) return false;
        try {
            Object ex = getExistenceFrom.invoke(null, entity);
            return ex != null && (boolean) existenceIsDemonLordSeed.invoke(ex);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isTrueHero(LivingEntity entity) {
        ensureInit();
        if (!available || entity == null || existenceIsTrueHero == null) return false;
        try {
            Object ex = getExistenceFrom.invoke(null, entity);
            return ex != null && (boolean) existenceIsTrueHero.invoke(ex);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isHeroEgg(LivingEntity entity) {
        ensureInit();
        if (!available || entity == null || existenceIsHeroEgg == null) return false;
        try {
            Object ex = getExistenceFrom.invoke(null, entity);
            return ex != null && (boolean) existenceIsHeroEgg.invoke(ex);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Tensura native spiritual-form flag. Empty when Tensura or the hook is unavailable. */
    public static Optional<Boolean> isSpiritualForm(LivingEntity entity) {
        ensureInit();
        if (!available || entity == null || existenceIsSpiritualForm == null) return Optional.empty();
        try {
            Object ex = getExistenceFrom.invoke(null, entity);
            if (ex == null) return Optional.empty();
            return Optional.of((boolean) existenceIsSpiritualForm.invoke(ex));
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    /** Sets only this entity's native spiritual-form flag and syncs it. Never changes the race. */
    public static boolean setSpiritualForm(LivingEntity entity, boolean spiritual) {
        ensureInit();
        if (!available || entity == null || existenceSetSpiritualForm == null) return false;
        try {
            Object ex = getExistenceFrom.invoke(null, entity);
            if (ex == null) return false;
            existenceSetSpiritualForm.invoke(ex, spiritual);
            if (existenceMarkDirty != null) existenceMarkDirty.invoke(ex);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static OptionalDouble getAura(LivingEntity entity) {
        ensureInit();
        if (!available || entity == null || existenceGetAura == null) return OptionalDouble.empty();
        try {
            Object ex = getExistenceFrom.invoke(null, entity);
            if (ex == null) return OptionalDouble.empty();
            return OptionalDouble.of((double) existenceGetAura.invoke(ex));
        } catch (Throwable t) {
            return OptionalDouble.empty();
        }
    }

    public static boolean hasRaceTag(LivingEntity entity, String tagId) {
        if (entity == null || tagId == null || tagId.isBlank()) return false;
        return getRaceTags(entity).contains(tagId);
    }

    public static boolean isSlimeRace(LivingEntity entity) {
        if (entity == null) return false;
        if (hasRaceTag(entity, "tensura:races/slime")) return true;
        Optional<ResourceLocation> raceId = getRaceId(entity);
        return raceId.isPresent() && raceId.get().toString().toLowerCase().contains("slime");
    }

    /**
     * Attempts to cast one of the descendant's learned Tensura skills safely on a non-player LivingEntity.
     * Checks cooldown, energy (TensuraSkill#isOutOfEnergy), and Magic#canActivateSkill before calling
     * ManasSkill#onPressed (and onRelease for non-instant spells). Any player-coupled skill exception is
     * caught and logged at debug level so server ticks never crash.
     */
    public static Optional<String> tryCastInheritedSkill(
        LivingEntity caster,
        LivingEntity target,
        List<String> allowedSkillIds,
        int mode
    ) {
        ensureInit();
        if (!available || caster == null || target == null || allowedSkillIds == null || allowedSkillIds.isEmpty()) {
            return Optional.empty();
        }
        if (skillApiGetSkillsFrom == null || skillStorageGetLearnedSkills == null || manasSkillOnPressed == null) {
            return Optional.empty();
        }
        Set<String> allowed = new HashSet<>(allowedSkillIds);
        try {
            Object storage = skillApiGetSkillsFrom.invoke(null, caster);
            if (storage == null) return Optional.empty();
            Collection<?> learned = (Collection<?>) skillStorageGetLearnedSkills.invoke(storage);
            if (learned == null || learned.isEmpty()) return Optional.empty();

            for (Object inst : learned) {
                if (inst == null) continue;
                Object skill = skillInstanceGetSkill.invoke(inst);
                ResourceLocation id = resolveSkillId(skill);
                if (id == null || !allowed.contains(id.toString())) continue;

                if (skillInstanceIsOnCoolDown != null && (boolean) skillInstanceIsOnCoolDown.invoke(inst)) {
                    continue;
                }
                if (tensuraSkillCls != null && tensuraSkillCls.isInstance(skill) && tensuraSkillIsOutOfEnergy != null) {
                    if ((boolean) tensuraSkillIsOutOfEnergy.invoke(skill, caster, inst, mode, 1.0f)) {
                        continue;
                    }
                }
                if (tensuraMagicCls != null && tensuraMagicCls.isInstance(skill) && tensuraMagicCanActivate != null) {
                    if (!(boolean) tensuraMagicCanActivate.invoke(skill, inst, caster, mode)) {
                        continue;
                    }
                }

                // Aim caster toward target eye position before activating the skill
                aimCasterAtTarget(caster, target);

                try {
                    manasSkillOnPressed.invoke(skill, inst, caster, 0, mode);
                    if (tensuraMagicCls != null && tensuraMagicCls.isInstance(skill) && manasSkillOnRelease != null) {
                        boolean instant = tensuraMagicIsInstantCast != null && (boolean) tensuraMagicIsInstantCast.invoke(skill, inst, caster);
                        if (!instant) {
                            manasSkillOnRelease.invoke(skill, inst, caster, 0, 0, mode);
                        }
                    }
                    return Optional.of(id.toString());
                } catch (Throwable castErr) {
                    TensuraHearthwrightMod.LOGGER.debug("[TensuraBridge] Skipped skill {} for NPC {}: {}", id, caster.getName().getString(), castErr.getMessage());
                }
            }
        } catch (Throwable t) {
            TensuraHearthwrightMod.LOGGER.debug("[TensuraBridge] tryCastInheritedSkill failed: {}", t.getMessage());
        }
        return Optional.empty();
    }

    /**
     * Handle for an active Tensura skill invocation started via ManasSkill#onPressed so goals can
     * hold non-instant/channeled skills briefly and always release them cleanly in Goal#stop().
     */
    public record ActiveSkillCast(String skillId, Object skill, Object skillInstance, int mode, boolean channeled) {}

    public static void aimCasterAtTarget(LivingEntity caster, LivingEntity target) {
        if (caster == null || target == null) return;
        double dx = target.getX() - caster.getX();
        double dy = target.getEyeY() - caster.getEyeY();
        double dz = target.getZ() - caster.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yRot = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
        float xRot = (float) (-(Math.atan2(dy, horiz) * (180.0 / Math.PI)));
        caster.setYRot(yRot);
        caster.setYHeadRot(yRot);
        caster.setXRot(xRot);
    }

    /**
     * Starts an inherited Tensura skill via ManasSkill#onPressed after aiming at the target.
     * If the skill is a non-instant/channeled Magic, returns an ActiveSkillCast with channeled=true
     * so the caller can track and release it via releaseSkillCast(...) in Goal#stop().
     */
    public static Optional<ActiveSkillCast> tryStartInheritedSkillCast(
        LivingEntity caster,
        LivingEntity target,
        List<String> allowedSkillIds,
        int mode
    ) {
        ensureInit();
        if (!available || caster == null || target == null || allowedSkillIds == null || allowedSkillIds.isEmpty()) {
            return Optional.empty();
        }
        if (skillApiGetSkillsFrom == null || skillStorageGetLearnedSkills == null || manasSkillOnPressed == null) {
            return Optional.empty();
        }
        Set<String> allowed = new HashSet<>(allowedSkillIds);
        try {
            Object storage = skillApiGetSkillsFrom.invoke(null, caster);
            if (storage == null) return Optional.empty();
            Collection<?> learned = (Collection<?>) skillStorageGetLearnedSkills.invoke(storage);
            if (learned == null || learned.isEmpty()) return Optional.empty();

            for (Object inst : learned) {
                if (inst == null) continue;
                Object skill = skillInstanceGetSkill.invoke(inst);
                ResourceLocation id = resolveSkillId(skill);
                if (id == null || !allowed.contains(id.toString())) continue;

                if (skillInstanceIsOnCoolDown != null && (boolean) skillInstanceIsOnCoolDown.invoke(inst)) {
                    continue;
                }
                if (tensuraSkillCls != null && tensuraSkillCls.isInstance(skill) && tensuraSkillIsOutOfEnergy != null) {
                    if ((boolean) tensuraSkillIsOutOfEnergy.invoke(skill, caster, inst, mode, 1.0f)) {
                        continue;
                    }
                }
                if (tensuraMagicCls != null && tensuraMagicCls.isInstance(skill) && tensuraMagicCanActivate != null) {
                    if (!(boolean) tensuraMagicCanActivate.invoke(skill, inst, caster, mode)) {
                        continue;
                    }
                }

                aimCasterAtTarget(caster, target);

                try {
                    manasSkillOnPressed.invoke(skill, inst, caster, 0, mode);
                    boolean channeled = false;
                    if (tensuraMagicCls != null && tensuraMagicCls.isInstance(skill) && manasSkillOnRelease != null) {
                        boolean instant = tensuraMagicIsInstantCast != null && (boolean) tensuraMagicIsInstantCast.invoke(skill, inst, caster);
                        channeled = !instant;
                    }
                    return Optional.of(new ActiveSkillCast(id.toString(), skill, inst, mode, channeled));
                } catch (Throwable castErr) {
                    TensuraHearthwrightMod.LOGGER.debug("[TensuraBridge] Skipped skill {} for NPC {}: {}", id, caster.getName().getString(), castErr.getMessage());
                }
            }
        } catch (Throwable t) {
            TensuraHearthwrightMod.LOGGER.debug("[TensuraBridge] tryStartInheritedSkillCast failed: {}", t.getMessage());
        }
        return Optional.empty();
    }

    /**
     * Safely releases a previously started non-instant/channeled skill cast via ManasSkill#onRelease.
     * Wrapped in try/catch so interruptions (target loss, death, flee) never throw or leave channels stuck.
     */
    public static void releaseSkillCast(LivingEntity caster, ActiveSkillCast activeCast, int heldTicks) {
        if (caster == null || activeCast == null || !activeCast.channeled() || manasSkillOnRelease == null) {
            return;
        }
        try {
            manasSkillOnRelease.invoke(
                activeCast.skill(),
                activeCast.skillInstance(),
                caster,
                0,
                Math.max(0, heldTicks),
                activeCast.mode()
            );
        } catch (Throwable t) {
            TensuraHearthwrightMod.LOGGER.debug("[TensuraBridge] Safe onRelease cleanup for {} on {}: {}",
                activeCast.skillId(), caster.getName().getString(), t.getMessage());
        }
    }
}
