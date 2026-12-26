package dev.yucktheslime.tensurahearthwright.client.story;

import net.minecraft.resources.ResourceLocation;

import java.lang.ref.WeakReference;

/**
 * Where Xaero's Minimap keeps the markers of other mods. MCA: Quests asks the container of the whole save for them, but Xaero
 * keeps them with each dimension, so none of its quests ever got a marker. This looks in the dimension the player is in.
 */
public final class QuestMarkers {
    private static WeakReference<Object> last = new WeakReference<>(null);

    private QuestMarkers() {}

    /** The store for this kind of marker, or null while Xaero has no world yet. */
    public static Object store(ResourceLocation origin) {
        try {
            Object session = Class.forName("xaero.common.XaeroMinimapSession").getMethod("getCurrentSession").invoke(null);
            Object o = session;
            for (String step : new String[] {"getWaypointsManager", "getWorldManager", "getCurrentWorld", "getContainer", "getThirdPartyWaypointManager"}) {
                if (o == null) return null;
                o = o.getClass().getMethod(step).invoke(o);
            }
            if (o == null) return null;
            Object store = o.getClass().getMethod("get", ResourceLocation.class).invoke(o, origin);
            if (origin.getPath().equals("quests")) { // a quest can end while the player is elsewhere: leave no old markers behind in the dimension just left
                Object before = last.get();
                if (before != store) {
                    if (before != null) before.getClass().getMethod("clear").invoke(before);
                    last = new WeakReference<>(store);
                }
            }
            return store;
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }
}
