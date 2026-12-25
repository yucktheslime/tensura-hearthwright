package dev.yucktheslime.tensurahearthwright.modules.social;

import com.mojang.logging.LogUtils;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Consumer;

/**
 * Reflection-only callback bridge for Tensura: Reincarnated naming, evolution, and subordination events.
 * Zero static links to Tensura or MCA classes; never touches EntityInteract or Sneak+right-click.
 */
public final class TensuraSocialCallbackBridge {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean hooksRegistered = false;

    private static final List<String> NAMING_EVENT_CLASSES = List.of(
        "com.github.manasmods.tensura.event.NamingEvent",
        "io.github.manasmods.tensura.event.NamingEvent"
    );
    private static final List<String> EVOLUTION_EVENT_CLASSES = List.of(
        "com.github.manasmods.tensura.event.EvolutionEvent",
        "io.github.manasmods.tensura.event.EvolutionEvent"
    );

    private TensuraSocialCallbackBridge() {}

    public static void registerOptionalHooks() {
        if (hooksRegistered || !ModCompat.isTensuraLoaded()) return;
        hooksRegistered = true;
        int bound = 0;
        for (String clsName : NAMING_EVENT_CLASSES) {
            if (tryBindEvent(clsName, TensuraSocialCallbackBridge::handleNamingEvent)) bound++;
        }
        for (String clsName : EVOLUTION_EVENT_CLASSES) {
            if (tryBindEvent(clsName, TensuraSocialCallbackBridge::handleEvolutionEvent)) bound++;
        }
        LOGGER.info("[Tensura Hearthwright] TensuraSocialCallbackBridge initialized ({} optional Tensura event hooks bound).", bound);
    }

    @SuppressWarnings("unchecked")
    private static boolean tryBindEvent(String className, Consumer<Event> handler) {
        try {
            Class<?> raw = Class.forName(className, false, TensuraSocialCallbackBridge.class.getClassLoader());
            if (!Event.class.isAssignableFrom(raw)) return false;
            Class<Event> eventClass = (Class<Event>) raw;
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, eventClass, handler);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void handleNamingEvent(Event event) {
        try {
            LivingEntity entity = extractLivingEntity(event, "getEntity", "getTarget", "getLivingEntity");
            if (entity == null || entity.level().isClientSide()) return;
            String name = extractString(event, "getName", "getNewName");
            if (name == null || name.isBlank()) {
                name = entity.hasCustomName() && entity.getCustomName() != null
                    ? entity.getCustomName().getString() : "";
            }
            if (!name.isBlank()) {
                HumanoidSocialGate.recordSubordination(entity, true);
                HumanoidSocialGate.recordMagicalNaming(entity, name);
            }
        } catch (Throwable ignored) {}
    }

    private static void handleEvolutionEvent(Event event) {
        try {
            LivingEntity entity = extractLivingEntity(event, "getEntity", "getLivingEntity");
            if (entity == null || entity.level().isClientSide()) return;
            boolean humanoid = HumanoidSocialGate.readEvidence(entity).humanoidForm();
            HumanoidSocialGate.recordEvolution(entity, true, humanoid);
        } catch (Throwable ignored) {}
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        Entity e = event.getEntity();
        if (!(e instanceof LivingEntity living)) return;
        if (living instanceof OwnableEntity own && own.getOwnerUUID() != null) {
            HumanoidSocialGate.recordSubordination(living, true);
        }
    }

    private static LivingEntity extractLivingEntity(Object event, String... methodNames) {
        for (String name : methodNames) {
            try {
                Method m = event.getClass().getMethod(name);
                Object v = m.invoke(event);
                if (v instanceof LivingEntity living) return living;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static String extractString(Object event, String... methodNames) {
        for (String name : methodNames) {
            try {
                Method m = event.getClass().getMethod(name);
                Object v = m.invoke(event);
                if (v != null) return v.toString();
            } catch (Throwable ignored) {}
        }
        return null;
    }
}
