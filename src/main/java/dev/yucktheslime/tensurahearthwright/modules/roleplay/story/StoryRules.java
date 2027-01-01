package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Party;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Time;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.When;

import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

/** The rules of the stories, without anything from Minecraft, so they can be tested alone. */
public final class StoryRules {
    public static final int DAY = 24000, NEW_MOON = 4;
    /** So long an event makes the stories about it likelier. */
    public static final long REMEMBER = 3 * DAY;
    /** So many days a village with a pack of its own hears nothing of the next one. Otherwise they would pile up. */
    public static final int NEIGHBORS = 100;
    private static final String[] WINDS = {"north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west"};

    /** OFFERED: a villager is asking for help. RUNNING: a player has taken the quest. */
    public enum Phase { OFFERED, RUNNING }
    public enum Next { WAIT, BIND, ENTER, FINISH, BREAK_OFF, EXPIRE }
    public enum Role { LEADER, CREW, CAPTIVE }
    /** START: the talk is over, and the blow lands too. */
    public enum Hit { LANDS, NOTHING, START }

    private StoryRules() {}

    public static boolean night(long dayTime) {
        long t = Math.floorMod(dayTime, (long) DAY);
        return t >= 13000 && t < 23000;
    }

    /** With enough of the day, or of the night, left to play it. */
    public static boolean mayStart(Time time, long dayTime) {
        long t = Math.floorMod(dayTime, (long) DAY);
        return switch (time) {
            case DAY -> t >= 500 && t < 9000;
            case NIGHT -> t >= 13200 && t < 18500;
            case ANY -> true;
        };
    }

    /** A story of the night is over when the sun comes up. */
    public static boolean dawn(Time time, long dayTime) { return time == Time.NIGHT && !night(dayTime); }

    /** happened: event -> game time it last happened. */
    public static double weight(When when, Map<String, Long> happened, long now, int moonPhase) {
        double w = when.weight();
        for (var e : when.likelierAfter().entrySet()) {
            Long at = happened.get(e.getKey());
            if (at != null && now - at <= REMEMBER) w *= e.getValue();
        }
        return moonPhase == NEW_MOON ? w * when.newMoon() : w;
    }

    /** roll from 0 to 1. -1 when nothing can be picked. */
    public static int pick(List<Double> weights, double roll) {
        double total = 0;
        for (double w : weights) total += Math.max(0, w);
        double left = roll * total;
        int last = -1;
        for (int i = 0; i < weights.size(); i++) {
            if (weights.get(i) <= 0) continue;
            last = i;
            left -= weights.get(i);
            if (left < 0) return i;
        }
        return last;
    }

    /** dx to the east, dz to the south, like in the game. */
    public static String direction(double dx, double dz) {
        return WINDS[(int) Math.floorMod(Math.round(Math.atan2(dx, -dz) / (Math.PI / 4)), 8L)];
    }

    /**
     * What has to happen with a story now.
     * @param holds the player has the quest (OFFERED: any player has it)
     * @param step the step MCA: Quests is at, known the one we staged last, ended whether that one is an ending
     * @param late nobody took it in time, or it should long be over
     */
    public static Next next(Phase phase, boolean holds, String step, String known, boolean ended, boolean late) {
        if (phase == Phase.OFFERED) return holds ? Next.BIND : late ? Next.EXPIRE : Next.WAIT;
        if (!holds) return ended ? Next.FINISH : Next.BREAK_OFF;
        if (step != null && !step.equals(known)) return Next.ENTER;
        return late && !ended ? Next.BREAK_OFF : Next.WAIT;
    }

    /** resting: the hero is dead or away and the camp has sat down again. threatened: the warning about the prisoner is over. */
    public static Hit hit(Party party, boolean resting, Role who, boolean byHero, boolean byCamp, boolean threatened) {
        if (who == Role.CAPTIVE) return party == Party.FIGHT && byCamp && threatened ? Hit.LANDS : Hit.NOTHING;
        Hit byHeroOnly = !byHero ? Hit.NOTHING : resting || party == Party.WAIT ? Hit.START : Hit.LANDS;
        return switch (party) {
            case WAIT -> byHeroOnly;
            case FIGHT -> resting ? byHeroOnly : byCamp ? Hit.NOTHING : Hit.LANDS;
            case DUEL -> who == Role.LEADER ? byHeroOnly : Hit.NOTHING;
            case LEAVE, ALLY -> Hit.NOTHING;
        };
    }

    /** Who takes a true name through Tensura while the story is going on: the chief, from the hero, if the story has an ending for it. */
    public static boolean takesName(Role who, boolean byHero, boolean hasEnding, boolean over) { return who == Role.LEADER && byHero && hasEnding && !over; }

    /** The days until this story may come back to the village. */
    public static int restDays(Party last, int days) { return last == Party.ALLY ? Math.max(NEIGHBORS, days) : days; }

    /** Clearly stronger, by Tensura's EP. Without it by health and armor together. */
    public static boolean stronger(OptionalDouble mine, OptionalDouble theirs, double healthAndArmor, double leaderHealth) {
        if (mine.isPresent() && theirs.isPresent()) return mine.getAsDouble() >= 1.5 * theirs.getAsDouble();
        return healthAndArmor >= Math.max(36, leaderHealth * 0.6);
    }
}
