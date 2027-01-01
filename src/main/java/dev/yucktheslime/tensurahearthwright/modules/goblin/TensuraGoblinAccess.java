package dev.yucktheslime.tensurahearthwright.modules.goblin;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

/**
 * v0.6.3 runtime access to Tensura: Reincarnated's native goblin ({@code tensura:goblin}).
 * Hobgoblins are the same Tensura entity with evolution state >= 1 (GoblinEntity#isHobgoblin).
 * Lookups use BuiltInRegistries / ResourceLocation and cached reflection only: zero static links to tensura.
 */
public final class TensuraGoblinAccess {
    public static final ResourceLocation TENSURA_GOBLIN_ID = ResourceLocation.fromNamespaceAndPath("tensura", "goblin");
    public static final ResourceLocation MCA_FEMALE_VILLAGER_ID = ResourceLocation.fromNamespaceAndPath("mca", "female_villager");

    public static final String[] TENSURA_GOBLIN_VILLAGE_PATHS = {
            "villages/goblin_village/acacia", "villages/goblin_village/birch", "villages/goblin_village/jungle",
            "villages/goblin_village/oak", "villages/goblin_village/palm", "villages/goblin_village/spruce"
    };

    // Hearthwright role tags stored on the native Tensura goblin's persistent data (zero entity replacement)
    public static final String TAG_ROLE = "hw_goblin_role";          // leader | hobgoblin | common
    public static final String TAG_RAID = "hw_goblin_raid_member";
    public static final String TAG_ALLIED = "hw_goblin_allied";
    public static final String TAG_OWNER = "hw_goblin_owner";
    public static final String TAG_KING = "hw_goblin_king";
    public static final String TAG_CROWNED = "hw_goblin_crowned";
    public static final String TAG_LEADER = "hw_goblin_leader_uuid";
    public static final String TAG_CAPTIVE = "hw_goblin_captive_uuid";
    public static final String TAG_ESCAPE = "hw_goblin_escape_ticks";
    public static final String TAG_SHIELD_CD = "hw_goblin_shield_cd";
    public static final String TAG_RALLY_CD = "hw_goblin_rally_cd";
    public static final String TAG_BIG = "hw_goblin_big";
    public static final String TAG_FROM_BABY = "hw_goblin_raised";

    public static final String ROLE_LEADER = "leader";
    public static final String ROLE_HOBGOBLIN = "hobgoblin";
    public static final String ROLE_COMMON = "common";

    public static final int GENDER_MALE = 0;
    public static final int GENDER_FEMALE = 1;

    private static boolean probed = false;
    private static Method mIsMale;
    private static Method mIsFemale;
    private static Method mIsHobgoblin;
    private static Method mSetGender;
    private static Method mSetEvolution;
    private static Method mIsTame;

    private TensuraGoblinAccess() {}

    public static Optional<EntityType<?>> goblinType() {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(TENSURA_GOBLIN_ID);
    }

    public static boolean isTensuraAvailable() {
        return goblinType().isPresent();
    }

    public static boolean isTensuraGoblin(Entity e) {
        if (e == null) return false;
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return TENSURA_GOBLIN_ID.equals(key);
    }

    private static synchronized void probe(Entity sample) {
        if (probed || !isTensuraGoblin(sample)) return;
        probed = true;
        Class<?> c = sample.getClass();
        mIsMale = find(c, "isMale");
        mIsFemale = find(c, "isFemale");
        mIsHobgoblin = find(c, "isHobgoblin");
        mSetGender = find(c, "setGender", int.class);
        mSetEvolution = find(c, "setCurrentEvolutionState", int.class);
        mIsTame = find(c, "isTame");
    }

    private static Method find(Class<?> c, String name, Class<?>... args) {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                Method m = k.getDeclaredMethod(name, args);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    /** Gender id from Tensura (0 = male, 1 = female, 2 = other); falls back to saved NBT "Gender". */
    public static boolean isMaleGoblin(Entity e) {
        if (!isTensuraGoblin(e)) return false;
        probe(e);
        if (mIsMale != null) {
            try {
                return Boolean.TRUE.equals(mIsMale.invoke(e));
            } catch (Throwable ignored) {
            }
        }
        CompoundTag tag = new CompoundTag();
        e.saveWithoutId(tag);
        return tag.contains("Gender") && tag.getInt("Gender") == GENDER_MALE;
    }

    public static boolean isFemaleGoblin(Entity e) {
        if (!isTensuraGoblin(e)) return false;
        probe(e);
        if (mIsFemale != null) {
            try {
                return Boolean.TRUE.equals(mIsFemale.invoke(e));
            } catch (Throwable ignored) {
            }
        }
        CompoundTag tag = new CompoundTag();
        e.saveWithoutId(tag);
        return tag.contains("Gender") && tag.getInt("Gender") == GENDER_FEMALE;
    }

    /** Strong like a hobgoblin: either Tensura's own, or one of our big goblins. */
    public static boolean isHobgoblin(Entity e) {
        return isTensuraGoblin(e) && (e.getPersistentData().getBoolean(TAG_BIG) || isNativeHobgoblin(e));
    }

    /** Has Tensura's own hobgoblin body. */
    public static boolean isNativeHobgoblin(Entity e) {
        if (!isTensuraGoblin(e)) return false;
        probe(e);
        if (mIsHobgoblin != null) {
            try {
                return Boolean.TRUE.equals(mIsHobgoblin.invoke(e));
            } catch (Throwable ignored) {
            }
        }
        CompoundTag tag = new CompoundTag();
        e.saveWithoutId(tag);
        return tag.getInt("EvoState") >= 1;
    }

    public static void setGender(Entity e, int gender) {
        if (!isTensuraGoblin(e)) return;
        probe(e);
        if (mSetGender != null) {
            try {
                mSetGender.invoke(e, gender);
            } catch (Throwable ignored) {
            }
        }
    }

    /** Raiders, camps and goblin kings need Tensura's goblin mind. They stay goblins to look at, only bigger and stronger. */
    public static void makeBig(LivingEntity e) {
        if (!isTensuraGoblin(e)) return;
        probe(e);
        if (mSetEvolution != null) {
            try {
                mSetEvolution.invoke(e, 0);
            } catch (Throwable ignored) {
            }
        }
        if (e.getPersistentData().getBoolean(TAG_BIG)) return;
        e.getPersistentData().putBoolean(TAG_BIG, true);
        grow(e, Attributes.SCALE, 0.2);
        grow(e, Attributes.MAX_HEALTH, 0.5);
        grow(e, Attributes.ATTACK_DAMAGE, 0.3);
        e.setHealth(e.getMaxHealth());
    }

    private static void grow(LivingEntity e, Holder<Attribute> what, double share) {
        var a = e.getAttribute(what);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("tensura_hearthwright", "big_goblin");
        if (a != null && a.getModifier(id) == null) a.addPermanentModifier(new AttributeModifier(id, share, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    public static boolean isTamedOrNamed(Entity e) {
        if (e == null) return false;
        if (e instanceof OwnableEntity own && own.getOwnerUUID() != null) return true;
        if (e.getPersistentData().hasUUID(TAG_OWNER)) return true;
        probe(e);
        if (mIsTame != null) {
            try {
                if (Boolean.TRUE.equals(mIsTame.invoke(e))) return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    public static OptionalDouble ep(LivingEntity e) {
        try {
            return TensuraBridge.getEp(e);
        } catch (Throwable t) {
            return OptionalDouble.empty();
        }
    }

    /** Prepare a native goblin and verify requested gender/evolution before publishing to the world. */
    public static Mob createGoblin(ServerLevel level, double x, double y, double z, int gender, boolean hobgoblin) {
        Optional<EntityType<?>> type = goblinType();
        if (type.isEmpty()) return null;
        Entity e = type.get().create(level);
        if (!(e instanceof Mob mob)) return null;
        mob.moveTo(x, y, z, level.random.nextFloat() * 360f, 0f);
        if (mob instanceof AgeableMob ageable) ageable.setAge(0);
        setGender(mob, gender);
        if (gender == GENDER_MALE && !isMaleGoblin(mob)) return null;
        if (gender == GENDER_FEMALE && !isFemaleGoblin(mob)) return null;
        if (hobgoblin) {
            makeBig(mob);
            if (!isHobgoblin(mob)) return null;
        }
        if (mob.isBaby()) return null;
        mob.setPersistenceRequired();
        return mob;
    }

    /** Spawns a verified native Tensura goblin; never adds one of an unknown/wrong gender. */
    public static Mob spawnGoblin(ServerLevel level, double x, double y, double z, int gender, boolean hobgoblin) {
        Mob mob = createGoblin(level, x, y, z, gender, hobgoblin);
        return mob != null && level.addFreshEntity(mob) ? mob : null;
    }

    public static boolean isFemaleMcaVillager(Entity e) {
        if (e == null) return false;
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        if (key == null || !"mca".equals(key.getNamespace())) return false;
        return MCA_FEMALE_VILLAGER_ID.equals(key) || McaBridge.isMcaVillagerFemale(e);
    }

    /** Fail closed if the native MCA age state cannot be confirmed without unrelated bridge hooks. */
    public static boolean isAdultFemaleMcaVillager(LivingEntity e) {
        if (!isFemaleMcaVillager(e) || e.isBaby()) return false;
        try {
            Object age = e.getClass().getMethod("getAgeState").invoke(e);
            return age instanceof Enum<?> state && "ADULT".equals(state.name());
        } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {
            return false;
        }
    }

    public static LivingEntity createFemaleMcaVillager(ServerLevel level) {
        Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(MCA_FEMALE_VILLAGER_ID);
        if (type.isEmpty()) return null;
        Entity e = type.get().create(level);
        if (!(e instanceof LivingEntity living)) return null;
        // MCA 7.7.36 overrides setAge(int) to update its tracked AgeState too.
        if (e instanceof AgeableMob ageable) ageable.setAge(0);
        return isAdultFemaleMcaVillager(living) ? living : null;
    }

    public static String role(Entity e) {
        return e == null ? "" : e.getPersistentData().getString(TAG_ROLE);
    }

    public static void setRole(Entity e, String role) {
        if (e != null) e.getPersistentData().putString(TAG_ROLE, role);
    }

    public static boolean isRaidMember(Entity e) {
        return e != null && e.getPersistentData().getBoolean(TAG_RAID);
    }

    public static boolean isAllied(Entity e) {
        return e != null && (e.getPersistentData().getBoolean(TAG_ALLIED) || isTamedOrNamed(e));
    }

    public static boolean isKing(Entity e) {
        return e != null && e.getPersistentData().getBoolean(TAG_KING);
    }

    public static boolean isCrowned(Entity e) {
        return e != null && e.getPersistentData().getBoolean(TAG_CROWNED);
    }

    public static UUID owner(Entity e) {
        if (e == null || !e.getPersistentData().hasUUID(TAG_OWNER)) return null;
        return e.getPersistentData().getUUID(TAG_OWNER);
    }
}
