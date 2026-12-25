package dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws;

import java.lang.reflect.Method;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;

/**
 * Read-only, fail-closed soft-compat bridge to verified Bandits: Notoriety 1.0.0-beta.8 bytecode
 * (CurseForge file 9219835, {@code banditsnotoriety-1.0.0-beta.8.jar}, 3,597,508 B,
 * SHA-256 {@code c2dbf857611e41292ebcabefab0aa358b6cc5a74d2c1b3c2c797374a38861810},
 * {@code modId = "banditsnotoriety"}, NeoForge &gt;= 21.1.235).
 *
 * <p>Verified read-only methods inspected:
 * <ul>
 *   <li>{@code com.bandit.BanditEntity.isDefector()Z}</li>
 *   <li>{@code com.bandit.BanditEntity.isLeader()Z}</li>
 * </ul>
 *
 * <p><b>Hard invariant:</b> Never invokes {@code becomeDefector()} (native mutation forbidden),
 * never replaces hostile bandits with MCA entities, zero forced spawns/chunks, zero client leaks.
 */
public final class BanditsNotorietyNativeBridge {

    public static final String BANDIT_ENTITY_CLASS = "com.bandit.BanditEntity";

    private static volatile NativeHandles cachedHandles;
    private static volatile boolean resolutionAttempted;

    private BanditsNotorietyNativeBridge() {
    }

    private record NativeHandles(
            Class<?> banditClass,
            Method isDefector,
            Method isLeader
    ) {
        boolean hasRequiredState() {
            return banditClass != null && isDefector != null && isLeader != null;
        }
    }

    public static boolean isModLoaded() {
        try {
            return ModList.get().isLoaded(OutlawBanditGrimPolicy.BANDITS_NOTORIETY_MOD_ID);
        } catch (RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    /**
     * Reads native defector/leader state for an already-loaded bandit entity.
     * Fails closed to {@link OutlawBanditGrimPolicy.NativeBanditSnapshot#unavailable()} if
     * {@code banditsnotoriety} is absent, the class/method signature is missing, or the entity
     * is not an instance of {@code com.bandit.BanditEntity}.
     */
    public static OutlawBanditGrimPolicy.NativeBanditSnapshot read(Entity entity) {
        if (entity == null || !isModLoaded()) {
            return OutlawBanditGrimPolicy.NativeBanditSnapshot.unavailable();
        }
        NativeHandles handles = resolveHandles();
        if (handles == null || !handles.hasRequiredState() || !handles.banditClass.isInstance(entity)) {
            return OutlawBanditGrimPolicy.NativeBanditSnapshot.unavailable();
        }
        try {
            boolean defector = invokeBoolean(handles.isDefector, entity);
            boolean leader = invokeBoolean(handles.isLeader, entity);
            return new OutlawBanditGrimPolicy.NativeBanditSnapshot(true, defector, leader);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return OutlawBanditGrimPolicy.NativeBanditSnapshot.unavailable();
        }
    }

    private static NativeHandles resolveHandles() {
        if (resolutionAttempted) {
            return cachedHandles;
        }
        synchronized (BanditsNotorietyNativeBridge.class) {
            if (resolutionAttempted) {
                return cachedHandles;
            }
            try {
                Class<?> banditClass = Class.forName(BANDIT_ENTITY_CLASS, false, BanditsNotorietyNativeBridge.class.getClassLoader());
                Method isDefector = findNoArgBoolean(banditClass, "isDefector");
                Method isLeader = findNoArgBoolean(banditClass, "isLeader");
                cachedHandles = isDefector == null || isLeader == null ? null : new NativeHandles(banditClass, isDefector, isLeader);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                cachedHandles = null;
            } finally { resolutionAttempted = true; }
            return cachedHandles;
        }
    }

    private static Method findNoArgBoolean(Class<?> owner, String name) {
        try {
            Method m = owner.getMethod(name);
            Class<?> ret = m.getReturnType();
            if (!java.lang.reflect.Modifier.isStatic(m.getModifiers()) && (ret == boolean.class || ret == Boolean.class)) {
                return m;
            }
        } catch (NoSuchMethodException ignored) {
            // Fail closed on missing method signature.
        }
        return null;
    }

    private static boolean invokeBoolean(Method method, Object target) throws ReflectiveOperationException {
        Object result=method.invoke(target);
        if (!(result instanceof Boolean value)) throw new IllegalStateException("Invalid native boolean result");
        return value;
    }
}
