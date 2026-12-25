import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryRules;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryRules.*;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.*;
import java.util.*;

/** When a story may start, how likely it is, and what has to happen next. */
public final class StoryRulesTest {
    static int checks;
    static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError(what); }
    static void same(Object want, Object got, String what) { check(Objects.equals(want, got), what + ": expected " + want + ", got " + got); }

    public static void main(String[] args) {
        // Time of day. A day story leaves time to ride out before dark, a night story leaves time before sunrise.
        check(StoryRules.mayStart(Time.DAY, 1000), "morning");
        check(!StoryRules.mayStart(Time.DAY, 12000), "dusk is too late for a day story");
        check(!StoryRules.mayStart(Time.DAY, 18000), "midnight is no day");
        check(StoryRules.mayStart(Time.NIGHT, 24000 * 7 + 14000), "a night story on the eighth evening");
        check(!StoryRules.mayStart(Time.NIGHT, 21500), "too close to sunrise");
        check(!StoryRules.mayStart(Time.NIGHT, 6000), "noon is no night");
        check(StoryRules.mayStart(Time.ANY, 23999), "any time");
        check(StoryRules.night(13000) && StoryRules.night(22999) && !StoryRules.night(23000) && !StoryRules.night(12999), "night is 13000 to 23000");
        check(StoryRules.dawn(Time.NIGHT, 24000 + 100) && !StoryRules.dawn(Time.NIGHT, 18000) && !StoryRules.dawn(Time.DAY, 100), "sunrise only matters at night");

        // Weights: what happened lately, and the moon.
        When plain = new When(Time.DAY, 10, 6, Map.of(), 1.0);
        When goblins = new When(Time.DAY, 10, 6, Map.of("goblin_raid", 3.0, "death", 2.0), 1.0);
        When wake = new When(Time.NIGHT, 8, 8, Map.of(), 2.5);
        long now = 1_000_000;
        same(10.0, StoryRules.weight(plain, Map.of("goblin_raid", now), now, 0), "nothing to do with goblins");
        same(30.0, StoryRules.weight(goblins, Map.of("goblin_raid", now - 1000), now, 0), "just after a raid");
        same(60.0, StoryRules.weight(goblins, Map.of("goblin_raid", now, "death", now), now, 0), "a raid and a death");
        same(10.0, StoryRules.weight(goblins, Map.of("goblin_raid", now - StoryRules.REMEMBER - 1), now, 0), "a raid long ago");
        same(20.0, StoryRules.weight(wake, Map.of(), now, StoryRules.NEW_MOON), "new moon");
        same(8.0, StoryRules.weight(wake, Map.of(), now, 0), "full moon");

        same(-1, StoryRules.pick(List.of(), 0.5), "nothing to pick");
        same(-1, StoryRules.pick(List.of(0.0, 0.0), 0.5), "nothing possible");
        same(0, StoryRules.pick(List.of(1.0, 3.0), 0.0), "first");
        same(1, StoryRules.pick(List.of(1.0, 3.0), 0.25), "second starts at a quarter");
        same(1, StoryRules.pick(List.of(1.0, 3.0), 0.999999), "last");
        same(1, StoryRules.pick(List.of(0.0, 3.0), 0.0), "never the impossible one");

        // Directions as seen on a map: north is towards smaller z.
        same("north", StoryRules.direction(0, -50), "north");
        same("east", StoryRules.direction(50, 0), "east");
        same("south", StoryRules.direction(3, 50), "south");
        same("west", StoryRules.direction(-50, 3), "west");
        same("north_east", StoryRules.direction(40, -40), "north-east");
        same("south_west", StoryRules.direction(-40, 41), "south-west");
        same("north_west", StoryRules.direction(-40, -38), "north-west");
        same("south_east", StoryRules.direction(40, 38), "south-east");

        // What to do with a story, one look a second.
        same(Next.WAIT, StoryRules.next(Phase.OFFERED, false, null, "start", false, false), "nobody has taken it yet");
        same(Next.BIND, StoryRules.next(Phase.OFFERED, true, "start", "start", false, false), "somebody took it");
        same(Next.BIND, StoryRules.next(Phase.OFFERED, true, "start", "start", false, true), "taken in the last second");
        same(Next.EXPIRE, StoryRules.next(Phase.OFFERED, false, null, "start", false, true), "nobody wanted it");
        same(Next.WAIT, StoryRules.next(Phase.RUNNING, true, "parley", "parley", false, false), "still talking");
        same(Next.ENTER, StoryRules.next(Phase.RUNNING, true, "fight", "parley", false, false), "on to the fight");
        same(Next.ENTER, StoryRules.next(Phase.RUNNING, true, "won", "fight", false, true), "the last blow counts even when time is up");
        same(Next.FINISH, StoryRules.next(Phase.RUNNING, false, null, "won", true, false), "handed in");
        same(Next.BREAK_OFF, StoryRules.next(Phase.RUNNING, false, null, "parley", false, false), "given up or failed");
        same(Next.BREAK_OFF, StoryRules.next(Phase.RUNNING, true, "parley", "parley", false, true), "far too late");
        same(Next.WAIT, StoryRules.next(Phase.RUNNING, true, "won", "won", true, true), "won, only the way back is left");

        // A blow against somebody in the camp. (stage, resting, who is hit, by the hero, by one of the camp, prisoner in danger)
        same(Hit.START, StoryRules.hit(Party.WAIT, false, Role.LEADER, true, false, false), "the hero strikes during the talk");
        same(Hit.START, StoryRules.hit(Party.WAIT, false, Role.CREW, true, false, false), "or strikes one of his people");
        same(Hit.NOTHING, StoryRules.hit(Party.WAIT, false, Role.LEADER, false, false, false), "nobody else can ruin the talk");
        same(Hit.LANDS, StoryRules.hit(Party.FIGHT, false, Role.LEADER, false, false, false), "friends may help in the fight");
        same(Hit.NOTHING, StoryRules.hit(Party.FIGHT, false, Role.CREW, false, true, false), "their own arrows don't hurt them");
        same(Hit.START, StoryRules.hit(Party.FIGHT, true, Role.CREW, true, false, false), "a blow at the resting camp wakes it");
        same(Hit.NOTHING, StoryRules.hit(Party.FIGHT, true, Role.CREW, false, false, false), "nobody else can wear them down while the hero is away");
        same(Hit.LANDS, StoryRules.hit(Party.DUEL, false, Role.LEADER, true, false, false), "a duel is a duel");
        same(Hit.NOTHING, StoryRules.hit(Party.DUEL, false, Role.LEADER, false, false, false), "nobody helps in a duel");
        same(Hit.NOTHING, StoryRules.hit(Party.DUEL, false, Role.CREW, true, false, false), "the others only watch the duel");
        same(Hit.START, StoryRules.hit(Party.DUEL, true, Role.LEADER, true, false, false), "a blow takes the duel up again");
        same(Hit.NOTHING, StoryRules.hit(Party.DUEL, true, Role.CREW, true, false, false), "but not at those who only watch");
        same(Hit.NOTHING, StoryRules.hit(Party.LEAVE, false, Role.LEADER, true, false, false), "no stabbing in the back");
        for (Party party : Party.values()) same(Hit.NOTHING, StoryRules.hit(party, false, Role.CAPTIVE, true, false, true), "the hero can't hurt the prisoner: " + party);
        same(Hit.NOTHING, StoryRules.hit(Party.FIGHT, false, Role.CAPTIVE, false, true, false), "first comes the warning");
        same(Hit.LANDS, StoryRules.hit(Party.FIGHT, false, Role.CAPTIVE, false, true, true), "then it is serious");
        same(Hit.NOTHING, StoryRules.hit(Party.DUEL, false, Role.CAPTIVE, false, true, true), "she is safe during a duel");

        // A true name for somebody in the camp. (who, by the hero, the story has an ending for it, it is over)
        check(StoryRules.takesName(Role.LEADER, true, true, false), "the hero names the chief");
        check(!StoryRules.takesName(Role.LEADER, false, true, false), "nobody else does");
        check(!StoryRules.takesName(Role.LEADER, true, false, false), "not where the story doesn't know what then");
        check(!StoryRules.takesName(Role.LEADER, true, true, true), "not on his way out, he would be gone with the name");
        check(!StoryRules.takesName(Role.CREW, true, true, false), "his people wait for him");
        check(!StoryRules.takesName(Role.CAPTIVE, true, true, false), "and nobody names a prisoner");

        // How long the village has rest from the same story.
        same(6, StoryRules.restDays(Party.LEAVE, 6), "as the story says");
        same(StoryRules.NEIGHBORS, StoryRules.restDays(Party.ALLY, 6), "with a pack living outside there is no room for the next one");
        same(400, StoryRules.restDays(Party.ALLY, 400), "never less than the story says");

        // Who is clearly stronger.
        check(StoryRules.stronger(OptionalDouble.of(3000), OptionalDouble.of(1500), 20, 70), "twice the power");
        check(!StoryRules.stronger(OptionalDouble.of(2000), OptionalDouble.of(1500), 20, 70), "a little more is not enough");
        check(StoryRules.stronger(OptionalDouble.empty(), OptionalDouble.empty(), 40, 50), "without Tensura: a lot of health and armor");
        check(!StoryRules.stronger(OptionalDouble.empty(), OptionalDouble.empty(), 20, 50), "without Tensura: a beginner");
        check(!StoryRules.stronger(OptionalDouble.of(100), OptionalDouble.empty(), 20, 50), "half an answer counts as none");
        System.out.println("Story rule checks passed: " + checks);
    }
}
