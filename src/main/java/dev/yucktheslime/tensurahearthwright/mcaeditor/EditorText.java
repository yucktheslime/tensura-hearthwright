package dev.yucktheslime.tensurahearthwright.mcaeditor;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** Display names. New catalog ids get a readable name even before someone adds a lang line for them. */
public final class EditorText {
    private static final String ROOT = "gui.tensura_hearthwright.race_editor.";

    private EditorText() {
    }

    public static Component text(String key, Object... args) {
        return Component.translatable(ROOT + key, args);
    }

    public static Component race(String id) {
        return id.isEmpty() ? text("race.none") : named("race.", id);
    }

    public static Component slot(String id) {
        return named("slot.", id);
    }

    public static Component part(String slot, String id) {
        // The row already says "Ears", so "ears_fox_tall" reads "Fox Tall".
        return id.equals("none") ? text("part.none") : named("part.", id, id.startsWith(slot + "_") ? id.substring(slot.length() + 1) : id);
    }

    private static Component named(String group, String id) {
        return named(group, id, id);
    }

    private static Component named(String group, String id, String fallback) {
        return Component.translatableWithFallback(ROOT + group + id.replace(':', '.').replace('/', '.'), pretty(fallback));
    }

    /** "tensura:lesser_daemon" becomes "Lesser Daemon". */
    static String pretty(String id) {
        String path = id.substring(Math.max(id.lastIndexOf(':'), id.lastIndexOf('/')) + 1);
        StringBuilder out = new StringBuilder();
        for (String word : path.split("[_\\-. ]+")) {
            if (!word.isEmpty()) {
                out.append(out.isEmpty() ? "" : " ").append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
            }
        }
        return out.isEmpty() ? id : out.toString();
    }
}

