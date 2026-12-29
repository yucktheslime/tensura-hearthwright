# Cross Reverie scale tiers

Every Cross Reverie page is tagged in `CrossReverieRules.category`, in `data/tensura_hearthwright/cross_reverie/scale_tiers.json`, and here. Ordinary combat stays untiered. The three buster tiers must read as different scales at a glance.

Unlock `Page.tier` (1–5) is progression. It is not this scale map.

## Untiered ordinary casts

Quick or mid combat. No buster camera, no biome terrain, no domain defeat.

Dark Bullet, Lightning Bullet, Heaven’s Fall, Dark Arc Seek, Black Hole Arrow, Gravity Well (`GRAVITY_ABYSS`), Dark Press, Naraku, Magic Mine, Super Mine, Freeze Zone, Absolute Zero, Freezia, Cross Blizzard, Matoi Izuna, Shining Lance, Darkness Lance, Flare Burst, Aero Shredder, Infinity Detonation, Flight.

Dark Bullet and Lightning Bullet are the named quick casts. Cross Blizzard is area ice, not a biome-buster: it hard-freezes a cone and does not rewrite terrain.

## 1. Boss Buster

Headliner: **Gravity Abyss** (`MULTIPLEX_MAGIC`), the fourth dark-family hold.

Also tagged: **Annihilation Sphere**.

| Language | Boss Buster |
|---|---|
| Size | Single target, cinematic. Gravity Abyss beam is a thick opaque column through one body, not a biome front |
| Screen time | Longest combat cinema. Gravity Abyss holds shots through the wound |
| Camera | Authored local cutscene for the caster only. Collision-clipped. Cancel restores control and does not change damage |
| Sound | Charge, sequential reveals, silence, beam, then wound. Impact is heavy and close |
| Buildup | Four dark charges, then mirror, arrow seal, well, arrow, pause, beam, silence, bloom |

## 2. Biome Buster

Headliner: **White Nova**.

| Language | Biome Buster |
|---|---|
| Size | Area devastation. Native radius 64. Tiny star, then a solid white mass |
| Screen time | Quiet three-second drop, pause, then a long blast and crater read |
| Camera | Wide aerial framing of the front, still collision-clipped |
| Sound | Almost silent descent. Impact is the loudest ordinary-world event |
| Buildup | Hand or staff spark, slow fall, hold, then the biome hit |
| Terrain | Magma fissures and lava only when the terrain config is on. Protected blocks stay |

## 3. World Buster

Headliner: **Apocalypse Abyss**, the rare domain-like ultimate.

| Language | World Buster |
|---|---|
| Size | Domain around the cast. Tall wide barrier, layered sigils, sequential elemental strikes |
| Screen time | Longest buildup. Markers, wall, four elements, then convergence |
| Camera | Domain-wide framing. Not a single-target insert and not a crater camera |
| Sound | Rising domain bed, four distinct elemental hits, then the white close |
| Buildup | Seals first, barrier second, elements in order, then combine |
| Terrain | No literal world destruction. Eligible enemies are defeated through native damage, not block edits |

Ultimate-versus-Ultimate counterbalance stays undecided, as in the handoff brief.

## How the tags are stored

- Code: `CrossReverieRules.UltimateCategory` and `category(Page)`.
- Data: `data/tensura_hearthwright/cross_reverie/scale_tiers.json`.
- Docs: this file and the visual audit.
- UI titles: White Nova, Annihilation Sphere, Gravity Abyss, and Apocalypse Abyss already name their scale in `CrossReverieCinematicStyle`.
