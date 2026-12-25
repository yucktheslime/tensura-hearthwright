# Road adventurers (native MCA, optional AtariKafa Roads)

This is a new server-only Adventurer **role**, not a replacement MCA entity or profession.
The assigned villager retains its native UUID, name, profession, family, home and MCA
interaction system. Its native profession is not overwritten. Native right-click
also shows a brief "Adventurer" route callout without canceling the normal interaction.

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
* Existing native guards keep their own combat AI. A non-guard adventurer can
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
