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
 *   <li>{@code com.tato.mcaoutlaws.LastStand.isLastStand(AbstractIllager)} (optional probe)</li>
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
            return isSurrendered != null && isAngry != null;
        }
    }

    public static boolean isModLoaded() {
        try {
            return ModList.get().isLoaded(OutlawBanditGrimPolicy.MCA_OUTLAWS_MOD_ID);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Reads native surrender/anger/disarm/last-stand state for an already-loaded entity.
     * Fails closed to {@link OutlawBanditGrimPolicy.NativeOutlawSnapshot#unavailable()} if
     * {@code mcaoutlaws} is absent or required method handles cannot be resolved.
     */
    public static OutlawBanditGrimPolicy.NativeOutlawSnapshot read(Entity entity) {
        if (entity == null || !isModLoaded()) {
            return OutlawBanditGrimPolicy.NativeOutlawSnapshot.unavailable();
        }
        NativeHandles handles = resolveHandles();
        if (handles == null || !handles.hasRequiredState()) {
            return OutlawBanditGrimPolicy.NativeOutlawSnapshot.unavailable();
        }

        boolean surrendered = invokeBoolean(handles.isSurrendered, entity);
        boolean angry = invokeBoolean(handles.isAngry, entity);
        boolean canBeDisarmed = invokeBoolean(handles.canBeDisarmed, entity);
        boolean unarmed = false;
        boolean looksSurrendered = false;
        boolean lastStand = false;

        if (entity instanceof AbstractIllager illager) {
            unarmed = invokeBoolean(handles.isUnarmed, illager);
            looksSurrendered = invokeBoolean(handles.looksSurrendered, illager);
            lastStand = invokeBoolean(handles.isLastStand, illager);
        }

        return new OutlawBanditGrimPolicy.NativeOutlawSnapshot(
                true,
                surrendered,
                angry,
                canBeDisarmed,
                unarmed,
                looksSurrendered,
                lastStand
        );
    }

    private static NativeHandles resolveHandles() {
        if (resolutionAttempted) {
            return cachedHandles;
        }
        synchronized (McaOutlawsNativeBridge.class) {
            if (resolutionAttempted) {
                return cachedHandles;
            }
            resolutionAttempted = true;
            try {
                Class<?> rules = Class.forName(OUTLAW_RULES_CLASS, false, McaOutlawsNativeBridge.class.getClassLoader());
                Method isSurrendered = findPublicStaticBoolean(rules, "isSurrendered", Entity.class);
                Method isAngry = findPublicStaticBoolean(rules, "isAngry", Entity.class);
                Method canBeDisarmed = findPublicStaticBoolean(rules, "canBeDisarmed", Entity.class);
                Method isUnarmed = findPublicStaticBoolean(rules, "isUnarmed", AbstractIllager.class);
                Method looksSurrendered = findPublicStaticBoolean(rules, "looksSurrendered", AbstractIllager.class);
                Method isLastStand = resolveOptionalLastStand();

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
            } catch (Throwable ignored) {
                cachedHandles = null;
            }
            return cachedHandles;
        }
    }

    private static Method resolveOptionalLastStand() {
        try {
            Class<?> lastStand = Class.forName(LAST_STAND_CLASS, false, McaOutlawsNativeBridge.class.getClassLoader());
            return findPublicStaticBoolean(lastStand, "isLastStand", AbstractIllager.class);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Method findPublicStaticBoolean(Class<?> owner, String name, Class<?> paramType) {
        try {
            Method m = owner.getMethod(name, paramType);
            Class<?> ret = m.getReturnType();
            if (ret == boolean.class || ret == Boolean.class) {
                return m;
            }
        } catch (NoSuchMethodException ignored) {
            // Fail closed on missing method signature.
        }
        return null;
    }

    private static boolean invokeBoolean(Method method, Object arg) {
        if (method == null || arg == null) {
            return false;
        }
        try {
            Object result = method.invoke(null, arg);
            return Boolean.TRUE.equals(result);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
