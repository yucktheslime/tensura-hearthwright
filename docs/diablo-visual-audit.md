# Diablo / Cross Reverie visual audit

Baseline: V51 `938b7375f3a1899fc552b9478157529ea12e059b`. Shadow Slime is the quality bar. Tensura ice, Winter Annihilation, and Fire Sovereign / Black Sun are secondary references only; none of their assets are copied here. Winter Annihilation and Fire Sovereign are not present as separate modules in this repository. The closest in-repo secondary notes are Freezia frost solids and the legend `voidRift` “black sun” layering.

Esau’s call note stands: the Diablo skills “look ass.” They improved for a stretch, then went back. Sending anime clips did not fix the staging.

## What Shadow Slime actually does

Shadow Slime does not win by particle count.

- **Assets.** One shared glow atlas (`textures/vfx/glow.png`) with authored UV tiles for dots, lines, streaks, plasma, and shade. Suit, blade, and word textures are separate and locked.
- **Render.** `ShadowGlow` draws three mesh lists: a veil that can ignore depth, translucent slime, and additive light with depth. `GlowMesh` budgets 64 / 5000 / 24000 quads.
- **Fluid meshes.** `GlowScenes` / `GlowPieces` build world-space ribbons, plasma shells, floor circuits sampled from real ground, and held silhouettes. Shapes read from the side, not only as camera-facing sprites.
- **Casting poses.** `ShadowChargePose` is a short authored raise and sweep. The body sells the cast before the blast.
- **Sigils.** Floor writing crawls outward, then gathers. The sigil is a place in the world, not a HUD sticker.
- **Impact timing.** Speech, hush, a held pause, then the point opens. Distance delays the blast for people who are far away.
- **Target reactions.** Hits sit on the victim. Aftermath stays long enough to read.
- **Sound layers.** Charge hum, incantation bed, syllable stems, compression, blast. Volume and delay are part of the staging.
- **Particle budget.** At most 32 active cues. Quality drops with distance and the particle option. Extra vanilla particles are not the silhouette.

Diablo already borrowed the mesh primitives at V36. It did not borrow the staging discipline.

## When Diablo looked better, and what overwrote it

All of these dates are 28–29 December 2026 on this repository.

| Version | Commit | What landed | Later fate |
|---|---|---|---|
| V32 | `3462fee` | Custom spell meshes | Unused after V37 |
| V33 | `0838fd5` | Volumetric anime VFX and grand camera | Unused after V37 |
| V36 | `eee4a06` | Shadow-proven plasma primitives, fluid poses | Peak of shared mesh language |
| V37–V40 | `09f0fb2` … `3f4e1fa` | Fluid scenes, prism lance, opaque White Nova | Strongest readable grands |
| V41 | `fdd649e` | Target-bound hits; White Nova trail stripped | Descent became a pinprick with no scale cue |
| V43 | `ebecf54` | Quiet hand-cast Nova | Charge stayed a tiny dot; release volume `.28` |
| V44–V44.3 | `9d38443`, `6c05112` | Dark Press orbs and rings; Matoi Izuna column | **Locked.** These are the looks Esau kept |
| V45 | `b7c0706` | Apocalypse seals replace plasma impact | Domain reads as rings more than a layered spell |
| V46–V48 | `e289d29`, `87924b4`, `e8abc0b` | Dark-family spatial rebuild: mirror, arrow, well | Authored solids, but charge is a small hand seal and earlier plasma paths became unreachable |
| V49 | `684fcf1` | Raised Gravity Abyss seals, survivor bloom | Wound art improved; camera still absent |
| V50 | `3746617` | Local Gravity Abyss camera track | Technical restore works. Esau rejected the presentation |
| V51 | `938b737` | Native reflection fixtures only | No VFX repair |

The better stretch is V36–V40 for grands, plus V44 Dark Press and Matoi. The regression is not one bad commit. Authored layers were switched off, then later “reference corrections” replaced fluid staging with flat seals, and V50 tried to rescue Gravity Abyss with camera motion alone.

## Concrete causes

1. **Dead authored layers.** `CrossReverieSpellMeshes` and `CrossReverieAnimeVfx` still exist and have no callers. Live drawing is `DiabloFluidScenes`.
2. **Unreachable plasma for the dark family.** `draw()` returns through `darkFamilyScene` before `ordinary()`. Older vortex charge art for Dark Arc Seek, Black Hole Arrow, and Gravity Well never runs.
3. **Generic particle spam beside thin meshes.** Server traces still emit reverse-portal, soul-fire, snowflake, and spark clouds. Client ice still drops `many(110)` / `many(100)` snow dots. White Nova impact still throws plume 62 and embers 65. Shadow uses floor writing and held shapes instead.
4. **Missing cinematic language on the boss-buster.** `MULTIPLEX_MAGIC` is not `page.grand`. Grand HUD, letterbox, and FOV never run. The V50 camera is a side dolly from tick 0 to 130.
5. **Camera returns before the payoff.** Descent lasts 144 ticks. The beam hits at 100. The wound delay is 42 ticks, so crimson bloom starts at 142. V50 camera `END` is 130. `receive()` also ends the shot when the IMPACT cue arrives. The player never sees the wound in the “cutscene.”
6. **No held shots.** V50 marks keep mixing camera and focus. There is anticipation, but no composed hold, no silence beat in frame, and no full-body target shot after the beam.
7. **White Nova spends its scale on impact only.** Descent is a `.125` twinkle with no pause. That matches the quiet-drop brief, but the pause before the blast is missing, and impact still mixes a solid dome with particle weather.
8. **Ice still leans on snow sprites.** Freeze prisons and spires exist, which is the right direction, then extra snow dots make the freeze look like a particle effect.
9. **Dark Bullet does not match the approved still.** The still is a black orb with swirl rings. V51 draws a tiny sphere, a pink flash, and a short streak. Dark Press already owns the locked white-to-yellow accretion rings; Dark Bullet needs its own darker swirl, not a copy of Dark Press.
10. **Lightning Bullet is a pink streak, not a dart.** The v5 clip shows opaque white-core bolts with pink edges, fired as a cluster. V51 is a single streak with a short tail.
11. **Heaven’s Fall stones are small.** Flight radius is about half a block. The brief asks for boulder-size stones in a sustained barrage.
12. **Sound is three clips per page.** Charge, release, impact. Shadow layers hum, speech, hush, and blast. Gravity Abyss has no silence duck before the beam.
13. **Budgets clip the wrong things.** Diablo caps light at 5200 quads and solid at 2200, with no circuit floor. Dense Freezia / Nova scenes can clip while still looking busy.

## Spell-by-spell V51 read

| Spell | Current read | Failure |
|---|---|---|
| Dark Arc Seek | Flat rear mirror, ripple on native crossing | Mirror is the right idea; charge is only a hand seal; linger needs a clearer hold |
| Black Hole Arrow | Own seal, solid black arrow, red inner / purple outer | Readable in code; still small and easy to lose in first person |
| Black Hole Well (`GRAVITY_ABYSS`) | Planar tear behind the target | Needs stronger inward pull and cracked edge; not the combo well |
| Gravity Abyss combo | Mirror, arrow seal, front well, downward beam, delayed wound | Camera-only cinema, returns before bloom, no letterbox |
| Matoi Izuna | Sigil, forked lightning, vertical column | **Locked. Do not change.** |
| Dark Press | Black orbs, white-to-yellow rings | **Locked. Do not change.** |
| Naraku | Tiny core, two rings, pull, collapse | Functional; debris dots compete with the rings |
| White Nova | Tiny star, 64-tick drop, solid dome, terrain if configured | No pause; impact still particle-heavy |
| Ice family | Dart, prison, Freezia seals, blizzard wave and spires | Extra snow dots; Freeze Zone dart is two crossed lines |
| Dark Bullet | Tiny black sphere | Missing swirl rings from the still |
| Lightning Bullet | Pink streak | Not a readable dart |
| Heaven’s Fall | Small faceted stone | Not boulder-scale |
| Magic Mine / Super Mine | Ground seal, white blast; hold scatters | Mine body is a seal, not a placed charge |
| Apocalypse Abyss | Paired seals, wall, four elemental swirls | Tornadoes are ribbons; wall is thin pillars |
| Apocalypse Abyss role | Now tagged Boss Buster; World Buster is reserved with no spell | Must stay domain-like at boss scale and leave terrain alone |

## Anime references used for staging, not assets

- **v2 staff strike.** Crystal wind-up, point-blank burst, target launched. Weight comes from pose and reaction, not a projectile cloud.
- **v3 Cross Blizzard.** Staff thrust, diamond glyph, opaque cyan beam, then ice that remakes the ground. Scale is the landscape, not extra snowflakes.
- **v4 Apocalypse Abyss.** Long environmental wind-up, pillars, ground glyph, then opposing elemental vortexes. Buildup is the spell.
- **v5 Lightning Bullet.** Chantless, sitting cast, pink-white darts cutting through smoke. Quick, opaque, lethal.
- **Stills.** Clawed black staff with red crystal; red hexagon barrier; Dark Bullet black orbs with swirl rings.

## Dropped sigil textures

The per-page PNG seals still sit in `textures/vfx/cross_reverie/`: `dark_arc_seek.png`, `black_hole_arrow.png`, `gravity_abyss.png`, `white_nova.png`, `apocalypse_abyss.png`, `naraku.png`, `dark_press.png`, and the rest of the V31–V34 set. They were added in `bf12076` (“Include verified Diablo sigils”) and `7c704d9`. They look like neon magic-circle stickers. Several are close cousins of one another. `white_nova.png` is a pale pentagram seal. None of them read from the side.

They stopped being drawn for a concrete reason, not because the files were deleted:

- V44.3 `6c05112` skipped the Matoi PNG so the procedural lightning sigil could own that look. That lock stays.
- V45 `b7c0706` skipped Apocalypse Abyss PNG after procedural domain seals replaced it.
- V46 `e289d29` skipped Magic Mine, Freeze Zone, Cross Blizzard, Lightning Bullet, Aero Shredder, and Multiplex Magic.
- V48 `e8abc0b` skipped Dark Arc Seek, Black Hole Arrow, and Gravity Well after the mirror / arrow / well rebuild.

`CrossReverieCombatVfx` still had a leftover PNG path for a few pages, including Dark Press. Restoring the dropped stickers unchanged would put the neon circles back and still fail Esau’s new bar: scary, almost demonic, distinct per spell, animated, and readable from a cinematic side angle.

This rework leaves the old PNGs in the tree unused, except Dark Press, whose approved look is unchanged. Every other combat page now draws an original procedural sigil in `DiabloSigilScenes`: reveal, counter-rotation, glow, dissolve, a floor ring plus a standing hoop, and a page-specific inner mark. Size follows the scale tier. Matoi Izuna keeps its lightning sigil and is not given a second seal.

## Locked and compatibility surfaces

Leave unchanged: Matoi Izuna draw path (`lightningSigil`, `lightning`, `matoiColumn`), Dark Press (`darkPressArray`, `blackSphere` as used there, `paleRing`), approved True Dragon models, eggs, Warrior / Death Knight, Shadow Slime itself.

Do not regress: Magic Reflection and the Demon Lord’s Ring, native resistances, staff right-click knockback / Return Magic / sneak anchor, EP and magicules, no entity replacement, no uncontrolled terrain edits, MCA Reborn-only villagers. Her Summon stays in the tree as unfinished work.

## What this rework changes

Restore authored staging: held Gravity Abyss shots through the wound, letterbox, sequential reveals, and a silence beat. Give each scale tier its own size, screen time, camera, sound, and buildup. Improve the other spells with distinct motion and solid readable shapes. Keep Matoi and Dark Press exactly as they are. Visual approval still belongs to Esau after real in-game footage.
