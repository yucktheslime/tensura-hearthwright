# Legendary power effects

- `make_textures.py` draws `textures/vfx/legend_pixels.png` and writes `client/weapon/LegendVfxCells.java`, the table of where each piece sits. Run it again after any change; never edit the table by hand.
- `client/weapon/LegendVfxScenes.java` holds the look of each power, `LegendVfxBrush` the 3D shapes it is built from. Neither has Minecraft imports, so `Preview.java` can draw the same code to pictures.
- `modules/weapons/LegendVfx.java` reports what a power did; `network/LegendVfxPayload` sends it; `client/weapon/LegendVfxRenderer` draws it.
- Nothing is attached to a weapon model, so any vanilla or modded weapon gets the full effect.

In game (operator): `/hearthwright legend vfx all`, `/hearthwright legend vfx <power>`, `/hearthwright legend vfx stop`.
Config: `legendaryPowerEffects`, `legendaryHeldEffects`. Players can turn detail down with Minecraft's own Particles setting; "Hide Lightning Flashes" is respected.

Weapons a mod adds that are not recognised: put them in the item tags `tensura_hearthwright:legend_weapons` or `tensura_hearthwright:legend_shooters` (bows, guns, staves).

## How it is meant to look: like Tensura
Taken from watching Tensura's own effects (version 2.0.1.4):
- Hard pixels in four or five flat tones, full brightness, normal see-through blending. No soft glow and no added light.
- One big solid shape per power, made of flat pieces around few sides (10 to 12). Several skins turn against each other.
- It springs up, turns, and shrinks away. It does not fade.
- Pictures that move change every 2 or 3 ticks. Things full of power shiver.
- A magic circle in three layers that turn against each other.

And two rules of our own:
- A legendary weapon must not blind its owner. In first person, everything between the wielder's eyes and the target is at most half solid (`LegendVfxMesh.own`, checked by the test).
- An effect that stays up (cages, the vortex, marks, held looks) is held open by further hits instead of growing a second time (`LegendVfxCue.again`).

## Cost
All effects on screen share one budget of 12,000 flat pieces (7,000 and 3,500 on the lower Particles settings), set in `LegendVfxRenderer`. Your own effects get their share first, then the nearest. What is outside the picture or more than 88 blocks away is not built, and far effects are built with fewer corners. The heaviest single effect is about 2,700 pieces, with 24 other enemies hit at once.

## Tensura's own pieces
- `LegendVfxArt` lists the pictures and effect models that are used straight from an installed Tensura: Reincarnated: its magic circles, Predator and Gluttony mist, Absolute Severance, black lightning, haki, water jail, fire pillar, Hell Flare and Hellfire, barrier, shadow hands, puppet strings, blossom, ice and stone spikes, thunder and gravity spheres, tornado and Disintegration.
- `LegendVfxModel` reads those models and their movement while the game runs. They are never copied into this repository or our jar (Tensura is All Rights Reserved).
- Each of them has a replacement of our own. It is used when Tensura is missing or a file cannot be read; the log says which.
- `LegendVfxNative` adds particles from Tensura and Iron's Spells, and `LegendVfx.sound` Tensura's ability sounds, all by name. Whatever is missing is skipped.
- Powers that share a name with a Tensura skill follow it: Absolute Severance, Mirage, Shadow Step, and Predator's Gluttony (Predator + Gluttony). Ids never clash, ours all start with `tensura_hearthwright:`.

## Preview
`java -Dtensura=/path/to/tensura.jar -cp OUT:gson.jar Preview sheets DIR`. Leave `-Dtensura` out to see our own shapes only, add `-Dfirst=true` for the wielder's own view, `shots DIR power@tick ...` for single moments.

## Status
Checked outside the game: scenes, shapes, rules, the wielder's view, and that Tensura 2.0.1.4's files can be read. Not yet compiled against Minecraft or seen in game.
