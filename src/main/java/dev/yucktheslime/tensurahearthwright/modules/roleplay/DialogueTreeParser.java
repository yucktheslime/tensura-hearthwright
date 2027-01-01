package dev.yucktheslime.tensurahearthwright.modules.roleplay;

import com.google.gson.*;
import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.roleplay.DialogueTree.*;

/** Strict JSON parser: reject unknown keys, duplicate IDs and unsupported actions. */
public final class DialogueTreeParser {
    private DialogueTreeParser() {}
    public static DialogueTree parse(JsonElement raw) {
        JsonObject o = raw.getAsJsonObject();
        keys(o, "schema", "id", "start", "progress", "ready", "objective", "nodes");
        if (integer(o,"schema") != 1) throw new IllegalArgumentException("unsupported schema");
        JsonObject obj = o.getAsJsonObject("objective");
        keys(obj, "kind", "entity", "count");
        if (!"kill".equals(s(obj,"kind"))) throw new IllegalArgumentException("only server-observed kill supported in v1");
        var objective = new Objective(s(obj,"entity"),integer(obj,"count"));
        Map<String,Node> nodes = new LinkedHashMap<>();
        for (JsonElement item : o.getAsJsonArray("nodes")) {
            JsonObject n = item.getAsJsonObject(); keys(n,"id","line","choices");
            List<Choice> choices = new ArrayList<>();
            for (JsonElement e : n.getAsJsonArray("choices")) {
                JsonObject c = e.getAsJsonObject(); keys(c,"id","label","next","action","phases");
                Set<Phase> phases = EnumSet.noneOf(Phase.class);
                for (JsonElement p : c.getAsJsonArray("phases")) phases.add(Phase.valueOf(p.getAsString()));
                choices.add(new Choice(s(c,"id"),s(c,"label"),c.has("next") && !c.get("next").isJsonNull() ? s(c,"next") : null,
                        Action.valueOf(s(c,"action")), phases));
                if(choices.size()>5) throw new IllegalArgumentException("too many choices");
            }
            Node node = new Node(s(n,"id"),s(n,"line"),choices);
            if (nodes.putIfAbsent(node.id(),node)!=null || nodes.size()>MAX_NODES)
                throw new IllegalArgumentException("duplicate/too many nodes");
        }
        return new DialogueTree(s(o,"id"),s(o,"start"),s(o,"progress"),s(o,"ready"),objective,nodes);
    }
    private static void keys(JsonObject o,String... names) {
        if (!Set.of(names).containsAll(o.keySet())) throw new IllegalArgumentException("unknown field");
    }
    private static String s(JsonObject o,String key) {
        JsonElement v=o.get(key);
        if(v==null || !v.isJsonPrimitive() || !v.getAsJsonPrimitive().isString())
            throw new IllegalArgumentException("expected string " + key);
        return v.getAsString();
    }
    private static int integer(JsonObject o,String key) {
        JsonElement v=o.get(key);
        if(v==null || !v.isJsonPrimitive() || !v.getAsJsonPrimitive().isNumber()
                || !v.getAsString().matches("[0-9]{1,9}")) throw new IllegalArgumentException("expected integer " + key);
        return v.getAsInt();
    }
}
