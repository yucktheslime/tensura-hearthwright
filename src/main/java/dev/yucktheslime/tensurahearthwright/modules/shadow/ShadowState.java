package dev.yucktheslime.tensurahearthwright.modules.shadow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;

import java.util.ArrayList;
import java.util.List;

/**
 * What a slime player is: the color picked once, the path chosen once, and how far the quiet path has come. Saved with the player.
 * color: number of the slime color, -1 before it was picked. slime: in slime form right now. armed: blade and suit are out.
 * day and silent: the last Minecraft day on which the dark was asked, and how often it did not answer. foes: kinds of enemies that already counted.
 */
public record ShadowState(int color, Path path, int growth, boolean slime, boolean armed, boolean unsealed, long day, int silent, List<String> foes) {
    public enum Path implements StringRepresentable {
        NONE("none"), CHOOSING("choosing"), FULL("full"), SUPPRESSED("suppressed");

        public static final Codec<Path> CODEC = StringRepresentable.fromEnum(Path::values);
        private final String id;

        Path(String id) { this.id = id; }

        @Override
        public String getSerializedName() { return id; }
    }

    public static final ShadowState NEW = new ShadowState(-1, Path.NONE, 0, false, false, false, -1, 0, List.of());

    public static final Codec<ShadowState> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.optionalFieldOf("color", -1).forGetter(ShadowState::color),
        Path.CODEC.optionalFieldOf("path", Path.NONE).forGetter(ShadowState::path),
        Codec.INT.optionalFieldOf("growth", 0).forGetter(ShadowState::growth),
        Codec.BOOL.optionalFieldOf("slime", false).forGetter(ShadowState::slime),
        Codec.BOOL.optionalFieldOf("armed", false).forGetter(ShadowState::armed),
        Codec.BOOL.optionalFieldOf("unsealed", false).forGetter(ShadowState::unsealed),
        Codec.LONG.optionalFieldOf("day", -1L).forGetter(ShadowState::day),
        Codec.INT.optionalFieldOf("silent", 0).forGetter(ShadowState::silent),
        Codec.STRING.listOf().optionalFieldOf("foes", List.of()).forGetter(ShadowState::foes)
    ).apply(i, ShadowState::new));

    public ShadowState {
        growth = Math.max(0, Math.min(ShadowRules.WHOLE, growth));
        silent = Math.max(0, silent);
        foes = List.copyOf(foes);
    }

    public boolean choosing() { return path == Path.CHOOSING; }
    public boolean awake() { return path == Path.FULL || path == Path.SUPPRESSED; }
    /** The quiet path walked to its end. */
    public boolean wholeQuiet() { return path == Path.SUPPRESSED && growth >= ShadowRules.WHOLE; }

    /** Full Release has everything up to Atomic at once and never All-Range. The quiet path earns one after the other, All-Range last. */
    public boolean has(int step) { return path == Path.FULL ? step <= ShadowRules.ATOMIC : path == Path.SUPPRESSED && growth >= step; }

    public ShadowState withColor(int c) { return new ShadowState(c, path, growth, slime, armed, unsealed, day, silent, foes); }
    public ShadowState withPath(Path p) { return new ShadowState(color, p, growth, slime, armed, unsealed, day, silent, foes); }
    public ShadowState withSlime(boolean s) { return new ShadowState(color, path, growth, s, armed, unsealed, day, silent, foes); }
    public ShadowState withArmed(boolean a) { return new ShadowState(color, path, growth, slime, a, unsealed, day, silent, foes); }
    public ShadowState withUnsealed(boolean u) { return new ShadowState(color, path, growth, slime, armed, u, day, silent, foes); }
    /** The dark was asked today and stayed silent. */
    public ShadowState unanswered(long today) { return new ShadowState(color, path, growth, slime, armed, unsealed, today, silent + 1, foes); }

    public ShadowState grown(String foe) {
        List<String> all = new ArrayList<>(foes);
        if (!foe.isEmpty() && !all.contains(foe)) all.add(foe);
        return new ShadowState(color, path, growth + 1, slime, armed, unsealed, day, silent, all);
    }
}
