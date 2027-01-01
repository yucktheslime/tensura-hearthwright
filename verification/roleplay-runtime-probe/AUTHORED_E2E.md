# Real authored story server checks

Minecraft 1.21.1 / NeoForge 21.1.268 and the real pinned MCA Reborn, Quests, Conversations and dependency stack. Two additional GameTests in AuthoredStoryE2EProbe:

- stars_on_stolen_paper: actual MCA home and resident, production StoryDirector.start selects the open site and opens actual native circumstance, native QuestManager.acceptOpportunity, production camp and real illusioner/pillager entities, native found goal, server StoryEvents.onAnswer chooses license and paid copy branch, exact 3 emerald payment and on-site book/lapis spoils, duplicate answer rejected, original-giver native turn-in and expected 70 XP total exactly once, final campaign record and campfire cleanup.
- captains_return: same production opportunity + actual pillager leader/camp; choose authored honor duel, verify a bystander cannot strike, real hero-attributed fatal damage is converted by production event to a nonlethal yield, native authored ending and expected 115 XP total exactly once, original-giver turn-in and cleanup.

The official FakePlayer is not an actual logged-in client. Tests call exactly the native manager APIs and the same package-private production follow/stage methods the director's server loop uses, because FakePlayer is not naturally in the server player list. They do not inject a QuestDefinition, force a branch flag, modify progress records, invent a story stage, emulate a network packet, or validate graphical dialogue. Synchronous test-only chunk preparation makes ordinary land available to production random site selection, and the fixture releases its own temporary camp chunk tickets afterward. No new production forced loads or story-engine changes.

These are pending runtime execution until the CI job finishes; do not interpret the assertions as already passed. The graphical 246-mod client, live movement/fight experience and all other story endings still need a real playtest.
