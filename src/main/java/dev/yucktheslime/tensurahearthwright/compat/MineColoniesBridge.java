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

    /** "colony/citizen" number, or null while MineColonies hasn't linked this body yet. */
    static String citizenKey(Entity entity) {
        if (!isColonyCitizen(entity)) return null;
        try {
            Object data = abstractCitizenCls.getMethod("getCitizenData").invoke(entity);
            if (data == null) return null;
            Object colony = Class.forName("com.minecolonies.api.colony.ICivilianData").getMethod("getColony").invoke(data);
            Object number = Class.forName("com.minecolonies.api.colony.ICivilianData").getMethod("getId").invoke(data);
            return colony == null ? null : Class.forName("com.minecolonies.api.colony.IColony").getMethod("getID").invoke(colony) + "/" + number;
        } catch (ReflectiveOperationException | LinkageError t) {
            return null;
        }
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
