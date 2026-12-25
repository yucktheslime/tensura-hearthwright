# Tensura Hearthwright v0.4.0 — Visual Adapter Contract

This pack is a **visual-only** refinement of the uploaded dragon draft plus an independent
Humanoid / MCA-style Dragon Form set. It ships geometry, textures, animations, scale profiles
and specs. It does **not** contain Java, mixins, entity registration, AI, or gameplay logic,
and it does not replace any existing entity. `super-patch/` was not modified.

## Conventions

| Item | Value |
|---|---|
| Geo format | Bedrock/GeckoLib `format_version 1.12.0` |
| Animation format | `1.8.0` |
| Units | 16 model units = 1 block |
| Axes | Y up, ground at 0, front is -Z, tail is +Z, +X is the model's left |
| Rotations | Stored as GeckoLib/Bedrock exports them (Blockbench exports `[rx, -ry, -rz]`) |
| Emissive | `<name>_glow.png` beside `<name>.png`, same atlas size, black = not emissive |

## Dragon rigs (`assets/tensura_hearthwright/`)

- `geo/<rig>.geo.json`, `textures/<rig>.png` + `<rig>_glow.png`, `animations/<family>.animation.json`, `specs/<rig>.parts.json`.
- Rigs (21): storm, frost, scorch, elemental, base, elemental_earth, elemental_sky, elemental_wind, chaos,
  cave_drake, marsh_drake, gale_wyvern, hatchling_storm, hatchling_frost, hatchling_scorch, hatchling_chaos,
  egg_storm, egg_frost, egg_scorch, egg_chaos, egg_elemental (new: elemental egg).
- **Bone contract:** every baseline bone name, parent and pivot is unchanged (checked per rig against the
  uploaded draft, see `BONE_AND_PIVOT_MANIFEST.json`). Only cubes inside those bones were reshaped/added,
  so existing animation clips keep working. Every baseline clip name is preserved; aliases
  (`flight`, `wing_fold`, `wing_unfold`) and hatchling/egg clips (`flutter`, `chirp_roar`, `sleep`,
  `idle_pulse`, `wobble`, `hatching_crack`) were added.
- Anatomy: True Dragons keep 4 legs + 2 wings, 4-section neck, 6-section tail. Gale Wyvern keeps 2 hind legs
  and winged forelimbs (not a True Dragon). Cave Drake and Marsh Drake are wingless quadrupeds.
- Wings: True Dragon, wyvern and hatchling wings use the baseline chain
  `wing_L/R -> wing_*_arm -> wing_*_hand -> wing_*_finger_1..4 (+ _tip)` with `wing_inner`/`wing_outer`
  membrane cubes. Span is roughly doubled versus the draft (storm 159 -> 319 model units in bind pose).
- Texture atlases are 1024 or 2048 px; the geo `texture_width`/`texture_height` always match the PNG.

## Giant visual scale (`giant_visual_scale/`)

`<variant>_giant_scale.animation.json` scales the `root` bone for rendering only; hitboxes and gameplay are
untouched. `visual_scale_profiles.json` lists each factor and approximate rest bounds. Elemental variants are
raised from the baseline 1.65 to 3.164 so the nose-to-tail length is about 28 blocks.

## Humanoid / MCA Dragon Forms (`humanoid_mca/`)

Independent of the dragon rigs. Layered vanilla-style player models (64x64 skins) plus modular attachments.

| File | Identifier | Parent bones used | Texture |
|---|---|---|---|
| geo/humanoid_base.geo.json | geometry.hearthwright.humanoid_dragon_base | root, body, head, arm_right/left, leg_right/left | skins/<form>/base.png |
| geo/humanoid_clothing.geo.json | geometry.hearthwright.humanoid_dragon_clothing | same (outer layer) | skins/<form>/clothing.png |
| geo/humanoid_hair.geo.json | geometry.hearthwright.humanoid_dragon_hair | same (outer layer) | skins/<form>/hair.png |
| geo/hair_<form>.geo.json | geometry.hearthwright.humanoid_hair_<form> | hair_back (-> hair_back_tip) on head | textures/hair_<form>.png (+_glow) |
| geo/dragon_ears.geo.json | geometry.hearthwright.humanoid_dragon_ears | dragon_ears on head | textures/dragon_ears_<form>.png (+_glow) |
| geo/<form>_horns.geo.json | geometry.hearthwright.humanoid_<form>_horns | horns on head | textures/<form>_horns.png (+_glow) |
| geo/dragon_tail.geo.json | geometry.hearthwright.humanoid_dragon_tail | dragon_tail_1..4 on body | textures/dragon_tail_<form>.png (+_glow) |
| geo/optional_wings.geo.json | geometry.hearthwright.humanoid_optional_wings | optional_wing_left/right on body | textures/optional_wings_<form>.png (+_glow) |

Forms: storm, frost, scorch, elemental, chaos. `skins/<form>/composite_preview.png` is a flattened preview only.

Adapter expectations for the implementing mod (not included here):
1. Render `humanoid_base`, then `humanoid_clothing` and `humanoid_hair` as translucent outer layers, using the
   player/MCA pose matrices. The bone names match the vanilla/MCA humanoid skeleton, so MCA or player
   animations can drive them.
2. Attach ears, horns and hair geos to the head matrix, and the tail and optional wings to the body matrix.
   Each attachment geo repeats the `root -> body -> head` chain with the standard pivots so it lines up.
3. Optional wings are off unless the form/state enables them.
4. `animations/humanoid_dragon_attachments.animation.json` provides
   `animation.humanoid_dragon.idle`, `wing_spread`, `wing_fold`, `tail_sway` for the attachment bones only.

## Regenerating and validating

From the project folder: `python3 tools/build_pack.py` rebuilds the pack, `python3 tools/render_previews.py`
re-renders `previews/`, and `python3 tools/validate.py` re-runs the checks recorded in
`docs/VALIDATION.txt` / `docs/VALIDATION_REPORT.json`.
