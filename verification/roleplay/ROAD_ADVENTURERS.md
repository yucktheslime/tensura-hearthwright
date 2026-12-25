# Road adventurers (native MCA, optional AtariKafa Roads)

This reuses MCA's real, already-registered **Adventurer** job (`mca:adventurer`).
It is not a duplicate registry entry or replacement entity. Genuine unemployed adults
without native job-site memory or prior villager XP can take that native job; an existing
working profession is never overwritten. Existing native Adventurers are recognized
even without a Hearthwright role tag. The actual MCA family-tree/editor job is
Adventurer and retains the native icon; a persisted Hearthwright expedition/road role
continues to track its travel. Native right-click also shows a brief route callout
without canceling the normal interaction. The original villager's UUID, name, family,
home, clothes and MCA interactions remain; an employed, home-free traveler can retain
a separate road role without changing their existing profession.

## What actually happens

* Every two seconds, a bounded server-side pass observes only existing MCA adults
  near up to four real players in the overworld. Natural assignments are rare (one
  in four eligible attempts for newcomers); no NPCs are spawned, copied or teleported.
* Home-free adults can travel one-way. Unemployed, unattached residents
  (`minecraft:none` or `minecraft:nitwit`) can take rare **round trips** from their
  exact MCA home village, returning along the very same road. Their native home is
  never changed. If MCA changes the home itself, the itinerary is dropped.
* Actual MCA family, home, job, move-state, panic, trading and conversation gates
  keep children, partners, parents, employed residents, followers and active chores
  out of new trips. Active raids at the resident's home or at the NPC also block travel.
* Both normal town endpoints must resolve to distinct actual villages in MCA's native
  village manager. A dungeon branch is only eligible when the road API explicitly
  marks a dungeon endpoint, the other end is a real MCA town, and the dungeon
  approach has a loaded, walkable endpoint. One in eight relevant road opportunities
  may target the dungeon approach. This does NOT generate a dungeon, assert it has
  a boss/loot, or spawn an NPC inside it. NPCs arrive by walking, not timer.
* Road movement uses native MCA `moveTowards(BlockPos,float,int)`; in the exact MCA
  7.7.36-beta.3 jar, this sets the native brain's WALK_TARGET and looks toward it.
  The route profile is read-only; its waypoint is within eight horizontal blocks
  for a forward step. Before a movement command, the entire local navigation
  envelope and physical collision/fluid checks must be loaded. No chunk tickets,
  structure locate or forced loading. Unobserved/blocked paths wait or expire.
* A new departure is limited to one per 30 seconds world-wide; at most four
  travelers are processed in a pulse. Resident departures have a two-game-day
  per-town in-memory cooldown (maximum 128 entries); entity route and cooldown
  are persisted in native entity NBT, and each leg is capped at three game days.
* Existing native guards and the actual MCA Adventurer job keep their native combat AI.
  A non-guard overlay-only road traveler can
  defend against an actual hostile monster that dealt positive damage, using
  a bounded vanilla melee goal and the existing MCA target bridge. It never
  targets a player or neutral creature as a consequence of this feature.
  Continued native combat or death is possible, not guaranteed.
* The expedition integration can mark an actor busy without clobbering MCA
  state. Methods: `RoadAdventurers.isAdventurer(Entity)`,
  `tryAssignAdventurer(Entity)`, `expeditionEligible(Entity)`,
  `setExpeditionBusy(Entity,boolean)`, `currentDestination(Entity)`,
  `isOnDungeonRoute(Entity)`, `recentDungeonApproach(Entity)`,
  `roadIntegrationAvailable()`. The busy marker expires after three game days
  if an external session crashes. On an actual arrival at a dungeon approach,
  a local and bounded evidence marker is available for additional quest wiring.

## Verified native MCA Adventurer job

MCA Reborn 7.7.36-beta.3 file 8658484, SHA-256 `de4763d34a41cb84ffa392b87cdb23191beddda2323b56552a1a2fcd7c436fc3`.
Actual artifact exposes `net.conczin.mca.registry.ProfessionsMCA.ADVENTURER`,
registered under `mca:adventurer`, included in native CAN_NOT_TRADE, IS_IMPORTANT,
and NEEDS_NO_HOME sets. Its native family occupation resolver uses the profession ID,
English translation `entity.minecraft.villager.mca.adventurer` = Adventurer, and
native `ProfessionIcons` maps `mca.adventurer` to a map item. No added modded job enum,
texture, string, or registry entry. Native `VillagerEntityMCA.setProfession` updates
VillagerData and family-tree occupation, refreshes native brain by copying current
memory, and may select new clothes; the adapter preserves exact existing clothes via
verified `getClothes`/`setClothes(String)`. Existing home village and bed memory are
checked after assignment. Exact Residency.tick bypasses new home-seeking for the native
no-home Adventurer but does not leave an existing village; native village update keeps
existing HOME memory. No Hearthwright home clearing. Native Adventurer idle/self-defense
packages already exist (native interact/random stroll/set walk target/enter building,
native melee self-defense), so the fallback hostile-damage goal does not duplicate them.

## Verified dependency binding

AtariKafa Roads 1.0.1, official CurseForge file 9712095:
https://www.curseforge.com/minecraft/mc-mods/atarikafa-roads/files/9712095
Filename `atarikafa-roads-1.0.1-mc1.21.1-neoforge.jar`, 879833 bytes,
SHA-1 `189bf02ec107e5c547237c5cdbe2dfe9ba8a6625`,
SHA-256 `7cd63cd9ea2165dcf5ec79b015894116fdc494d6ffa06be8b4834c2fbe3be4e4`.
The actual jar metadata requires Minecraft 1.21.1, NeoForge >=21.1.265, AtariKafa
Core >=1.0.1. No third-party binaries copied or redistributed.

Exact public signatures in the artifact:
`RoadNetwork.active()`, `nearest(ServerLevel,int x,int z,int radius)`;
`RoadSpot.route(), index()`; `RoadRoute.xs(), ys(), zs(), from(), to()`;
`RoadRoute.End.x(), z(), dungeon()`. Examined the implementation bytecode:
`nearest` calls `Roads.near` for the relevant 128-block region; a missing
`REGIONS` entry can invoke planning. The optional adapter therefore checks
the exact version's private **read-only cache** and server identity before calling
public `nearest`, never calls `ready` or `nearestAround` which can plan missing
regions, and never mutates those arrays or cache. Binding failures, new versions,
disabled roads, missing mods and cold caches fail closed. Do not generalize this
version-specific guard without rechecking the actual updated jar.

## Test entry points

Use `/hearthwright_adventurer status <existing MCA npc>` to inspect state,
or `/hearthwright_adventurer assign <existing MCA npc>` (operator only, same
eligibility gates; no spawn). Natural road departures only occur when recognized
town/road evidence is present. Use a backup world with two already explored and
recognized MCA villages connected by the AtariKafa-generated road; observe from
6-40 blocks away. A raid/family/duty or player interaction interrupts a trip.
An unloaded road segment is not fast-forwarded. A resident returns along the
same road, preserving native village ID. No dungeon interior exploration or
native full 246-modpack client testing is claimed.

Pure Java route policy checks: 34/34 passed with the Java 21 source launcher
(the exact policy and fixture bodies combined for execution on a read-only
test agent). Four exact production Java sources parsed without syntax errors.
Full NeoForge compile and actual in-world road/adventurer navigation still
require the integration candidate's native runtime tests. Missing-road-mod
behavior is explicitly dormant; role assignment/actual expeditions may still
be checked separately.
