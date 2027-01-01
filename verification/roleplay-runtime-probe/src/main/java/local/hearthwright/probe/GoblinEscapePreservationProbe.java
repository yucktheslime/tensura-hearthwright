package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.modules.goblin.NativeTensuraGoblinSociety;
import dev.yucktheslime.tensurahearthwright.modules.goblin.TensuraGoblinAccess;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryDirector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Isolated native GameTest probe verifying fail-closed data preservation for
 * invalid/null/mismatched-UUID escape snapshots in NativeTensuraGoblinSociety.
 *
 * Uses exact verified signatures from Astra's m_Rp0v1t2BP6cE8ZjS contract
 * (where completeEscape returns MissingPersonData, so invalid guard returns null):
 * - NativeTensuraGoblinSociety.usableEscapeSnapshot(LivingEntity, MissingPersonData) [package-private]
 * - NativeTensuraGoblinSociety.preserveOrReleaseInvalidEscape(Mob, LivingEntity, MissingPersonData) [package-private]
 * - NativeTensuraGoblinSociety.hasCaptive(Entity)
 * - GoblinKidnappingService.snapshotVillager(LivingEntity)
 * - GoblinKidnappingService.restrainCaptive(LivingEntity, UUID, boolean)
 * - GoblinKidnappingService.isRestrainedCaptive(Entity)
 * - StorySavedData.get(ServerLevel) / .happened():Map<String,Long> [package-private]
 * - GoblinSocietySavedData.get(ServerLevel) / .getMissingPerson(String)
 *
 * Discards only test-created fixture entities in finally.
 */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class GoblinEscapePreservationProbe {
    private static final String KIDNAPPING_SERVICE_CLASS =
        "dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKidnappingService";
    private static final String SOCIETY_DATA_CLASS =
        "dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinSocietySavedData";
    private static final String STORY_SAVED_DATA_CLASS =
        "dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StorySavedData";

    @GameTest(template = "floor", timeoutTicks = 120, batch = "goblin_escape_preservation")
    public static void invalidOrMismatchedEscapePreservesRealCaptive(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        AgeableMob captive = null;
        AgeableMob otherResident = null;
        Mob leader = null;
        try {
            BlockPos base = h.absolutePos(BlockPos.ZERO).above();

            // Real native adult MCA captive + distinct second adult MCA resident for genuine wrong-UUID snapshot
            captive = spawnAdultMcaResident(h, level, base.offset(1, 0, 1));
            otherResident = spawnAdultMcaResident(h, level, base.offset(4, 0, 1));
            UUID captiveUuid = captive.getUUID();
            String captiveUuidStr = captiveUuid.toString();

            // Lightweight vanilla leader fixture (only used to hold/clear abduction state flags)
            leader = EntityType.HUSK.create(level);
            h.assertTrue(leader != null, "Could not create leader fixture");
            leader.setNoAi(true);
            leader.setPos(base.getX() + 2.5, base.getY(), base.getZ() + 1.5);
            h.assertTrue(level.addFreshEntity(leader), "Could not add leader fixture");

            Method usableMethod = findMethodByNameAndArity(NativeTensuraGoblinSociety.class, "usableEscapeSnapshot", 2);
            Method preserveMethod = findMethodByNameAndArity(NativeTensuraGoblinSociety.class, "preserveOrReleaseInvalidEscape", 3);
            Method hasCaptiveMethod = findMethodByNameAndArity(NativeTensuraGoblinSociety.class, "hasCaptive", 1);

            Class<?> kidnapCls = Class.forName(KIDNAPPING_SERVICE_CLASS);
            Method snapshotMethod = findMethodByNameAndArity(kidnapCls, "snapshotVillager", 1);
            Method restrainMethod = kidnapCls.getMethod("restrainCaptive", LivingEntity.class, UUID.class, boolean.class);
            Method isRestrainedMethod = kidnapCls.getMethod("isRestrainedCaptive", Entity.class);

            Object validSnapshot = snapshotMethod.invoke(null, captive);
            Object wrongUuidSnapshot = snapshotMethod.invoke(null, otherResident);
            h.assertTrue(validSnapshot != null, "snapshotVillager returned null for real MCA captive");
            h.assertTrue(wrongUuidSnapshot != null, "snapshotVillager returned null for second MCA resident");

            Long abductionBefore = readAbductionTimestamp(level);
            Object missingBefore = readMissingPerson(level, captiveUuidStr);

            // 1. Predicate checks: null & mismatched-UUID rejected; exact real snapshot accepted
            h.assertTrue(!(boolean) usableMethod.invoke(null, captive, null),
                "usableEscapeSnapshot accepted null snapshot");
            h.assertTrue(!(boolean) usableMethod.invoke(null, captive, wrongUuidSnapshot),
                "usableEscapeSnapshot accepted wrong-UUID snapshot");
            h.assertTrue(!(boolean) usableMethod.invoke(null, null, validSnapshot),
                "usableEscapeSnapshot accepted null captive");
            h.assertTrue((boolean) usableMethod.invoke(null, captive, validSnapshot),
                "usableEscapeSnapshot rejected valid exact snapshot");

            // 2. Null snapshot path: release captive in place, keep alive with UUID, clear flags, zero ledger mutation
            restrainMethod.invoke(null, captive, leader.getUUID(), true);
            leader.getPersistentData().putUUID(TensuraGoblinAccess.TAG_CAPTIVE, captiveUuid);
            leader.getPersistentData().putInt(TensuraGoblinAccess.TAG_ESCAPE, 200);
            h.assertTrue((boolean) hasCaptiveMethod.invoke(null, leader), "Fixture did not set real leader captive flag");
            h.assertTrue((boolean) isRestrainedMethod.invoke(null, captive),
                "Fixture failed to restrain real MCA captive before null check");

            boolean nullAllowed = (boolean) preserveMethod.invoke(null, leader, captive, null);
            h.assertTrue(!nullAllowed, "preserveOrReleaseInvalidEscape returned true for null snapshot");
            assertCaptivePreservedAndCleared(h, level, captive, captiveUuid, captiveUuidStr, leader,
                isRestrainedMethod, hasCaptiveMethod, abductionBefore, missingBefore, "null snapshot");

            // 3. Mismatched-UUID snapshot path: release captive in place, keep alive with UUID, clear flags, zero ledger mutation
            restrainMethod.invoke(null, captive, leader.getUUID(), true);
            leader.getPersistentData().putUUID(TensuraGoblinAccess.TAG_CAPTIVE, captiveUuid);
            leader.getPersistentData().putInt(TensuraGoblinAccess.TAG_ESCAPE, 200);
            h.assertTrue((boolean) hasCaptiveMethod.invoke(null, leader), "Fixture did not set real leader captive flag");
            h.assertTrue((boolean) isRestrainedMethod.invoke(null, captive),
                "Fixture failed to restrain real MCA captive before wrong-UUID check");

            boolean wrongAllowed = (boolean) preserveMethod.invoke(null, leader, captive, wrongUuidSnapshot);
            h.assertTrue(!wrongAllowed, "preserveOrReleaseInvalidEscape returned true for wrong-UUID snapshot");
            assertCaptivePreservedAndCleared(h, level, captive, captiveUuid, captiveUuidStr, leader,
                isRestrainedMethod, hasCaptiveMethod, abductionBefore, missingBefore, "wrong-UUID snapshot");

            // 4. Valid exact snapshot path: returns true and leaves captive restrained for existing success flow
            restrainMethod.invoke(null, captive, leader.getUUID(), true);
            leader.getPersistentData().putUUID(TensuraGoblinAccess.TAG_CAPTIVE, captiveUuid);
            leader.getPersistentData().putInt(TensuraGoblinAccess.TAG_ESCAPE, 200);
            h.assertTrue((boolean) hasCaptiveMethod.invoke(null, leader), "Fixture did not set real leader captive flag");
            h.assertTrue((boolean) isRestrainedMethod.invoke(null, captive),
                "Fixture failed to restrain real MCA captive before valid snapshot check");

            boolean validAllowed = (boolean) preserveMethod.invoke(null, leader, captive, validSnapshot);
            h.assertTrue(validAllowed, "preserveOrReleaseInvalidEscape returned false for valid exact snapshot");
            h.assertTrue(captive.isAlive() && !captive.isRemoved() && captiveUuid.equals(captive.getUUID()),
                "Valid snapshot check altered captive life or UUID");
            h.assertTrue((boolean) isRestrainedMethod.invoke(null, captive),
                "Valid snapshot prematurely cleared restraint before existing success flow");
            h.assertTrue((boolean) hasCaptiveMethod.invoke(null, leader), "Valid snapshot prematurely cleared leader flag");

            System.out.println("[GOBLIN_ESCAPE_PRESERVATION_PROBE] null & wrong-UUID preserved captive UUID="
                + captiveUuid + " with zero ABDUCTION/missing-person writes; valid snapshot passed through restrained");
            h.succeed();
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Failed to verify GoblinEscapePreservationProbe contract", ex);
        } finally {
            if (captive != null && !captive.isRemoved()) {
                captive.discard();
            }
            if (otherResident != null && !otherResident.isRemoved()) {
                otherResident.discard();
            }
            if (leader != null && !leader.isRemoved()) {
                leader.discard();
            }
        }
    }

    private static void assertCaptivePreservedAndCleared(
        GameTestHelper h,
        ServerLevel level,
        AgeableMob captive,
        UUID captiveUuid,
        String captiveUuidStr,
        Mob leader,
        Method isRestrainedMethod,
        Method hasCaptiveMethod,
        Long abductionBefore,
        Object missingBefore,
        String caseLabel
    ) throws ReflectiveOperationException {
        h.assertTrue(captive.isAlive() && !captive.isRemoved(),
            "Captive was killed or discarded on " + caseLabel);
        h.assertTrue(captiveUuid.equals(captive.getUUID()),
            "Captive UUID changed on " + caseLabel);
        h.assertTrue(leader.isAlive() && !leader.isRemoved(),
            "Leader was discarded by invalid guard on " + caseLabel);
        h.assertTrue(!(boolean) isRestrainedMethod.invoke(null, captive),
            "Captive restraint was not cleared on " + caseLabel);
        h.assertTrue(!(boolean) hasCaptiveMethod.invoke(null, leader),
            "Leader abduction flag was not cleared on " + caseLabel);
        Long abductionAfter = readAbductionTimestamp(level);
        h.assertTrue(Objects.equals(abductionBefore, abductionAfter),
            "ABDUCTION timestamp mutated on " + caseLabel + ": before=" + abductionBefore + ", after=" + abductionAfter);
        Object missingAfter = readMissingPerson(level, captiveUuidStr);
        h.assertTrue(Objects.equals(missingBefore, missingAfter),
            "MissingPerson record mutated on " + caseLabel + " for UUID " + captiveUuidStr);
    }

    private static AgeableMob spawnAdultMcaResident(GameTestHelper h, ServerLevel level, BlockPos pos) {
        ResourceLocation key = ResourceLocation.parse("mca:male_villager");
        h.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(key), "mca:male_villager not registered");
        AgeableMob npc = (AgeableMob) BuiltInRegistries.ENTITY_TYPE.get(key).create(level);
        h.assertTrue(npc != null, "Could not create MCA adult resident fixture");
        npc.setAge(0);
        npc.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        h.assertTrue(level.addFreshEntity(npc), "Could not add MCA adult resident fixture");
        return npc;
    }

    private static Method findMethodByNameAndArity(Class<?> type, String name, int arity) throws NoSuchMethodException {
        for (Method m : type.getDeclaredMethods()) {
            if (name.equals(m.getName()) && m.getParameterCount() == arity) {
                m.setAccessible(true);
                return m;
            }
        }
        throw new NoSuchMethodException(type.getName() + "." + name + "(arity=" + arity + ")");
    }

    @SuppressWarnings("unchecked")
    private static Long readAbductionTimestamp(ServerLevel level) throws ReflectiveOperationException {
        Class<?> cls = Class.forName(STORY_SAVED_DATA_CLASS);
        Method get = cls.getDeclaredMethod("get", ServerLevel.class);
        get.setAccessible(true);
        Object data = get.invoke(null, level);
        Method happened = cls.getDeclaredMethod("happened");
        happened.setAccessible(true);
        Map<String, Long> map = (Map<String, Long>) happened.invoke(data);
        return map.get(StoryDirector.ABDUCTION);
    }

    private static Object readMissingPerson(ServerLevel level, String villagerUuid) throws ReflectiveOperationException {
        Class<?> cls = Class.forName(SOCIETY_DATA_CLASS);
        Method get = cls.getDeclaredMethod("get", ServerLevel.class);
        get.setAccessible(true);
        Object data = get.invoke(null, level);
        Method lookup = cls.getDeclaredMethod("getMissingPerson", String.class);
        lookup.setAccessible(true);
        return lookup.invoke(data, villagerUuid);
    }
}
