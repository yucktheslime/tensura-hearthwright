package dev.yucktheslime.tensurahearthwright.modules.reputation;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * v0.5.0 Standalone Generic Offline Reaction Dialogue Bank.
 * Works 100% without AI mods (no PlayerEngine, OpenRouter, or Ollama required).
 */
public final class ReputationReactionDialogue {
    private static final Map<ReputationReactionType, List<String>> LINES = new EnumMap<>(ReputationReactionType.class);

    static {
        LINES.put(ReputationReactionType.KNEEL, List.of(
            "My sovereign... our hearth stands at your command.",
            "The air itself bends before your presence. We kneel in reverence.",
            "Forgive our humble village, Great One—your banner brings us peace.",
            "A Demon Lord's majesty... none here dare stand unbowed.",
            "By the pact of the dragons and the hearth, we offer our fealty."
        ));
        LINES.put(ReputationReactionType.BOW_DEEP, List.of(
            "Blessings upon you, champion. The townsfolk still speak of your deeds.",
            "It is an honor to stand in your shadow. Please accept our deepest bow.",
            "Our children sleep safely because of your strength. Thank you.",
            "A true hero walks our streets today—may fortune guard your steps.",
            "Every lantern in this village burns brighter when you pass through."
        ));
        LINES.put(ReputationReactionType.SALUTE_GUARD, List.of(
            "At attention! The walls hold steady under your watch, commander.",
            "Captain on deck—the garrison salutes you!",
            "Our blades and shields stand ready whenever you call.",
            "Good to see you on patrol. The perimeter is clear.",
            "Stand tall, everyone—an honored ally approaches!"
        ));
        LINES.put(ReputationReactionType.COWER_FEAR, List.of(
            "P-please... spare us! We want no trouble!",
            "Stay back! Everyone, get inside—lock the doors!",
            "That aura... my knees won't stop shaking...",
            "Mercy! We are only simple villagers!",
            "Don't look them in the eye... just stay quiet and pray..."
        ));
        LINES.put(ReputationReactionType.WEAPON_PRESENT_LEGEND, List.of(
            "By the stars—is that really %WEAPON%? The songs were true!",
            "Look at the edge on %WEAPON%... you can feel its history from here.",
            "I never thought I'd see a living legend like %WEAPON% with my own eyes.",
            "Forged in battle and remembered in tale—%WEAPON% shines like a beacon.",
            "Even the blacksmiths whisper about %WEAPON%. An unforgettable sight."
        ));
    }

    private ReputationReactionDialogue() {}

    public static List<String> getLinesFor(ReputationReactionType type) {
        if (type == null) return List.of();
        return LINES.getOrDefault(type, List.of());
    }

    /**
     * Deterministically selects a tasteful offline reaction line, substituting optional weapon/player context.
     */
    public static String pickLine(ReputationReactionType type, UUID npcId, long gameTime, String weaponTitle) {
        List<String> pool = getLinesFor(type);
        if (pool.isEmpty()) return "";
        long seed = (npcId != null ? npcId.getLeastSignificantBits() : 0L) ^ (gameTime / 200L);
        int idx = Math.floorMod((int) (seed ^ (seed >>> 32)), pool.size());
        String template = pool.get(idx);
        String resolvedWeapon = (weaponTitle != null && !weaponTitle.isBlank()) ? weaponTitle : "that legendary blade";
        return template.replace("%WEAPON%", resolvedWeapon);
    }

    public static String formatNpcSpeech(String npcName, String line) {
        if (line == null || line.isBlank()) return "";
        String speaker = (npcName != null && !npcName.isBlank()) ? npcName : "Villager";
        return "<" + speaker + "> " + line;
    }
}
