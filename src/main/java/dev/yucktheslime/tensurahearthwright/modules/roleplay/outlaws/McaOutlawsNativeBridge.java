package dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws;

import java.lang.reflect.Method;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.neoforged.fml.ModList;

/**
 * Read-only, fail-closed soft-compat bridge to verified MCA Illagers to Outlaws 0.3.1 bytecode
 * (CurseForge file 9304115, {@code mcaoutlaws-neoforge-1.21.1-0.3.1.jar}, 102,216 B,
 * SHA-256 {@code 2908b3f91e366ece1beeaaf9e3c159886b5943ff4a9ec446552766239f7402fb}).
 *
 * <p>Verified public static methods inspected:
 * <ul>
 *   <li>{@code com.tato.mcaoutlaws.OutlawRules.isSurrendered(Entity)}</li>
 *   <li>{@code com.tato.mcaoutlaws.OutlawRules.isAngry(Entity)}</li>
 *   <li>{@code com.tato.mcaoutlaws.OutlawRules.canBeDisarmed(Entity)}</li>
 *   <li>{@code com.tato.mcaoutlaws.OutlawRules.isUnarmed(AbstractIllager)}</li>
 *   <li>{@code com.tato.mcaoutlaws.OutlawRules.looksSurrendered(AbstractIllager)}</li>
 *   <li>{@code com.tato.mcaoutlaws.LastStand.isLastStand(AbstractIllager)} (required safety probe)</li>
 * </ul>
 *
 * <p><b>Hard invariant:</b> Never invokes {@code Redemption.redeem}, because native conversion
 * breaks UUID/identity preservation. Zero world mutations, zero client-only references.
 */
public final class McaOutlawsNativeBridge {

    public static final String OUTLAW_RULES_CLASS = "com.tato.mcaoutlaws.OutlawRules";
    public static final String LAST_STAND_CLASS = "com.tato.mcaoutlaws.LastStand";

    private static volatile NativeHandles cachedHandles;
    private static volatile boolean resolutionAttempted;

    private McaOutlawsNativeBridge() {
    }

    private record NativeHandles(
            Method isSurrendered,
            Method isAngry,
            Method canBeDisarmed,
            Method isUnarmed,
            Method looksSurrendered,
            Method isLastStand
    ) {
        boolean hasRequiredState() {
            return isSurrendered != null && isAngry != null && canBeDisarmed != null
                && isUnarmed != null && looksSurrendered != null && isLastStand != null;
        }
    }

    public static boolean isModLoaded() {
        try {
            return ModList.get().isLoaded(OutlawBanditGrimPolicy.MCA_OUTLAWS_MOD_ID);
        } catch (RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    /**
     * Reads native surrender/anger/disarm/last-stand state for an already-loaded entity.
     * Fails closed to {@link OutlawBanditGrimPolicy.NativeOutlawSnapshot#unavailable()} if
     * {@code mcaoutlaws} is absent or required method handles cannot be resolved.
     */
    public static OutlawBanditGrimPolicy.NativeOutlawSnapshot read(Entity entity) {
        if (!(entity instanceof AbstractIllager illager) || !isModLoaded()) {
            return OutlawBanditGrimPolicy.NativeOutlawSnapshot.unavailable();
        }
        NativeHandles handles = resolveHandles();
        if (handles == null || !handles.hasRequiredState()) {
            return OutlawBanditGrimPolicy.NativeOutlawSnapshot.unavailable();
        }
        try {
            // All six calls are required. A failed anger/last-stand read cannot look peaceful.
            return new OutlawBanditGrimPolicy.NativeOutlawSnapshot(true,
                invokeBoolean(handles.isSurrendered, entity), invokeBoolean(handles.isAngry, entity),
                invokeBoolean(handles.canBeDisarmed, entity), invokeBoolean(handles.isUnarmed, illager),
                invokeBoolean(handles.looksSurrendered, illager), invokeBoolean(handles.isLastStand, illager));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return OutlawBanditGrimPolicy.NativeOutlawSnapshot.unavailable();
        }
    }

    private static NativeHandles resolveHandles() {
        if (resolutionAttempted) {
            return cachedHandles;
        }
        synchronized (McaOutlawsNativeBridge.class) {
            if (resolutionAttempted) {
                return cachedHandles;
            }
            try {
                Class<?> rules = Class.forName(OUTLAW_RULES_CLASS, false, McaOutlawsNativeBridge.class.getClassLoader());
                Method isSurrendered = findPublicStaticBoolean(rules, "isSurrendered", Entity.class);
                Method isAngry = findPublicStaticBoolean(rules, "isAngry", Entity.class);
                Method canBeDisarmed = findPublicStaticBoolean(rules, "canBeDisarmed", Entity.class);
                Method isUnarmed = findPublicStaticBoolean(rules, "isUnarmed", AbstractIllager.class);
                Method looksSurrendered = findPublicStaticBoolean(rules, "looksSurrendered", AbstractIllager.class);
                Method isLastStand = resolveLastStand();

                if (isSurrendered == null || isAngry == null) {
                    cachedHandles = null;
                } else {
                    cachedHandles = new NativeHandles(
                            isSurrendered,
                            isAngry,
                            canBeDisarmed,
                            isUnarmed,
                            looksSurrendered,
                            isLastStand
                    );
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                cachedHandles = null;
            } finally { resolutionAttempted = true; }
            return cachedHandles;
        }
    }

    private static Method resolveLastStand() {
        try {
            Class<?> lastStand = Class.forName(LAST_STAND_CLASS, false, McaOutlawsNativeBridge.class.getClassLoader());
            return findPublicStaticBoolean(lastStand, "isLastStand", AbstractIllager.class);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static Method findPublicStaticBoolean(Class<?> owner, String name, Class<?> paramType) {
        try {
            Method m = owner.getMethod(name, paramType);
            Class<?> ret = m.getReturnType();
            if (java.lang.reflect.Modifier.isStatic(m.getModifiers()) && (ret == boolean.class || ret == Boolean.class)) {
                return m;
            }
        } catch (NoSuchMethodException ignored) {
            // Fail closed on missing method signature.
        }
        return null;
    }

    private static boolean invokeBoolean(Method method, Object arg) throws ReflectiveOperationException {
        Object result = method.invoke(null,arg);
        if (!(result instanceof Boolean value)) throw new IllegalStateException("Invalid native boolean result");
        return value;
    }
}
