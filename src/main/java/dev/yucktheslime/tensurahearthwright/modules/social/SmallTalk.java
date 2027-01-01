package dev.yucktheslime.tensurahearthwright.modules.social;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.Answer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.LivingEntity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Chat, joke, push and flirt, like with MCA's villagers, for everybody who talks in our own window. It is only talk: one of several lines, never the same twice in a row. */
public final class SmallTalk {
    /** What can be said, and how many replies everybody has to it. */
    public static final Map<String, Integer> LINES = new LinkedHashMap<>();
    static { LINES.put("chat", 5); LINES.put("joke", 3); LINES.put("push", 2); LINES.put("flirt", 2); }
    public static final List<String> VOICES = List.of("reinhard", "leon", "milim", "luminous", "storm", "frost", "scorch", "wind", "sky", "earth", "water", "chaos", "elemental");
    /** They look like children, so nobody flirts with them. */
    public static final Set<String> NEVER_FLIRT = Set.of("milim", "luminous");
    private static final String LAST = "hearthwright_small_talk";

    private SmallTalk() {}

    public static boolean mayFlirt(String voice, LivingEntity e) { return !NEVER_FLIRT.contains(voice) && !e.isBaby(); }

    public static void add(List<Answer> answers, String voice, LivingEntity e) {
        for (String act : LINES.keySet()) if (!act.equals("flirt") || mayFlirt(voice, e)) answers.add(new Answer(act, text("answer." + act), text("answer." + act + ".hint")));
    }

    /** What they reply, or null when this was no small talk or they would not answer it. */
    public static MutableComponent reply(String voice, LivingEntity e, String act, String player) {
        Integer many = LINES.get(act);
        if (many == null || act.equals("flirt") && !mayFlirt(voice, e)) return null;
        String last = e.getPersistentData().getString(LAST);
        int n = 1 + e.getRandom().nextInt(many);
        if (last.equals(act + n)) n = n % many + 1;
        e.getPersistentData().putString(LAST, act + n);
        return text(voice + "." + act + "." + n, player);
    }

    private static MutableComponent text(String key, Object... args) { return Component.translatable("talk." + TensuraHearthwrightMod.MOD_ID + ".small." + key, args); }
}
