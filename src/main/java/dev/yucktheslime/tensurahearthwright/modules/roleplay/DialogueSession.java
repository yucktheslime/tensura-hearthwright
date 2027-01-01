package dev.yucktheslime.tensurahearthwright.modules.roleplay;

import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.roleplay.DialogueTree.*;

/** One-use question nonce; old or tampered client clicks must not advance a quest. */
public record DialogueSession(UUID npc, String tree, String node, String nonce, long expires,
                              Map<String, Choice> options) {
    public static final String PREFIX = "hw_event_";
    public static DialogueSession create(UUID npc, DialogueTree tree, Node node, Phase phase, long now) {
        Map<String,Choice> map = new LinkedHashMap<>();
        for (Choice c : node.choices()) if (c.phases().contains(phase)) map.put(c.id()+"|"+c.label(),c);
        return new DialogueSession(npc,tree.id(),node.id(),PREFIX+UUID.randomUUID(),now+1200,
                Collections.unmodifiableMap(map));
    }
    public Optional<Choice> validate(UUID npc, String question, String answer, long now) {
        if (now > expires || !this.npc.equals(npc) || !nonce.equals(question)) return Optional.empty();
        return Optional.ofNullable(options.get(answer));
    }
    public static String displayLabel(String question, String answer) {
        int split=answer.indexOf('|');
        return question.startsWith(PREFIX) && split>=0 ? answer.substring(split+1) : answer;
    }
}
