# Stories: camps, leaders and endings

Four of Gemini's events are playable from start to finish: #1 `goblin_names`, #13 `gilded_scale`, #19 `border_ransom`, #35 `midnight_wake`.
Written and checked without Minecraft (see "Checking"). **Not compiled against NeoForge and not seen in the game yet.**

## What the player sees

1. A villager who knows of trouble runs up to a player in the village and calls out. A click on the line, or on the villager, opens the quest window of MCA: Quests with only this story in it.
2. After accepting, a camp stands outside the village: a tall column of smoke, the leader with a name of his own, his people, a prisoner in a cage. The quest tracker points there.
3. The leader calls out. Right-click opens a window with his words and up to six answers. The leader can be paid, bluffed, challenged or attacked; whoever draws first ends the talk.
4. The village has already heard how it ended. The villager's last words, the pay, titles and the standing depend on it.

A goblin chief can also be won the Tensura way: give him a true name with Tensura's own naming (its own rules: far stronger than him, or he is down to a quarter of his health; it costs magicules). That ends the story at any step, with an ending of its own, and the pack is yours.

Everybody in the camp stands still and cannot be hurt while there is talk. A right-click on them is only a word: it does not also draw the bow or cast the spell in your hand. In a fight it does again. Friends can help in a fight, not in a duel. If the hero dies or runs, the camp sits down again and heals.

## Who does what

| | |
|---|---|
| MCA: Quests | the quest, its steps, goals, turns, time limit, pay, titles, village standing. The only truth about where a quest is |
| `modules/roleplay/story` | when a story begins, the camp, the talk, the fight, the prisoner, spoils on the spot, anger of the villager, truce with the goblins |
| `StoryQuestTypes` | teaches MCA: Quests three words: the goal `story_goal`, the conditions `story_is` and `story_talk` |
| `StoryVoice` | keeps the written lines; without it MCA: Conversations replaces every quest line with a stock phrase |
| `TensuraSocialCallbackBridge` | tells the story when the hero has named the chief. Refuses names, charms and orbs of domination for everybody else in a camp, before Tensura takes its price; they would be gone with the camp |
| `StoryDirector` | asks MCA: Quests once a second where each quest is and stages the difference, so a restart or a missed event loses nothing |

Ties to the rest of the mod: a goblin raid, an abduction or a death makes the fitting stories likelier. The prisoner of `border_ransom` is the villager the goblins really took, if somebody is missing; if nobody frees her, her poster works again. A truce keeps scheduled goblin raids away for some days. A chartered or named goblin pack stays as allies, and that village then hears nothing of the same story for 100 days, so packs don't pile up.

Without MCA: Quests, or with a version whose calls differ, the stories stay off and say so once in the log.

## Writing a story (Gemini)

One file: `tools/stories/stories/<id>.json`. Copy the one closest to your idea. Then

    python3 -I tools/stories/build.py          # makes all game files and the English texts from it
    tools/stories/test.sh 3 /tmp/read.txt      # checks everything, plays every way through, writes the shortest play-through of each ending to read

Never edit the made files (`mcaquests/...`, `hearthwright_stories/...`, texts starting with `story.tensura_hearthwright.`) by hand.

- **Names in a line:** `{player_name} {leader_name} {settlement_name} {captive_name} {price} {direction} {giver_name}`. Not in answers, goals, title and notice: the game shows those as they are.
- **`when`**: `time` day, night or any; `weight` against the other stories; `rest_days` before it comes back to the same village; `likelier_after` with `goblin_raid`, `abduction`, `death`; `new_moon`.
- **`party`**: a `leader` with at least eight names, and `others`. For a goblin or hobgoblin chief, `named` is the ending when the hero gives him a true name; the turn to it is added to every step by itself. `{leader_name}` is the new name from then on. Kinds: `goblin`, `hobgoblin`, `trickster` (illusioner), `outlaw` (pillager), `herald` (wither skeleton), `mourner` (skeleton or zombie). A new kind is one line in `StoryStage.person`.
- **`giver`** `hook, offer, accept, decline, failed`; **`leader`** `hostile, busy, poor` and, with a captive, `threat`.
- **`steps`**: `leader` his words, `choices` up to six (label up to 42 letters, a `hint`), `giver` what the villager says if you come back now (left out: the line before), `goal`, `party` `fight` or `duel`, and `then`: turns on `found`, `hostile`, `leader_down`, `captive_dead`, `dawn`, the first that is true. Every step with talk needs `hostile`. Steps never lead back.
- **A choice** can have a `price` (item and count; without it the leader says `poor`) or `needs`: `stronger` or `stronger_or_known` (a bluff that fails starts the fight).
- **`endings`**, at least three: `outcome` success, negotiated, partial_success or failure; `leader` last words, `giver` greeting, `close` last words of the villager; `standing` of the village, `hearts` (only gains), `giver_hearts` and `village_hearts` (also losses), `xp`, `money` easy to hard, `one_of` a gift from the villager, `spoils` from the leader on the spot, `audiences`, `title`, `truce_days`, `captive` free or lost, `party` ally (goblins only) or leave.
- Audiences that exist: `local_community, artisan_guild, royal_authority, criminal_underworld, foreign_kingdom, religious_institution`. The add-on's own docs name others; those would make it refuse the whole quest.
- Items of other mods only in `one_of` and `spoils`, with a Minecraft item beside them in `one_of`.

`check.py` tells you when one of these rules is broken. A hostile enemy never gets a menu: the talk is with a leader who has not drawn yet.

## Checking

    GSON=/path/to/gson.jar tools/stories/test.sh                       # Java 21 and Python 3, no Minecraft
    python3 -I tools/stories/check_calls.py <mcaquests 2.0.6 jar> <MCA jar>   # every call by name, against the real jars
    python3 verification/roleplay/validate_native_schemas.py <mcaquests 2.0.6 jar>

To click through the stories in a browser, with little pixel scenes: `python3 -I tools/stories/page/make.py stories.html`.

`tools/stories/sim` is a pretend world: stand-ins with the real names, in which the real story code plays the real quest files. The rules of MCA: Quests in it are written after its 2.0.6 source.

## First look in the game (Astra)

Disposable world with the pinned pack, an operator next to an adult resident of a generated MCA village:

1. `/hearthwright_story start goblin_names`, then `status`. Within ten seconds the villager comes and calls. Does the click open the quest window, with Gemini's line and not a stock phrase?
2. Accept. Smoke in the direction the villager named? Quest tracker marker?
3. Right-click the chief with a bow in the hand, close the window: no arrow may fly. Then talk through "charter" to the end. Do the goblins stay calm, does the window fit at GUI scale 3 and 4, are there pay and title at the end?
4. Start `border_ransom`, attack, let the raiders reach the cage once; then again and win. Is she home when you report back?
5. `midnight_wake` at night, leave and rejoin the world in the middle of the talk and in the middle of the fight.
6. Name the chief with Tensura's naming key, once during the talk (creative counts as strong enough and pays nothing), once in survival in the fight at a quarter of his health. Magicules gone, everybody stops, the ending comes within two seconds, the pack stays? Try the same on one of his people: refused, nothing paid.
7. A second player tries to talk, to shoot the leader, to name him and to help in the duel.

What only the game can tell: whether Tensura's goblins stand still without AI and fight as soon as they get it back; whether another mod's guards or damage get past the rules; how hard the fights are (`health` in the script); how the camp looks on slopes.

Settings: `[stories]` in `tensura_hearthwright-server.toml` (enabled, chancePerMinute, villageRestDays, maxAtOnce).
