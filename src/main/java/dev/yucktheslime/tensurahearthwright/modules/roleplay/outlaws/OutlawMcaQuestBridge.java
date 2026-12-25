package dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * Isolated bridge for opening a single authoritative MCA: Quests 2.0.6 circumstance by reusing
 * the repo's verified public {@link QuestsLink#ready()} and
 * {@link QuestsLink#open(ServerLevel, String, String, int, UUID, long, String)} API
 * (backed by {@code dev.otectus.mcaquests.api.narrative.NarrativeApi.openCircumstance}).
 *
 * <p>Zero duplicate reflection against guessed packages, zero edits to
 * {@code McaAddonRoleplayBridge}, zero second reward authority, zero entity replacement,
 * and zero forced spawns/chunks.
 */
public final class OutlawMcaQuestBridge {

    public static final String MCA_QUESTS_MOD_ID = "mcaquests";
    public static final String QUEST_DEFINITIONS_CLASS = "dev.otectus.mcaquests.quest.situation.QuestDefinitions";
    public static final String OUTLAW_PARLEY_CIRCUMSTANCE_ID = "tensura_hearthwright:outlaw_parley_report";
    public static final String OUTLAW_PARLEY_CATEGORY = "safety";

    private OutlawMcaQuestBridge() {
    }

    public record OpportunityResult(
            boolean opened,
            String reason,
            String circumstanceId,
            UUID entityUuid,
            UUID circumstanceUuid
    ) {
        public static OpportunityResult skipped(String reason, String circumstanceId, UUID entityUuid) {
            return new OpportunityResult(false, reason, circumstanceId, entityUuid, null);
        }

        public static OpportunityResult opened(String circumstanceId, UUID entityUuid, UUID circumstanceUuid) {
            return new OpportunityResult(true, "opened", circumstanceId, entityUuid, circumstanceUuid);
        }
    }

    public static boolean isReady() {
        try {
            return QuestsLink.ready();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Confirms the native quest definition exists in MCA: Quests 2.0.6 before opening a circumstance.
     */
    public static boolean isDefinitionLoaded(String circumstanceId) {
        String resolvedId = (circumstanceId == null || circumstanceId.isBlank())
                ? OUTLAW_PARLEY_CIRCUMSTANCE_ID
                : circumstanceId;
        try {
            Class<?> definitions = Class.forName(
                    QUEST_DEFINITIONS_CLASS,
                    false,
                    OutlawMcaQuestBridge.class.getClassLoader()
            );
            Object result = definitions.getMethod("resolve", ResourceLocation.class)
                    .invoke(null, ResourceLocation.parse(resolvedId));
            return result instanceof Optional<?> found && found.isPresent();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Opens one native MCA: Quests circumstance via the verified public {@link QuestsLink#open} API.
     * Caller MUST reserve in {@link OutlawParleyData} immediately before calling, call
     * {@link OutlawParleyData#rejected(UUID)} only on explicit {@code null} result, and keep the
     * reservation fail-closed on exception.
     */
    public static UUID openViaQuestsLink(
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

    /**
     * Convenience fail-closed wrapper around {@link #openViaQuestsLink} returning a structured result.
     */
    public static OpportunityResult tryOpenOutlawParleyCircumstance(
            ServerLevel level,
            int villageId,
            UUID giverUuid,
            UUID outlawUuid,
            long durationTicks,
            String circumstanceId
    ) {
        String resolvedId = (circumstanceId == null || circumstanceId.isBlank())
                ? OUTLAW_PARLEY_CIRCUMSTANCE_ID
                : circumstanceId;
        if (level == null || villageId < 0 || giverUuid == null || outlawUuid == null || durationTicks <= 0L) {
            return OpportunityResult.skipped("invalid_input", resolvedId, outlawUuid);
        }
        if (!isReady()) {
            return OpportunityResult.skipped("quests_link_not_ready", resolvedId, outlawUuid);
        }
        if (!isDefinitionLoaded(resolvedId)) {
            return OpportunityResult.skipped("definition_not_loaded", resolvedId, outlawUuid);
        }
        try {
            UUID opened = openViaQuestsLink(
                    level,
                    resolvedId,
                    OUTLAW_PARLEY_CATEGORY,
                    villageId,
                    giverUuid,
                    durationTicks,
                    "outlaw_parley/" + outlawUuid
            );
            if (opened == null) {
                return OpportunityResult.skipped("native_declined_or_duplicate", resolvedId, outlawUuid);
            }
            return OpportunityResult.opened(resolvedId, outlawUuid, opened);
        } catch (RuntimeException | LinkageError ex) {
            return OpportunityResult.skipped("quests_link_exception", resolvedId, outlawUuid);
        }
    }
}
