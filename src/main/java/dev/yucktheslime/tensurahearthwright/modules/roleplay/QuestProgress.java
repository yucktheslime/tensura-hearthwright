package dev.yucktheslime.tensurahearthwright.modules.roleplay;

import static dev.yucktheslime.tensurahearthwright.modules.roleplay.DialogueTree.*;

/** Pure server-authoritative state machine; persisted per player and real quest-giver UUID. */
public record QuestProgress(Phase phase, int kills, String terminalNode) {
    public QuestProgress {
        if (phase == null || kills < 0 || kills > 1000) throw new IllegalArgumentException("invalid progress");
        if (terminalNode != null) DialogueTree.identifier(terminalNode);
    }
    public static QuestProgress offered() { return new QuestProgress(Phase.OFFERED,0,null); }
    public QuestProgress kill(DialogueTree tree, String entity) {
        if (phase != Phase.ACTIVE || !tree.objective().entity().equals(entity)) return this;
        int count = Math.min(tree.objective().count(), kills+1);
        return new QuestProgress(count >= tree.objective().count() ? Phase.READY : Phase.ACTIVE,count,null);
    }
    public QuestProgress choose(DialogueTree tree, Choice choice) {
        if(!choice.phases().contains(phase)) throw new IllegalArgumentException("invalid phase");
        return switch(choice.action()) {
            case NONE, LEAVE -> this;
            case ACCEPT -> new QuestProgress(Phase.ACTIVE,0,null);
            case DECLINE -> new QuestProgress(Phase.DECLINED,kills,choice.next());
            case COMPLETE -> {
                if (kills < tree.objective().count()) throw new IllegalArgumentException("objective incomplete");
                yield new QuestProgress(Phase.COMPLETED,kills,choice.next());
            }
            case FAIL -> new QuestProgress(Phase.FAILED,kills,choice.next());
        };
    }
}
