package dev.yucktheslime.tensurahearthwright.client.reputation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.reputation.ReputationReactionType;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Client-only keyframe loader & linear interpolator for the 7 canonical v0.5.0
 * Reputation Reaction animation clips (6 canonical humanoid bones).
 */
public final class ReputationAnimationLibrary {
    public static final String CANONICAL_RESOURCE_PATH =
        "/assets/tensura_hearthwright/animations/reputation/reputation_reactions.animation.json";

    public record Vec3f(float x, float y, float z) {
        public static final Vec3f ZERO = new Vec3f(0f, 0f, 0f);
    }

    public record BonePose(Vec3f rotationDeg, Vec3f positionPx) {
        public static final BonePose ZERO = new BonePose(Vec3f.ZERO, Vec3f.ZERO);
    }

    public record ClipData(
        String assetId,
        float lengthSeconds,
        boolean loop,
        Map<String, TreeMap<Float, Vec3f>> rotations,
        Map<String, TreeMap<Float, Vec3f>> positions
    ) {
        public BonePose sampleBone(String bone, float timeSec) {
            float t = loop && lengthSeconds > 0f
                ? ((timeSec % lengthSeconds) + lengthSeconds) % lengthSeconds
                : Math.max(0f, Math.min(lengthSeconds, timeSec));
            Vec3f rot = sampleTrack(rotations.get(bone), t);
            Vec3f pos = sampleTrack(positions.get(bone), t);
            return new BonePose(rot, pos);
        }
    }

    private static volatile Map<String, ClipData> clips;

    private ReputationAnimationLibrary() {}

    public static Map<String, ClipData> getClips() {
        if (clips == null) {
            synchronized (ReputationAnimationLibrary.class) {
                if (clips == null) {
                    clips = loadClips();
                }
            }
        }
        return clips;
    }

    public static ClipData getClip(ReputationReactionType.ClipId clipId) {
        if (clipId == null) return null;
        return getClips().get(clipId.assetId());
    }

    private static Map<String, ClipData> loadClips() {
        Map<String, ClipData> out = new HashMap<>();
        try (InputStream is = ReputationAnimationLibrary.class.getResourceAsStream(CANONICAL_RESOURCE_PATH)) {
            if (is == null) {
                TensuraHearthwrightMod.LOGGER.warn("[ReputationAnimationLibrary] Missing resource {}", CANONICAL_RESOURCE_PATH);
                return Collections.emptyMap();
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject anims = root.getAsJsonObject("animations");
            if (anims == null) return Collections.emptyMap();

            for (Map.Entry<String, JsonElement> entry : anims.entrySet()) {
                String assetId = entry.getKey();
                JsonObject animObj = entry.getValue().getAsJsonObject();
                float len = animObj.has("animation_length") ? animObj.get("animation_length").getAsFloat() : 1.0f;
                boolean loop = animObj.has("loop") && animObj.get("loop").isJsonPrimitive()
                    && animObj.get("loop").getAsJsonPrimitive().isBoolean()
                    && animObj.get("loop").getAsBoolean();

                Map<String, TreeMap<Float, Vec3f>> rots = new HashMap<>();
                Map<String, TreeMap<Float, Vec3f>> poss = new HashMap<>();
                JsonObject bones = animObj.getAsJsonObject("bones");
                if (bones != null) {
                    for (Map.Entry<String, JsonElement> boneEntry : bones.entrySet()) {
                        String boneName = boneEntry.getKey();
                        JsonObject tracks = boneEntry.getValue().getAsJsonObject();
                        if (tracks.has("rotation")) {
                            rots.put(boneName, parseTrack(tracks.get("rotation")));
                        }
                        if (tracks.has("position")) {
                            poss.put(boneName, parseTrack(tracks.get("position")));
                        }
                    }
                }
                out.put(assetId, new ClipData(assetId, len, loop, rots, poss));
            }
        } catch (Throwable t) {
            TensuraHearthwrightMod.LOGGER.error("[ReputationAnimationLibrary] Failed to load reputation clips: {}", t.getMessage());
        }
        return Collections.unmodifiableMap(out);
    }

    private static TreeMap<Float, Vec3f> parseTrack(JsonElement elem) {
        TreeMap<Float, Vec3f> map = new TreeMap<>();
        if (elem == null) return map;
        if (elem.isJsonArray()) {
            map.put(0.0f, parseVec3(elem.getAsJsonArray()));
        } else if (elem.isJsonObject()) {
            for (Map.Entry<String, JsonElement> kf : elem.getAsJsonObject().entrySet()) {
                try {
                    float t = Float.parseFloat(kf.getKey());
                    if (kf.getValue().isJsonArray()) {
                        map.put(t, parseVec3(kf.getValue().getAsJsonArray()));
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return map;
    }

    private static Vec3f parseVec3(JsonArray arr) {
        if (arr == null || arr.size() < 3) return Vec3f.ZERO;
        return new Vec3f(arr.get(0).getAsFloat(), arr.get(1).getAsFloat(), arr.get(2).getAsFloat());
    }

    private static Vec3f sampleTrack(TreeMap<Float, Vec3f> track, float t) {
        if (track == null || track.isEmpty()) return Vec3f.ZERO;
        Map.Entry<Float, Vec3f> floor = track.floorEntry(t);
        Map.Entry<Float, Vec3f> ceil = track.ceilingEntry(t);
        if (floor == null) return ceil.getValue();
        if (ceil == null || floor.getKey().equals(ceil.getKey())) return floor.getValue();

        float span = ceil.getKey() - floor.getKey();
        float alpha = span > 1e-6f ? (t - floor.getKey()) / span : 0f;
        Vec3f a = floor.getValue();
        Vec3f b = ceil.getValue();
        return new Vec3f(
            a.x() + (b.x() - a.x()) * alpha,
            a.y() + (b.y() - a.y()) * alpha,
            a.z() + (b.z() - a.z()) * alpha
        );
    }
}
