# The web of quests

`web.json` says what opens and what closes each story. After a change run `python3 -I tools/stories/build.py`, then `tools/stories/test.sh`.

There are three kinds of quests:

- **World quest** (`"scope": "world"`): one for everybody. It happens once, everybody is told when it begins, is taken and ends. If it is lost, or ends in one of its `dark` endings, goblin raids are twice as likely for three days.
- **Side quest** (`"scope": "side"`): every player has their own. It comes once. Whoever fails it never sees it again; the others still can.
- **Generic quests** are the ones MCA: Quests makes by itself. They are not in here and are not changed.

| Field | Meaning |
|---|---|
| `opens` | All of these must be true. Left out: open from the start. |
| `closed_by` | Any one of these shuts the story for good. |
| `omen` | What the player reads the moment it opens. Needed with `opens`. |
| `news` | World quests: what everybody reads when it begins. |
| `dark` | World quests: endings everybody pays for. |
| `relic` | `item`, `name`, `lore`: a find that turns up in chests of any mod (12 % per chest) once everything else in `opens` is true. |

Conditions:

| Condition | True when |
|---|---|
| `{"story": "goblin_names", "ended": ["truce_sealed"]}` | that story ended this way. Without `ended`: in any way but lost. `"failed"`: it was lost. |
| `{"magicules": 8000}` | the player can hold at least so many |
| `{"race": ["tensura:hobgoblin"]}` | the player is of this race now |
| `{"deed": ["evolved"], "times": 3}` | the player did it so often (left out: once) |
| `{"world": ["demon_lord", "hero"]}` | somebody on the server did each of these, not all the same player. Also `dragon:<kind>`: that kind of True Dragon was killed or tamed |
| `{"mod": "tensura_veldanava"}` | this mod is there (only Veldanava's is known, see StarKing.java) |
| `{"any": [ ... ]}` | one of the conditions inside is true |

Deeds: `evolved`, `named` (gave a true name), `died`, `demon_lord`, `hero` (became one), `killed:<entity>`, `advancement:<id>` of any mod, `relic:<story>`.

In the game, `/hearthwright_story web` shows a player what is open, done, closed and lost. Operators can empty their own and the world's history with `/hearthwright_story forget`. A story begun with `/hearthwright_story start` ignores the web and leaves no trace in it.
