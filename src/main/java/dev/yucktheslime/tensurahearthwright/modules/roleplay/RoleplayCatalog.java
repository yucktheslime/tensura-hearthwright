package dev.yucktheslime.tensurahearthwright.modules.roleplay;

import com.google.gson.*;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import java.util.*;

/** Server datapack reload, atomically replacing the validated immutable catalog. */
public final class RoleplayCatalog extends SimpleJsonResourceReloadListener {
    private static volatile Map<String, DialogueTree> trees = Map.of();
    public RoleplayCatalog() { super(new Gson(), "hearthwright_dialogues"); }
    public static DialogueTree get(String id) { return id == null ? null : trees.get(id); }
    public static Set<String> ids() { return trees.keySet(); }
    @Override protected void apply(Map<ResourceLocation, JsonElement> data, ResourceManager manager, ProfilerFiller profiler) {
        Map<String,DialogueTree> valid = new LinkedHashMap<>();
        Set<String> conflicts = new HashSet<>();
        data.entrySet().stream().sorted(Map.Entry.comparingByKey(Comparator.comparing(ResourceLocation::toString))).forEach(e -> {
            if (!e.getKey().getNamespace().equals("tensura_hearthwright") || valid.size() >= 256) return;
            try {
                DialogueTree t = DialogueTreeParser.parse(e.getValue());
                if (!e.getKey().getPath().equals(t.id())) throw new IllegalArgumentException("filename and tree ID differ");
                if (valid.putIfAbsent(t.id(), t) != null) conflicts.add(t.id());
            } catch (RuntimeException ex) {
                TensuraHearthwrightMod.LOGGER.warn("[Roleplay] ignored invalid dialogue {}",e.getKey(), ex);
            }
        });
        conflicts.forEach(valid::remove);
        trees = Map.copyOf(valid);
        TensuraHearthwrightMod.LOGGER.info("[Roleplay] loaded {} validated dialogue trees",trees.size());
    }
}
