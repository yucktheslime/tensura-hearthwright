package dev.yucktheslime.tensurahearthwright.compat;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.Method;

/**
 * Verified reflection-safe bridge into minecolonies-1.1.1448-1.21.1.jar:
 * - com.minecolonies.api.entity.citizen.AbstractEntityCitizen#getCitizenJobHandler()
 * - com.minecolonies.core.colony.jobs.AbstractJobGuard
 */
public final class MineColoniesBridge {
    private static boolean initialized = false;
    private static boolean available = false;

    private static Class<?> abstractCitizenCls;
    private static Class<?> abstractJobGuardCls;
    private static Method getCitizenJobHandler;
    private static Method getColonyJob;

    private MineColoniesBridge() {}

    private static void ensureInit() {
        if (initialized) return;
        initialized = true;
        if (!ModCompat.isMineColoniesLoaded()) return;

        try {
            abstractCitizenCls = Class.forName("com.minecolonies.api.entity.citizen.AbstractEntityCitizen");
            abstractJobGuardCls = Class.forName("com.minecolonies.core.colony.jobs.AbstractJobGuard");
            getCitizenJobHandler = abstractCitizenCls.getMethod("getCitizenJobHandler");
            Class<?> jobHandlerCls = getCitizenJobHandler.getReturnType();
            getColonyJob = jobHandlerCls.getMethod("getColonyJob");
            available = true;
        } catch (Throwable t) {
            TensuraHearthwrightMod.LOGGER.warn("[MineColoniesBridge] Failed to bind MineColonies 1.1.1448 hooks: {}", t.getMessage());
        }
    }

    public static boolean isColonyCitizen(Entity entity) {
        ensureInit();
        return available && entity != null && abstractCitizenCls.isInstance(entity);
    }

    public static boolean isColonyGuard(Entity entity) {
        ensureInit();
        if (!isColonyCitizen(entity)) return false;
        try {
            Object jobHandler = getCitizenJobHandler.invoke(entity);
            if (jobHandler == null) return false;
            Object job = getColonyJob.invoke(jobHandler);
            return job != null && abstractJobGuardCls.isInstance(job);
        } catch (Throwable t) {
            return false;
        }
    }
}
