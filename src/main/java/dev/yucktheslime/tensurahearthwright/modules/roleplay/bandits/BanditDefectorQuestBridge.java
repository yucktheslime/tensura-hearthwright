package dev.yucktheslime.tensurahearthwright.modules.roleplay.bandits;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * Isolated bridge for opening a single authoritative MCA: Quests 2.0.6 circumstance for the
 * Bandits: Notoriety defector lane by reusing the repo's verified public
 * {@link QuestsLink#ready()} and {@link QuestsLink#open} API.
 *
 * <p>Zero guessed {@code NarrativeApi} packages, zero duplicate reward authority,
 * zero automatic faction changes, zero entity replacements, zero forced spawns/chunks.
 */
public final class BanditDefectorQuestBridge {

    public static final String QUEST_DEFINITIONS_CLASS =
            "dev.otectus.mcaquests.quest.situation.QuestDefinitions";
    public static final String CIRCUMSTANCE_ID = BanditDefectorPolicy.CIRCUMSTANCE_ID;
    public static final String CATEGORY = BanditDefectorPolicy.CATEGORY;

    private BanditDefectorQuestBridge() {
    }

    public static boolean isReady() {
        try {
            return QuestsLink.ready();
        } catch (RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    /**
     * Confirms the native quest definition is loaded in MCA: Quests 2.0.6 before opening.
     */
    public static boolean isDefinitionLoaded(String circumstanceId) {
        String resolvedId = (circumstanceId == null || circumstanceId.isBlank())
                ? CIRCUMSTANCE_ID
                : circumstanceId;
        try {
            Class<?> definitions = Class.forName(
                    QUEST_DEFINITIONS_CLASS,
                    false,
                    BanditDefectorQuestBridge.class.getClassLoader()
            );
            Object result = definitions.getMethod("resolve", ResourceLocation.class)
                    .invoke(null, ResourceLocation.parse(resolvedId));
            return result instanceof Optional<?> found && found.isPresent();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    /**
     * Opens one native MCA: Quests circumstance via {@link QuestsLink#open}.
     * Caller MUST reserve in {@link BanditDefectorData} immediately before calling,
     * release via {@link BanditDefectorData#rejected(UUID)} only on explicit {@code null},
     * and keep the reservation fail-closed on exception.
     */
    static UUID openViaQuestsLink(
            ServerLevel level,
            String circumstanceId,
            String category,
            int villageId,
            UUID giverUuid,
            long durationTicks,
            String dedupKey
    ) {
        return QuestsLink.open(
                level,
                circumstanceId,
                category,
                villageId,
                giverUuid,
                durationTicks,
                dedupKey
        );
    }
}
