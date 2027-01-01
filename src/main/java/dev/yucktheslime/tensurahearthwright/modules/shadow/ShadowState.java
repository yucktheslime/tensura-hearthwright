package dev.yucktheslime.tensurahearthwright.modules.shadow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;

import java.util.ArrayList;
import java.util.List;

/**
 * What a slime player is: the color picked once, the path chosen once, and how far the slow path has come. Saved with the player.
 * color: number of the slime color, -1 before it was picked. slime: in slime form right now. armed: blade and suit are out. wings: they are open.
 * day and silent: the last Minecraft day on which the dark was asked, and how often it did not answer. foes: kinds of enemies that already counted.
 */
public record ShadowState(int color, Path path, int growth, boolean slime, boolean armed, boolean wings, long day, int silent, List<String> foes, BodyKnowledge bodyKnowledge) {
    public enum Path implements StringRepresentable {
        NONE("none"), CHOOSING("choosing"), FULL("full"), SLOW("slow");

        public static final Codec<Path> CODEC = StringRepresentable.fromEnum(Path::values);
        private final String id;

        Path(String id) { this.id = id; }

        @Override
        public String getSerializedName() { return id; }
    }

    public enum BodyKnowledge implements StringRepresentable {
        LEGACY("legacy"), LOCKED("locked"), ACQUIRED("acquired");
        public static final Codec<BodyKnowledge> CODEC=StringRepresentable.fromEnum(BodyKnowledge::values);
        private final String id;
        BodyKnowledge(String id){this.id=id;}
        @Override public String getSerializedName(){return id;}
    }
    /** Compatibility constructor for the old v28 state, previews and existing callers. */
    public ShadowState(int color,Path path,int growth,boolean slime,boolean armed,boolean wings,long day,int silent,List<String> foes){
        this(color,path,growth,slime,armed,wings,day,silent,foes,BodyKnowledge.LEGACY);
    }
    public static final ShadowState NEW = new ShadowState(-1, Path.NONE, 0, false, false, false, -1, 0, List.of(),BodyKnowledge.LOCKED);

    public static final Codec<ShadowState> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.optionalFieldOf("color", -1).forGetter(ShadowState::color),
        Path.CODEC.optionalFieldOf("path", Path.NONE).forGetter(ShadowState::path),
        Codec.INT.optionalFieldOf("growth", 0).forGetter(ShadowState::growth),
        Codec.BOOL.optionalFieldOf("slime", false).forGetter(ShadowState::slime),
        Codec.BOOL.optionalFieldOf("armed", false).forGetter(ShadowState::armed),
        Codec.BOOL.optionalFieldOf("wings", false).forGetter(ShadowState::wings),
        Codec.LONG.optionalFieldOf("day", -1L).forGetter(ShadowState::day),
        Codec.INT.optionalFieldOf("silent", 0).forGetter(ShadowState::silent),
        Codec.STRING.listOf().optionalFieldOf("foes", List.of()).forGetter(ShadowState::foes),
        BodyKnowledge.CODEC.optionalFieldOf("body_knowledge",BodyKnowledge.LEGACY).forGetter(ShadowState::bodyKnowledge)
    ).apply(i, ShadowState::new));

    public ShadowState {
        growth = Math.max(0, Math.min(ShadowRules.WHOLE, growth));
        silent = Math.max(0, silent);
        foes = List.copyOf(foes);
    }

    /** Old colored players already had access to morphs. No prior access is revoked. */
    public boolean knowsHumanBody(){return bodyKnowledge==BodyKnowledge.ACQUIRED || bodyKnowledge==BodyKnowledge.LEGACY&&color>=0;}
    public ShadowState withBodyKnowledge(BodyKnowledge k){return new ShadowState(color,path,growth,slime,armed,wings,day,silent,foes,k);}
    public boolean choosing() { return path == Path.CHOOSING; }
    public boolean awake() { return path == Path.FULL || path == Path.SLOW; }
    /** The slow path walked to its end. */
    public boolean whole() { return path == Path.SLOW && growth >= ShadowRules.WHOLE; }

    /** Whether this step's own reward, blade, suit or Atomic, is there. Full Release starts with all of them; All-Range is no part of it, see {@link Move#open}. */
    public boolean has(int step) { return path == Path.FULL ? step <= ShadowRules.ATOMIC : path == Path.SLOW && growth >= step; }
    public double share() { return awake() ? ShadowRules.share(path == Path.FULL, growth) : 0; }

    public ShadowState withColor(int c) { return new ShadowState(c, path, growth, slime, armed, wings, day, silent, foes, bodyKnowledge); }
    public ShadowState withPath(Path p) { return new ShadowState(color, p, growth, slime, armed, wings, day, silent, foes, bodyKnowledge); }
    public ShadowState withSlime(boolean s) { return new ShadowState(color, path, growth, s, armed, wings, day, silent, foes, bodyKnowledge); }
    public ShadowState withArmed(boolean a) { return new ShadowState(color, path, growth, slime, a, wings, day, silent, foes, bodyKnowledge); }
    public ShadowState withWings(boolean w) { return new ShadowState(color, path, growth, slime, armed, w, day, silent, foes, bodyKnowledge); }
    /** The dark was asked today and stayed silent. */
    public ShadowState unanswered(long today) { return new ShadowState(color, path, growth, slime, armed, wings, today, silent + 1, foes, bodyKnowledge); }

    public ShadowState grown(String foe) {
        List<String> all = new ArrayList<>(foes);
        if (!foe.isEmpty() && !all.contains(foe)) all.add(foe);
        return new ShadowState(color, path, growth + 1, slime, armed, wings, day, silent, all, bodyKnowledge);
    }
}
