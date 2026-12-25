package dev.yucktheslime.tensurahearthwright.modules.reputation;

/**
 * Immutable server->client visual sync payload for a single NPC reputation reaction.
 */
public record ReputationReactionData(
    int entityId,
    String reactionId,
    int subjectEntityId,
    int holdTicks,
    long startGameTime,
    String dialogueLine
) {
    public ReputationReactionData {
        reactionId = reactionId == null ? "" : reactionId;
        holdTicks = Math.max(0, holdTicks);
        dialogueLine = dialogueLine == null ? "" : dialogueLine;
    }
}
