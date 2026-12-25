# Legendary power effects

- `make_textures.py` draws our four sheets in `textures/vfx/legend_*.png`. Original shapes only.
- `client/weapon/LegendVfxScenes.java` holds the look of each power. It has no Minecraft imports, so `Preview.java` can draw the same code to pictures.
- `modules/weapons/LegendVfx.java` reports what a power did; `network/LegendVfxPayload` sends it; `client/weapon/LegendVfxRenderer` draws it.
- Nothing is attached to a weapon model, so any vanilla or modded weapon gets the full effect.

In game (operator): `/hearthwright legend vfx all`, `/hearthwright legend vfx <power>`, `/hearthwright legend vfx stop`.
Config: `legendaryPowerEffects`, `legendaryHeldEffects`. Players can turn detail down with Minecraft's own Particles setting; "Hide Lightning Flashes" is respected.

Weapons a mod adds that are not recognised: put them in the item tags `tensura_hearthwright:legend_weapons` or `tensura_hearthwright:legend_shooters` (bows, guns, staves).

## Other mods
- `LegendVfxArt` lists the pictures drawn straight from an installed Tensura: Reincarnated: its magic circles, Predator and Gluttony mist, Absolute Severance, black lightning, Demon Lord's Haki and a few more. They are never copied into this repository or our jar (Tensura is All Rights Reserved). Without Tensura, our own drawings are used.
- `LegendVfxNative` adds particles from Tensura and Iron's Spells, and `LegendVfx.sound` Tensura's ability sounds, all by name. Whatever is missing is skipped.
- Powers that share a name with a Tensura skill follow it: Absolute Severance, Mirage, Shadow Step, and Predator's Gluttony (Predator + Gluttony). Ids never clash, ours all start with `tensura_hearthwright:`.
- Preview with your own copy: `java -Dtensura=/path/to/tensura.jar -cp OUT Preview sheets DIR`. Names were checked against Tensura 2.0.1.4 and Iron's Spells branch 1.21.1-3.X.

## Status
Checked outside the game: scenes, shapes, rules, packet limits. Not yet compiled against Minecraft or seen in game.
