package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;

/** The stories this server knows, read again with every datapack reload. */
public final class StoryCatalog extends SimpleJsonResourceReloadListener {
    private static volatile Map<String, StoryScript> stories = Map.of();

    public StoryCatalog() { super(new Gson(), "hearthwright_stories"); }

    public static StoryScript get(String id) { return id == null ? null : stories.get(id); }
    public static Collection<StoryScript> all() { return stories.values(); }

    static StoryScript ofQuest(String quest) {
        for (StoryScript s : stories.values()) if (s.quest().equals(quest)) return s;
        return null;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, StoryScript> read = new TreeMap<>();
        files.forEach((file, json) -> {
            if (!file.getNamespace().equals(TensuraHearthwrightMod.MOD_ID)) return;
            try {
                StoryScript s = StoryScript.parse(json);
                if (!s.id().equals(file.getPath())) throw new IllegalArgumentException("the file name and the id differ");
                read.put(s.id(), s);
            } catch (RuntimeException ex) {
                TensuraHearthwrightMod.LOGGER.warn("[Stories] left out {}: {}", file, ex.getMessage());
            }
        });
        stories = Map.copyOf(read);
        TensuraHearthwrightMod.LOGGER.info("[Stories] {} stories: {}", read.size(), read.keySet());
    }
}
